package com.workith.mail.mailserver.service;

import com.workith.mail.domain.entity.Attachment;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.domain.entity.User;
import com.workith.mail.mailserver.config.ImapProperties;
import com.workith.mail.mailserver.entity.MailLog;
import com.workith.mail.mailserver.entity.VirtualUser;
import com.workith.mail.mailserver.repository.MailLogRepository;
import com.workith.mail.service.MessageService;
import com.workith.mail.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.search.FlagTerm;
import jakarta.mail.search.SearchTerm;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;

/**
 * IMAP 서비스
 * IMAP 프로토콜을 통한 메일 수신 및 동기화 서비스
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
public class ImapService {

    private final Session imapSession;
    private final ImapProperties imapProperties;
    private final MailLogRepository mailLogRepository;
    private final MessageService messageService;
    private final UserService userService;
    private final VirtualUserService virtualUserService;
    private final ApplicationEventPublisher eventPublisher;

    // IMAP 연결 풀
    private final Map<String, Store> connectionPool = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> connectionLastUsed = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleanupExecutor = Executors.newScheduledThreadPool(1);

    // IDLE 연결 관리
    private final Map<String, Future<?>> idleTasks = new ConcurrentHashMap<>();
    private final ExecutorService idleExecutor = Executors.newCachedThreadPool();

    // 메트릭
    private volatile long totalMessagesReceived = 0L;
    private volatile long totalMessagesProcessed = 0L;
    private volatile long totalProcessingErrors = 0L;

    /**
     * 서비스 초기화
     */
    @jakarta.annotation.PostConstruct
    public void initialize() {
        log.info("IMAP 서비스 초기화 시작: {}", imapProperties.getSummary());
        
        // 연결 풀 정리 스케줄러 시작
        cleanupExecutor.scheduleAtFixedRate(this::cleanupIdleConnections, 
                                          imapProperties.getPool().getCleanupInterval(), 
                                          imapProperties.getPool().getCleanupInterval(), 
                                          TimeUnit.MILLISECONDS);
        
        log.info("IMAP 서비스 초기화 완료");
    }

    /**
     * 서비스 종료
     */
    @jakarta.annotation.PreDestroy
    public void destroy() {
        log.info("IMAP 서비스 종료 시작");
        
        // 모든 IDLE 작업 중단
        idleTasks.values().forEach(task -> task.cancel(true));
        idleTasks.clear();
        
        // 연결 풀 정리
        connectionPool.values().forEach(store -> {
            try {
                if (store.isConnected()) {
                    store.close();
                }
            } catch (Exception e) {
                log.warn("연결 종료 중 오류", e);
            }
        });
        connectionPool.clear();
        
        // 실행기 종료
        cleanupExecutor.shutdown();
        idleExecutor.shutdown();
        
        log.info("IMAP 서비스 종료 완료");
    }

    /**
     * IMAP 연결 테스트
     */
    public boolean testConnection() {
        try (Store store = createConnection()) {
            if (!store.isConnected()) {
                store.connect();
            }
            
            // 기본 폴더 접근 테스트
            Folder defaultFolder = store.getDefaultFolder();
            Folder[] folders = defaultFolder.list();
            
            log.info("IMAP 연결 테스트 성공: {} 폴더 발견", folders.length);
            return true;
            
        } catch (Exception e) {
            log.error("IMAP 연결 테스트 실패: {}", imapProperties.getSummary(), e);
            return false;
        }
    }

    /**
     * 특정 사용자의 새 메일 확인
     */
    @Async("mailServerTaskExecutor")
    public CompletableFuture<List<Message>> checkNewMails(String userEmail) {
        try {
            VirtualUser virtualUser = virtualUserService.findByEmail(userEmail)
                    .orElse(null);
            if (virtualUser == null) {
                log.warn("존재하지 않는 사용자: {}", userEmail);
                return CompletableFuture.completedFuture(Collections.emptyList());
            }

            User user = userService.findByEmail(userEmail).orElse(null);
            if (user == null) {
                log.warn("시스템에 등록되지 않은 사용자: {}", userEmail);
                return CompletableFuture.completedFuture(Collections.emptyList());
            }

            List<Message> newMessages = fetchNewMessages(userEmail);
            
            // 메시지를 데이터베이스에 저장
            for (Message message : newMessages) {
                message.setUser(user);
                messageService.save(message);
            }

            totalMessagesReceived += newMessages.size();
            totalMessagesProcessed += newMessages.size();

            log.info("사용자 {}의 새 메일 {} 건 처리 완료", userEmail, newMessages.size());
            
            return CompletableFuture.completedFuture(newMessages);

        } catch (Exception e) {
            totalProcessingErrors++;
            log.error("새 메일 확인 실패: {}", userEmail, e);
            return CompletableFuture.completedFuture(Collections.emptyList());
        }
    }

    /**
     * 모든 활성 사용자의 새 메일 확인
     */
    @Async("mailServerTaskExecutor")
    public CompletableFuture<Map<String, Integer>> checkAllNewMails() {
        log.info("모든 사용자의 새 메일 확인 시작");
        
        List<VirtualUser> activeUsers = virtualUserService.findActiveUsers();
        Map<String, Integer> results = new ConcurrentHashMap<>();
        
        List<CompletableFuture<Void>> futures = activeUsers.parallelStream()
                .map(user -> checkNewMails(user.getEmail())
                        .thenAccept(messages -> results.put(user.getEmail(), messages.size())))
                .toList();

        // 모든 작업 완료 대기
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        
        int totalNew = results.values().stream().mapToInt(Integer::intValue).sum();
        log.info("모든 사용자 새 메일 확인 완료: {} 명, {} 건", activeUsers.size(), totalNew);
        
        return CompletableFuture.completedFuture(results);
    }

    /**
     * 특정 사용자의 IMAP IDLE 시작
     */
    public void startIdleForUser(String userEmail) {
        if (!imapProperties.getIdle().isEnabled()) {
            log.warn("IMAP IDLE이 비활성화되어 있습니다");
            return;
        }

        if (idleTasks.containsKey(userEmail)) {
            log.warn("사용자 {}의 IDLE이 이미 실행 중입니다", userEmail);
            return;
        }

        Future<?> idleTask = idleExecutor.submit(() -> runIdleForUser(userEmail));
        idleTasks.put(userEmail, idleTask);
        
        log.info("사용자 {}의 IMAP IDLE 시작", userEmail);
    }

    /**
     * 특정 사용자의 IMAP IDLE 중지
     */
    public void stopIdleForUser(String userEmail) {
        Future<?> idleTask = idleTasks.remove(userEmail);
        if (idleTask != null) {
            idleTask.cancel(true);
            log.info("사용자 {}의 IMAP IDLE 중지", userEmail);
        }
    }

    /**
     * 메일박스 목록 조회
     */
    public List<String> getMailboxes(String userEmail) {
        try (Store store = createConnection(userEmail)) {
            if (!store.isConnected()) {
                store.connect();
            }

            Folder defaultFolder = store.getDefaultFolder();
            Folder[] folders = defaultFolder.list("*");
            
            return Arrays.stream(folders)
                    .map(Folder::getFullName)
                    .sorted()
                    .toList();

        } catch (Exception e) {
            log.error("메일박스 목록 조회 실패: {}", userEmail, e);
            return Collections.emptyList();
        }
    }

    /**
     * 특정 폴더의 메시지 수 조회
     */
    public int getMessageCount(String userEmail, String folderName) {
        try (Store store = createConnection(userEmail)) {
            if (!store.isConnected()) {
                store.connect();
            }

            Folder folder = store.getFolder(folderName);
            folder.open(Folder.READ_ONLY);
            
            int count = folder.getMessageCount();
            folder.close(false);
            
            return count;

        } catch (Exception e) {
            log.error("메시지 수 조회 실패: {} / {}", userEmail, folderName, e);
            return 0;
        }
    }

    /**
     * 새 메시지 가져오기
     */
    private List<Message> fetchNewMessages(String userEmail) throws MessagingException {
        List<Message> messages = new ArrayList<>();
        
        try (Store store = createConnection(userEmail)) {
            if (!store.isConnected()) {
                store.connect();
            }

            Folder inbox = store.getFolder(imapProperties.getDefaultMailbox());
            inbox.open(Folder.READ_ONLY);

            // 읽지 않은 메시지 검색
            SearchTerm searchTerm = new FlagTerm(new Flags(Flags.Flag.SEEN), false);
            jakarta.mail.Message[] imapMessages = inbox.search(searchTerm);

            log.info("사용자 {}의 새 메시지 {} 건 발견", userEmail, imapMessages.length);

            // 배치 처리로 메시지 변환
            messages = processMessagesInBatch(imapMessages, userEmail);

            inbox.close(false);
        }

        return messages;
    }

    /**
     * 메시지 배치 처리
     */
    private List<Message> processMessagesInBatch(jakarta.mail.Message[] imapMessages, String userEmail) {
        List<Message> messages = new ArrayList<>();
        int batchSize = imapProperties.getFetchBatchSize();
        
        // 배치 단위로 처리
        for (int i = 0; i < imapMessages.length; i += batchSize) {
            int endIndex = Math.min(i + batchSize, imapMessages.length);
            jakarta.mail.Message[] batch = Arrays.copyOfRange(imapMessages, i, endIndex);
            
            List<Message> batchMessages = processBatch(batch, userEmail);
            messages.addAll(batchMessages);
            
            log.debug("배치 처리 완료: {}-{}/{} (사용자: {})", 
                     i + 1, endIndex, imapMessages.length, userEmail);
        }
        
        return messages;
    }

    /**
     * 메시지 배치 변환
     */
    private List<Message> processBatch(jakarta.mail.Message[] batch, String userEmail) {
        return Arrays.stream(batch)
                .parallel()
                .map(imapMessage -> {
                    try {
                        return convertImapMessage(imapMessage, userEmail);
                    } catch (Exception e) {
                        log.error("메시지 변환 실패", e);
                        logProcessingError(imapMessage, userEmail, e);
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * IMAP 메시지를 도메인 메시지로 변환
     */
    private Message convertImapMessage(jakarta.mail.Message imapMessage, String userEmail) throws MessagingException, IOException {
        MimeMessage mimeMessage = (MimeMessage) imapMessage;
        
        // 기본 정보 추출
        String messageId = mimeMessage.getMessageID();
        if (messageId == null) {
            messageId = generateMessageId();
        }

        String sender = extractAddress(mimeMessage.getFrom());
        String recipient = extractAddress(mimeMessage.getRecipients(jakarta.mail.Message.RecipientType.TO));
        String subject = mimeMessage.getSubject();
        Date receivedDate = mimeMessage.getReceivedDate();
        Date sentDate = mimeMessage.getSentDate();

        // 본문 추출
        String body = extractBody(mimeMessage);
        boolean isHtml = isHtmlContent(mimeMessage);

        // CC, BCC 추출
        String cc = extractAddress(mimeMessage.getRecipients(jakarta.mail.Message.RecipientType.CC));
        String bcc = extractAddress(mimeMessage.getRecipients(jakarta.mail.Message.RecipientType.BCC));

        // 메시지 생성
        Message message = Message.builder()
                .messageId(messageId)
                .fromAddress(sender)
                .toAddresses(recipient != null ? Collections.singletonList(recipient) : null)
                .subject(subject)
                .bodyText(isHtml ? null : body)
                .bodyHtml(isHtml ? body : null)
                .ccAddresses(cc != null ? Collections.singletonList(cc) : null)
                .bccAddresses(bcc != null ? Collections.singletonList(bcc) : null)
                .sentAt(sentDate != null ? sentDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime() : null)
                .receivedAt(receivedDate != null ? receivedDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime() : LocalDateTime.now())
                .isRead(mimeMessage.isSet(Flags.Flag.SEEN))
                .build();

        // 첨부파일 처리
        List<Attachment> attachments = extractAttachments(mimeMessage);
        if (!attachments.isEmpty()) {
            message.setAttachments(attachments);
        }

        // 메일 수신 로그 기록
        logMessageReceived(message, userEmail);

        return message;
    }

    /**
     * 이메일 주소 추출
     */
    private String extractAddress(Address[] addresses) {
        if (addresses == null || addresses.length == 0) {
            return null;
        }
        
        return Arrays.stream(addresses)
                .map(addr -> addr instanceof InternetAddress ? ((InternetAddress) addr).getAddress() : addr.toString())
                .reduce((a, b) -> a + "," + b)
                .orElse(null);
    }

    /**
     * 메시지 본문 추출
     */
    private String extractBody(MimeMessage message) throws MessagingException, IOException {
        Object content = message.getContent();
        
        if (content instanceof String) {
            return (String) content;
        } else if (content instanceof MimeMultipart) {
            return extractBodyFromMultipart((MimeMultipart) content);
        }
        
        return "";
    }

    /**
     * 멀티파트에서 본문 추출
     */
    private String extractBodyFromMultipart(MimeMultipart multipart) throws MessagingException, IOException {
        StringBuilder body = new StringBuilder();
        
        for (int i = 0; i < multipart.getCount(); i++) {
            BodyPart bodyPart = multipart.getBodyPart(i);
            String disposition = bodyPart.getDisposition();
            
            if (disposition == null || disposition.equalsIgnoreCase(Part.INLINE)) {
                if (bodyPart.isMimeType("text/plain") || bodyPart.isMimeType("text/html")) {
                    body.append(bodyPart.getContent().toString());
                } else if (bodyPart.isMimeType("multipart/*")) {
                    body.append(extractBodyFromMultipart((MimeMultipart) bodyPart.getContent()));
                }
            }
        }
        
        return body.toString();
    }

    /**
     * HTML 콘텐츠 여부 확인
     */
    private boolean isHtmlContent(MimeMessage message) throws MessagingException {
        try {
            return message.isMimeType("text/html") || 
                   (message.isMimeType("multipart/*") && containsHtmlPart(message));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * HTML 파트 포함 여부 확인
     */
    private boolean containsHtmlPart(MimeMessage message) throws MessagingException, IOException {
        Object content = message.getContent();
        if (content instanceof MimeMultipart) {
            MimeMultipart multipart = (MimeMultipart) content;
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                if (bodyPart.isMimeType("text/html")) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 첨부파일 추출
     */
    private List<Attachment> extractAttachments(MimeMessage message) throws MessagingException, IOException {
        List<Attachment> attachments = new ArrayList<>();
        
        if (message.isMimeType("multipart/*")) {
            MimeMultipart multipart = (MimeMultipart) message.getContent();
            
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                String disposition = bodyPart.getDisposition();
                
                if (Part.ATTACHMENT.equalsIgnoreCase(disposition) || 
                    (Part.INLINE.equalsIgnoreCase(disposition) && bodyPart.getFileName() != null)) {
                    
                    Attachment attachment = createAttachment(bodyPart);
                    if (attachment != null) {
                        attachments.add(attachment);
                    }
                }
            }
        }
        
        return attachments;
    }

    /**
     * 첨부파일 객체 생성
     */
    private Attachment createAttachment(BodyPart bodyPart) throws MessagingException, IOException {
        String filename = bodyPart.getFileName();
        if (filename == null) {
            return null;
        }

        String contentType = bodyPart.getContentType();
        int size = bodyPart.getSize();
        
        // 첨부파일 크기 제한 확인
        if (size > imapProperties.getMaxAttachmentSize()) {
            log.warn("첨부파일 크기 제한 초과: {} > {}", size, imapProperties.getMaxAttachmentSize());
            return null;
        }

        // TODO: MinIO에 첨부파일 저장 구현
        String fileKey = uploadAttachmentToStorage(bodyPart, filename);
        
        return Attachment.builder()
                .originalFilename(filename)
                .contentType(contentType)
                .sizeBytes(size)
                .objectName(fileKey)
                .build();
    }

    /**
     * 첨부파일을 스토리지에 업로드
     */
    private String uploadAttachmentToStorage(BodyPart bodyPart, String filename) throws MessagingException, IOException {
        // TODO: MinIO 업로드 구현
        InputStream inputStream = bodyPart.getInputStream();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        
        byte[] data = new byte[1024];
        int bytesRead;
        while ((bytesRead = inputStream.read(data)) != -1) {
            buffer.write(data, 0, bytesRead);
        }
        
        // 임시로 파일 키 생성
        return "attachments/" + System.currentTimeMillis() + "/" + filename;
    }

    /**
     * IMAP 연결 생성
     */
    private Store createConnection() throws MessagingException {
        return createConnection(null);
    }

    /**
     * 특정 사용자용 IMAP 연결 생성
     */
    private Store createConnection(String userEmail) throws MessagingException {
        String connectionKey = userEmail != null ? userEmail : "default";
        
        // 연결 풀에서 기존 연결 확인
        Store store = connectionPool.get(connectionKey);
        if (store != null && store.isConnected()) {
            connectionLastUsed.put(connectionKey, LocalDateTime.now());
            return store;
        }

        // 새 연결 생성
        store = imapSession.getStore("imap");
        
        // 사용자별 인증 정보 사용 (있는 경우)
        if (userEmail != null) {
            VirtualUser virtualUser = virtualUserService.findByEmail(userEmail).orElse(null);
            if (virtualUser != null) {
                // TODO: 사용자별 IMAP 인증 구현
                store.connect(imapProperties.getHost(), imapProperties.getEffectivePort(),
                             virtualUser.getEmail(), "password"); // 실제 구현에서는 암호화된 패스워드 사용
            } else {
                store.connect(imapProperties.getHost(), imapProperties.getEffectivePort(),
                             imapProperties.getUsername(), imapProperties.getPassword());
            }
        } else {
            store.connect(imapProperties.getHost(), imapProperties.getEffectivePort(),
                         imapProperties.getUsername(), imapProperties.getPassword());
        }

        // 연결 풀에 추가
        if (connectionPool.size() < imapProperties.getPool().getMaxConnections()) {
            connectionPool.put(connectionKey, store);
            connectionLastUsed.put(connectionKey, LocalDateTime.now());
        }

        return store;
    }

    /**
     * 사용자별 IDLE 실행
     */
    private void runIdleForUser(String userEmail) {
        log.info("IMAP IDLE 시작: {}", userEmail);
        
        int retryCount = 0;
        while (retryCount <= imapProperties.getIdle().getMaxRetries() && 
               !Thread.currentThread().isInterrupted()) {
            
            try (Store store = createConnection(userEmail)) {
                if (!store.isConnected()) {
                    store.connect();
                }

                Folder inbox = store.getFolder(imapProperties.getDefaultMailbox());
                inbox.open(Folder.READ_ONLY);

                // TODO: 메시지 리스너 등록 (jakarta.mail MessageListener 사용)
                // inbox.addMessageListener(new MessageListener() {
                //     @Override
                //     public void messagesAdded(MessageEvent e) {
                //         handleNewMessages(e.getMessages(), userEmail);
                //     }
                //
                //     @Override
                //     public void messagesRemoved(MessageEvent e) {
                //         // 메시지 삭제 처리
                //         log.debug("메시지 삭제 이벤트: {} 개", e.getMessages().length);
                //     }
                // });

                // IDLE 시작 - Jakarta Mail API는 IDLE을 직접 지원하지 않음
                // 실제 IDLE 구현은 추가 작업 필요
                log.debug("IMAP IDLE 모드 - 폴링 방식으로 동작");
                Thread.sleep(imapProperties.getIdle().getTimeout());

                inbox.close(false);
                retryCount = 0; // 성공 시 재시도 카운트 리셋

            } catch (Exception e) {
                retryCount++;
                log.error("IMAP IDLE 오류 (재시도 {}/{}): {}", 
                         retryCount, imapProperties.getIdle().getMaxRetries(), userEmail, e);
                
                if (retryCount <= imapProperties.getIdle().getMaxRetries()) {
                    try {
                        Thread.sleep(imapProperties.getIdle().getRetryInterval());
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        
        log.info("IMAP IDLE 종료: {}", userEmail);
    }

    /**
     * 새 메시지 처리
     */
    @Async("mailServerTaskExecutor")
    private void handleNewMessages(jakarta.mail.Message[] imapMessages, String userEmail) {
        log.info("새 메시지 {} 건 도착: {}", imapMessages.length, userEmail);
        
        try {
            List<Message> messages = processBatch(imapMessages, userEmail);
            
            // 데이터베이스에 저장
            User user = userService.findByEmail(userEmail).orElse(null);
            if (user != null) {
                for (Message message : messages) {
                    message.setUser(user);
                    messageService.save(message);
                    
                    // 새 메일 알림 이벤트 발송
                    eventPublisher.publishEvent(new NewMailEvent(userEmail, message));
                }
            }
            
            totalMessagesReceived += messages.size();
            totalMessagesProcessed += messages.size();
            
        } catch (Exception e) {
            totalProcessingErrors++;
            log.error("새 메시지 처리 실패: {}", userEmail, e);
        }
    }

    /**
     * 유휴 연결 정리
     */
    private void cleanupIdleConnections() {
        LocalDateTime cutoff = LocalDateTime.now().minusSeconds(
            imapProperties.getPool().getKeepAliveTime() / 1000
        );
        
        List<String> toRemove = new ArrayList<>();
        
        connectionLastUsed.entrySet().stream()
                .filter(entry -> entry.getValue().isBefore(cutoff))
                .forEach(entry -> {
                    String key = entry.getKey();
                    Store store = connectionPool.get(key);
                    
                    if (store != null) {
                        try {
                            if (store.isConnected()) {
                                store.close();
                            }
                        } catch (Exception e) {
                            log.warn("연결 정리 중 오류: {}", key, e);
                        }
                        
                        toRemove.add(key);
                    }
                });
        
        toRemove.forEach(key -> {
            connectionPool.remove(key);
            connectionLastUsed.remove(key);
        });
        
        if (!toRemove.isEmpty()) {
            log.debug("유휴 IMAP 연결 {} 개 정리 완료", toRemove.size());
        }
    }

    /**
     * 메시지 수신 로그 기록
     */
    @Transactional
    private void logMessageReceived(Message message, String userEmail) {
        try {
            MailLog mailLog = MailLog.builder()
                    .messageId(message.getMessageId())
                    .timestamp(LocalDateTime.now())
                    .action(MailLog.MailAction.RECEIVE)
                    .status(MailLog.MailStatus.SUCCESS.name())
                    .sender(message.getSender())
                    .recipient(message.getRecipient())
                    .subject(message.getSubject())
                    .messageSize((int) estimateMessageSize(message))
                    .protocol("IMAP")
                    .logLevel(MailLog.LogLevel.INFO)
                    .build();
            
            mailLogRepository.save(mailLog);
            
        } catch (Exception e) {
            log.error("메일 수신 로그 기록 실패", e);
        }
    }

    /**
     * 처리 오류 로그 기록
     */
    @Transactional
    private void logProcessingError(jakarta.mail.Message imapMessage, String userEmail, Exception error) {
        try {
            MailLog mailLog = MailLog.builder()
                    .messageId("unknown")
                    .timestamp(LocalDateTime.now())
                    .action(MailLog.MailAction.RECEIVE)
                    .status(MailLog.MailStatus.FAILED.name())
                    .recipient(userEmail)
                    .errorMessage(error.getMessage())
                    .protocol("IMAP")
                    .logLevel(MailLog.LogLevel.ERROR)
                    .build();
            
            mailLogRepository.save(mailLog);
            
        } catch (Exception e) {
            log.error("처리 오류 로그 기록 실패", e);
        }
    }

    /**
     * 메시지 ID 생성
     */
    private String generateMessageId() {
        return String.format("<%d.%s@%s>", 
                           System.currentTimeMillis(),
                           java.util.UUID.randomUUID().toString().replace("-", ""),
                           imapProperties.getHost());
    }

    /**
     * 메시지 크기 추정
     */
    private long estimateMessageSize(Message message) {
        long size = 0;
        if (message.getSubject() != null) {
            size += message.getSubject().length();
        }
        if (message.getBody() != null) {
            size += message.getBody().length();
        }
        if (message.getAttachments() != null) {
            size += message.getAttachments().stream()
                    .mapToLong(Attachment::getSize)
                    .sum();
        }
        return size;
    }

    /**
     * 서비스 메트릭 조회
     */
    public ImapServiceMetrics getMetrics() {
        return ImapServiceMetrics.builder()
                .totalMessagesReceived(totalMessagesReceived)
                .totalMessagesProcessed(totalMessagesProcessed)
                .totalProcessingErrors(totalProcessingErrors)
                .activeConnections(connectionPool.size())
                .activeIdleTasks(idleTasks.size())
                .build();
    }

    /**
     * 새 메일 이벤트
     */
    public static class NewMailEvent {
        private final String userEmail;
        private final Message message;

        public NewMailEvent(String userEmail, Message message) {
            this.userEmail = userEmail;
            this.message = message;
        }

        public String getUserEmail() { return userEmail; }
        public Message getMessage() { return message; }
    }

    /**
     * IMAP 서비스 메트릭
     */
    @lombok.Builder
    @lombok.Data
    public static class ImapServiceMetrics {
        private long totalMessagesReceived;
        private long totalMessagesProcessed;
        private long totalProcessingErrors;
        private int activeConnections;
        private int activeIdleTasks;
    }
}