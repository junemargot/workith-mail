package com.workith.mail.service;

import com.sun.mail.imap.IMAPFolder;
import com.sun.mail.imap.IMAPStore;
import com.workith.mail.dto.MailDto;
import com.workith.mail.dto.AttachmentDto;
import com.workith.mail.entity.Message;
import com.workith.mail.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.mail.*;
import javax.mail.event.MessageCountAdapter;
import javax.mail.event.MessageCountEvent;
import javax.mail.internet.*;
import javax.mail.search.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Postfix/Dovecot 메일 서버 통합 서비스
 * 실제 메일 서버와의 송수신을 담당
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailServerIntegrationService {
    
    private final JavaMailSender mailSender;
    private final MessageRepository messageRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ExecutorService executorService = Executors.newCachedThreadPool();
    private final Map<String, IMAPStore> userConnections = new ConcurrentHashMap<>();
    
    @Value("${mail.imap.host:dovecot}")
    private String imapHost;
    
    @Value("${mail.imap.port:143}")
    private int imapPort;
    
    @Value("${mail.imap.ssl:false}")
    private boolean imapSsl;
    
    @Value("${mail.smtp.host:postfix}")
    private String smtpHost;
    
    @Value("${mail.smtp.port:587}")
    private int smtpPort;
    
    @Value("${mail.domain:workith.com}")
    private String mailDomain;
    
    /**
     * SMTP를 통한 메일 발송
     * Postfix 서버를 통해 실제 메일 전송
     */
    @Transactional
    public void sendEmail(MailDto mailDto) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            // 발신자 설정
            helper.setFrom(new InternetAddress(mailDto.getFrom(), mailDto.getFromName()));
            
            // 수신자 설정
            helper.setTo(InternetAddress.parse(mailDto.getTo()));
            
            // 참조 설정
            if (mailDto.getCc() != null && !mailDto.getCc().isEmpty()) {
                helper.setCc(InternetAddress.parse(mailDto.getCc()));
            }
            
            // 숨은 참조 설정
            if (mailDto.getBcc() != null && !mailDto.getBcc().isEmpty()) {
                helper.setBcc(InternetAddress.parse(mailDto.getBcc()));
            }
            
            // 제목 설정
            helper.setSubject(mailDto.getSubject());
            
            // 본문 설정
            helper.setText(mailDto.getContent(), mailDto.isHtml());
            
            // 헤더 추가
            message.addHeader("X-Mailer", "Workith Mail System");
            message.addHeader("X-Priority", String.valueOf(mailDto.getPriority()));
            
            // 중요도 플래그
            if (mailDto.isImportant()) {
                message.addHeader("Importance", "High");
                message.addHeader("X-MSMail-Priority", "High");
            }
            
            // 회신 요청
            if (mailDto.isReadReceiptRequested()) {
                message.addHeader("Disposition-Notification-To", mailDto.getFrom());
            }
            
            // 첨부파일 처리
            if (mailDto.getAttachments() != null) {
                for (AttachmentDto attachment : mailDto.getAttachments()) {
                    helper.addAttachment(
                        MimeUtility.encodeText(attachment.getFileName()),
                        new ByteArrayResource(attachment.getData()),
                        attachment.getContentType()
                    );
                }
            }
            
            // 메일 발송
            mailSender.send(message);
            
            // 발송 기록 저장
            saveOutgoingMessage(mailDto, message.getMessageID());
            
            log.info("메일 발송 성공: {} -> {}", mailDto.getFrom(), mailDto.getTo());
            
        } catch (Exception e) {
            log.error("메일 발송 실패", e);
            throw new MailException("메일 발송에 실패했습니다: " + e.getMessage());
        }
    }
    
    /**
     * IMAP을 통한 메일 수신
     * Dovecot 서버에서 메일 가져오기
     */
    public List<Message> fetchEmails(String username, String password, String folderName, int limit) {
        Properties props = getImapProperties();
        Session session = Session.getInstance(props);
        
        try {
            Store store = session.getStore(imapSsl ? "imaps" : "imap");
            store.connect(imapHost, imapPort, username, password);
            
            Folder folder = store.getFolder(folderName != null ? folderName : "INBOX");
            folder.open(Folder.READ_WRITE);
            
            // 최근 메일부터 가져오기
            int messageCount = folder.getMessageCount();
            int start = Math.max(1, messageCount - limit + 1);
            
            Message[] messages = folder.getMessages(start, messageCount);
            
            // 메시지를 DB에 동기화
            List<Message> syncedMessages = new ArrayList<>();
            for (Message message : messages) {
                Message syncedMsg = syncMessageToDatabase(message, username, folderName);
                syncedMessages.add(syncedMsg);
            }
            
            folder.close(false);
            store.close();
            
            return syncedMessages;
            
        } catch (Exception e) {
            log.error("메일 수신 실패: {}", username, e);
            throw new MailException("메일 수신에 실패했습니다: " + e.getMessage());
        }
    }
    
    /**
     * IMAP IDLE을 통한 실시간 메일 수신 리스너
     * 새 메일 도착 시 실시간 알림
     */
    @Async
    public void startImapIdleListener(String username, String password) {
        executorService.submit(() -> {
            Properties props = getImapProperties();
            
            try {
                Session session = Session.getInstance(props);
                IMAPStore store = (IMAPStore) session.getStore(imapSsl ? "imaps" : "imap");
                store.connect(imapHost, imapPort, username, password);
                
                // 연결 저장
                userConnections.put(username, store);
                
                IMAPFolder inbox = (IMAPFolder) store.getFolder("INBOX");
                inbox.open(Folder.READ_WRITE);
                
                // IDLE 지원 확인
                if (!inbox.hasCapability("IDLE")) {
                    log.warn("IMAP 서버가 IDLE을 지원하지 않습니다");
                    // 폴링 방식으로 대체
                    startPollingListener(inbox, username);
                    return;
                }
                
                // 메시지 수신 리스너 등록
                inbox.addMessageCountListener(new MessageCountAdapter() {
                    @Override
                    public void messagesAdded(MessageCountEvent event) {
                        javax.mail.Message[] messages = event.getMessages();
                        for (javax.mail.Message message : messages) {
                            handleNewMessage(message, username);
                        }
                    }
                });
                
                // IDLE 루프 실행
                while (!Thread.currentThread().isInterrupted() && store.isConnected()) {
                    try {
                        inbox.idle();
                    } catch (FolderClosedException e) {
                        // 폴더가 닫힌 경우 재연결
                        if (!inbox.isOpen()) {
                            inbox.open(Folder.READ_WRITE);
                        }
                    }
                }
                
            } catch (Exception e) {
                log.error("IMAP IDLE 리스너 오류: {}", username, e);
                userConnections.remove(username);
            }
        });
    }
    
    /**
     * IMAP 폴링 리스너 (IDLE 미지원 서버용)
     */
    private void startPollingListener(IMAPFolder folder, String username) {
        executorService.submit(() -> {
            int lastMessageCount = 0;
            
            try {
                lastMessageCount = folder.getMessageCount();
                
                while (!Thread.currentThread().isInterrupted()) {
                    Thread.sleep(30000); // 30초마다 확인
                    
                    if (!folder.isOpen()) {
                        folder.open(Folder.READ_WRITE);
                    }
                    
                    int currentMessageCount = folder.getMessageCount();
                    
                    if (currentMessageCount > lastMessageCount) {
                        // 새 메시지 처리
                        javax.mail.Message[] newMessages = folder.getMessages(
                            lastMessageCount + 1, currentMessageCount
                        );
                        
                        for (javax.mail.Message message : newMessages) {
                            handleNewMessage(message, username);
                        }
                        
                        lastMessageCount = currentMessageCount;
                    }
                }
            } catch (Exception e) {
                log.error("폴링 리스너 오류: {}", username, e);
            }
        });
    }
    
    /**
     * 새 메일 처리
     */
    private void handleNewMessage(javax.mail.Message message, String username) {
        try {
            // 스팸 검사
            String[] spamHeaders = message.getHeader("X-Spam-Score");
            double spamScore = 0;
            boolean isSpam = false;
            
            if (spamHeaders != null && spamHeaders.length > 0) {
                try {
                    spamScore = Double.parseDouble(spamHeaders[0]);
                    isSpam = spamScore > 5.0;
                } catch (NumberFormatException e) {
                    log.warn("스팸 점수 파싱 실패: {}", spamHeaders[0]);
                }
            }
            
            // 바이러스 검사
            String[] virusHeaders = message.getHeader("X-Virus-Status");
            boolean hasVirus = false;
            
            if (virusHeaders != null && virusHeaders.length > 0) {
                hasVirus = virusHeaders[0].toLowerCase().contains("infected");
            }
            
            // 바이러스가 있는 경우 거부
            if (hasVirus) {
                log.warn("바이러스가 감지된 메일 거부: {}", message.getSubject());
                message.setFlag(Flags.Flag.DELETED, true);
                return;
            }
            
            // 스팸인 경우 스팸 폴더로 이동
            if (isSpam) {
                moveToFolder(message, "Spam");
            }
            
            // DB에 저장
            Message savedMessage = syncMessageToDatabase(message, username, isSpam ? "Spam" : "INBOX");
            
            // WebSocket을 통한 실시간 알림
            notifyNewMessage(username, savedMessage);
            
            log.info("새 메일 수신: {} - {}", username, message.getSubject());
            
        } catch (Exception e) {
            log.error("새 메일 처리 실패", e);
        }
    }
    
    /**
     * 메일을 다른 폴더로 이동
     */
    public void moveToFolder(javax.mail.Message message, String targetFolderName) {
        try {
            Folder currentFolder = message.getFolder();
            Folder targetFolder = currentFolder.getStore().getFolder(targetFolderName);
            
            if (!targetFolder.exists()) {
                targetFolder.create(Folder.HOLDS_MESSAGES);
            }
            
            currentFolder.copyMessages(new javax.mail.Message[]{message}, targetFolder);
            message.setFlag(Flags.Flag.DELETED, true);
            
        } catch (Exception e) {
            log.error("메일 이동 실패", e);
        }
    }
    
    /**
     * 메일 검색
     */
    public List<Message> searchMails(String username, String password, SearchCriteria criteria) {
        Properties props = getImapProperties();
        Session session = Session.getInstance(props);
        
        try {
            Store store = session.getStore(imapSsl ? "imaps" : "imap");
            store.connect(imapHost, imapPort, username, password);
            
            Folder folder = store.getFolder(criteria.getFolder() != null ? criteria.getFolder() : "INBOX");
            folder.open(Folder.READ_ONLY);
            
            // 검색 조건 생성
            SearchTerm searchTerm = buildSearchTerm(criteria);
            
            // 검색 실행
            javax.mail.Message[] messages = folder.search(searchTerm);
            
            // 결과를 DB 엔티티로 변환
            List<Message> results = new ArrayList<>();
            for (javax.mail.Message message : messages) {
                results.add(convertToEntity(message, username, folder.getName()));
            }
            
            folder.close(false);
            store.close();
            
            return results;
            
        } catch (Exception e) {
            log.error("메일 검색 실패", e);
            throw new MailException("메일 검색에 실패했습니다: " + e.getMessage());
        }
    }
    
    /**
     * 검색 조건 생성
     */
    private SearchTerm buildSearchTerm(SearchCriteria criteria) {
        List<SearchTerm> terms = new ArrayList<>();
        
        // 발신자 검색
        if (criteria.getFrom() != null) {
            terms.add(new FromStringTerm(criteria.getFrom()));
        }
        
        // 수신자 검색
        if (criteria.getTo() != null) {
            terms.add(new RecipientStringTerm(RecipientType.TO, criteria.getTo()));
        }
        
        // 제목 검색
        if (criteria.getSubject() != null) {
            terms.add(new SubjectTerm(criteria.getSubject()));
        }
        
        // 본문 검색
        if (criteria.getBody() != null) {
            terms.add(new BodyTerm(criteria.getBody()));
        }
        
        // 날짜 범위 검색
        if (criteria.getStartDate() != null) {
            terms.add(new SentDateTerm(ComparisonTerm.GE, criteria.getStartDate()));
        }
        
        if (criteria.getEndDate() != null) {
            terms.add(new SentDateTerm(ComparisonTerm.LE, criteria.getEndDate()));
        }
        
        // 읽지 않은 메일
        if (criteria.isUnreadOnly()) {
            terms.add(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
        }
        
        // 중요 메일
        if (criteria.isFlaggedOnly()) {
            terms.add(new FlagTerm(new Flags(Flags.Flag.FLAGGED), true));
        }
        
        // 첨부파일 있는 메일
        if (criteria.isWithAttachments()) {
            terms.add(new HeaderTerm("Content-Type", "multipart"));
        }
        
        // AND 조건으로 결합
        if (terms.isEmpty()) {
            return new AllSearchTerm();
        } else if (terms.size() == 1) {
            return terms.get(0);
        } else {
            return new AndTerm(terms.toArray(new SearchTerm[0]));
        }
    }
    
    /**
     * 메일을 데이터베이스에 동기화
     */
    @Transactional
    private Message syncMessageToDatabase(javax.mail.Message mailMessage, String username, String folder) {
        try {
            String messageId = getMessageId(mailMessage);
            
            // 이미 존재하는지 확인
            Optional<Message> existing = messageRepository.findByMessageId(messageId);
            if (existing.isPresent()) {
                return existing.get();
            }
            
            // 새 메시지 엔티티 생성
            Message message = convertToEntity(mailMessage, username, folder);
            
            // 스팸 정보 추가
            String[] spamHeaders = mailMessage.getHeader("X-Spam-Score");
            if (spamHeaders != null && spamHeaders.length > 0) {
                try {
                    message.setSpamScore(Double.parseDouble(spamHeaders[0]));
                } catch (NumberFormatException e) {
                    // 무시
                }
            }
            
            // DKIM 검증 정보
            String[] dkimHeaders = mailMessage.getHeader("Authentication-Results");
            if (dkimHeaders != null && dkimHeaders.length > 0) {
                message.setDkimVerified(dkimHeaders[0].contains("dkim=pass"));
                message.setSpfResult(extractSpfResult(dkimHeaders[0]));
                message.setDmarcResult(extractDmarcResult(dkimHeaders[0]));
            }
            
            return messageRepository.save(message);
            
        } catch (Exception e) {
            log.error("메시지 동기화 실패", e);
            throw new MailException("메시지 동기화 실패: " + e.getMessage());
        }
    }
    
    /**
     * JavaMail Message를 엔티티로 변환
     */
    private Message convertToEntity(javax.mail.Message mailMessage, String username, String folderName) 
            throws MessagingException, IOException {
        
        Message message = new Message();
        
        // 기본 정보
        message.setMessageId(getMessageId(mailMessage));
        message.setSubject(mailMessage.getSubject());
        message.setSentDate(mailMessage.getSentDate());
        message.setReceivedDate(mailMessage.getReceivedDate());
        
        // 발신자
        Address[] from = mailMessage.getFrom();
        if (from != null && from.length > 0) {
            message.setFromAddress(((InternetAddress) from[0]).getAddress());
            message.setFromName(((InternetAddress) from[0]).getPersonal());
        }
        
        // 수신자
        Address[] to = mailMessage.getRecipients(RecipientType.TO);
        if (to != null && to.length > 0) {
            message.setToAddresses(Arrays.stream(to)
                .map(addr -> ((InternetAddress) addr).getAddress())
                .collect(Collectors.joining(",")));
        }
        
        // 참조
        Address[] cc = mailMessage.getRecipients(RecipientType.CC);
        if (cc != null && cc.length > 0) {
            message.setCcAddresses(Arrays.stream(cc)
                .map(addr -> ((InternetAddress) addr).getAddress())
                .collect(Collectors.joining(",")));
        }
        
        // 본문
        String content = getTextContent(mailMessage);
        message.setContent(content);
        message.setHtml(isHtmlContent(mailMessage));
        
        // 플래그
        message.setRead(mailMessage.isSet(Flags.Flag.SEEN));
        message.setFlagged(mailMessage.isSet(Flags.Flag.FLAGGED));
        message.setDeleted(mailMessage.isSet(Flags.Flag.DELETED));
        message.setAnswered(mailMessage.isSet(Flags.Flag.ANSWERED));
        
        // 크기
        message.setSize((long) mailMessage.getSize());
        
        // 첨부파일 여부
        message.setHasAttachments(hasAttachments(mailMessage));
        
        // 사용자 및 폴더
        message.setUsername(username);
        message.setFolder(folderName);
        
        return message;
    }
    
    /**
     * 메시지 ID 추출
     */
    private String getMessageId(javax.mail.Message message) throws MessagingException {
        String[] messageIds = message.getHeader("Message-ID");
        if (messageIds != null && messageIds.length > 0) {
            return messageIds[0];
        }
        // Message-ID가 없는 경우 생성
        return UUID.randomUUID().toString() + "@" + mailDomain;
    }
    
    /**
     * 텍스트 내용 추출
     */
    private String getTextContent(javax.mail.Message message) throws MessagingException, IOException {
        if (message.isMimeType("text/plain")) {
            return (String) message.getContent();
        } else if (message.isMimeType("text/html")) {
            return (String) message.getContent();
        } else if (message.isMimeType("multipart/*")) {
            MimeMultipart multipart = (MimeMultipart) message.getContent();
            return getTextFromMultipart(multipart);
        }
        return "";
    }
    
    /**
     * Multipart에서 텍스트 추출
     */
    private String getTextFromMultipart(MimeMultipart multipart) throws MessagingException, IOException {
        StringBuilder result = new StringBuilder();
        int count = multipart.getCount();
        
        for (int i = 0; i < count; i++) {
            BodyPart bodyPart = multipart.getBodyPart(i);
            
            if (bodyPart.isMimeType("text/plain")) {
                result.append(bodyPart.getContent());
            } else if (bodyPart.isMimeType("text/html")) {
                result.append(bodyPart.getContent());
            } else if (bodyPart.isMimeType("multipart/*")) {
                result.append(getTextFromMultipart((MimeMultipart) bodyPart.getContent()));
            }
        }
        
        return result.toString();
    }
    
    /**
     * HTML 컨텐츠 여부 확인
     */
    private boolean isHtmlContent(javax.mail.Message message) throws MessagingException {
        return message.isMimeType("text/html") || 
               (message.isMimeType("multipart/*") && containsHtml(message));
    }
    
    /**
     * HTML 포함 여부 확인
     */
    private boolean containsHtml(javax.mail.Message message) throws MessagingException {
        try {
            if (message.isMimeType("multipart/*")) {
                MimeMultipart multipart = (MimeMultipart) message.getContent();
                for (int i = 0; i < multipart.getCount(); i++) {
                    if (multipart.getBodyPart(i).isMimeType("text/html")) {
                        return true;
                    }
                }
            }
        } catch (IOException e) {
            log.error("HTML 확인 실패", e);
        }
        return false;
    }
    
    /**
     * 첨부파일 여부 확인
     */
    private boolean hasAttachments(javax.mail.Message message) throws MessagingException {
        try {
            if (message.isMimeType("multipart/*")) {
                MimeMultipart multipart = (MimeMultipart) message.getContent();
                for (int i = 0; i < multipart.getCount(); i++) {
                    BodyPart bodyPart = multipart.getBodyPart(i);
                    if (Part.ATTACHMENT.equalsIgnoreCase(bodyPart.getDisposition()) ||
                        Part.INLINE.equalsIgnoreCase(bodyPart.getDisposition())) {
                        return true;
                    }
                }
            }
        } catch (IOException e) {
            log.error("첨부파일 확인 실패", e);
        }
        return false;
    }
    
    /**
     * SPF 결과 추출
     */
    private String extractSpfResult(String authResults) {
        if (authResults.contains("spf=pass")) return "pass";
        if (authResults.contains("spf=fail")) return "fail";
        if (authResults.contains("spf=softfail")) return "softfail";
        if (authResults.contains("spf=neutral")) return "neutral";
        return "none";
    }
    
    /**
     * DMARC 결과 추출
     */
    private String extractDmarcResult(String authResults) {
        if (authResults.contains("dmarc=pass")) return "pass";
        if (authResults.contains("dmarc=fail")) return "fail";
        return "none";
    }
    
    /**
     * 발송 메시지 저장
     */
    private void saveOutgoingMessage(MailDto mailDto, String messageId) {
        Message message = new Message();
        message.setMessageId(messageId);
        message.setSubject(mailDto.getSubject());
        message.setFromAddress(mailDto.getFrom());
        message.setFromName(mailDto.getFromName());
        message.setToAddresses(mailDto.getTo());
        message.setCcAddresses(mailDto.getCc());
        message.setBccAddresses(mailDto.getBcc());
        message.setContent(mailDto.getContent());
        message.setHtml(mailDto.isHtml());
        message.setSentDate(new Date());
        message.setFolder("Sent");
        message.setUsername(mailDto.getFrom());
        message.setRead(true);
        
        messageRepository.save(message);
    }
    
    /**
     * WebSocket을 통한 실시간 알림
     */
    private void notifyNewMessage(String username, Message message) {
        Map<String, Object> notification = new HashMap<>();
        notification.put("type", "NEW_MAIL");
        notification.put("messageId", message.getMessageId());
        notification.put("subject", message.getSubject());
        notification.put("from", message.getFromAddress());
        notification.put("fromName", message.getFromName());
        notification.put("receivedAt", message.getReceivedDate());
        notification.put("folder", message.getFolder());
        
        messagingTemplate.convertAndSendToUser(
            username,
            "/topic/mail-notifications",
            notification
        );
    }
    
    /**
     * IMAP 연결 설정
     */
    private Properties getImapProperties() {
        Properties props = new Properties();
        props.put("mail.imap.host", imapHost);
        props.put("mail.imap.port", imapPort);
        props.put("mail.imap.starttls.enable", !imapSsl);
        props.put("mail.imap.ssl.enable", imapSsl);
        props.put("mail.imap.auth", "true");
        props.put("mail.imap.connectionpoolsize", "10");
        props.put("mail.imap.connectionpooltimeout", "300000");
        props.put("mail.imap.timeout", "300000");
        props.put("mail.imap.writetimeout", "300000");
        
        // IDLE 지원
        props.put("mail.imap.usesocketchannels", "true");
        props.put("mail.imaps.usesocketchannels", "true");
        
        return props;
    }
    
    /**
     * 사용자 연결 종료
     */
    public void disconnectUser(String username) {
        IMAPStore store = userConnections.remove(username);
        if (store != null && store.isConnected()) {
            try {
                store.close();
            } catch (MessagingException e) {
                log.error("연결 종료 실패: {}", username, e);
            }
        }
    }
    
    /**
     * 메일 예외 클래스
     */
    public static class MailException extends RuntimeException {
        public MailException(String message) {
            super(message);
        }
        
        public MailException(String message, Throwable cause) {
            super(message, cause);
        }
    }
    
    /**
     * 검색 조건 DTO
     */
    @lombok.Data
    public static class SearchCriteria {
        private String folder;
        private String from;
        private String to;
        private String subject;
        private String body;
        private Date startDate;
        private Date endDate;
        private boolean unreadOnly;
        private boolean flaggedOnly;
        private boolean withAttachments;
    }
}