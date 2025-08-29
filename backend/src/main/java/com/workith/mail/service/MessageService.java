package com.workith.mail.service;

import com.workith.mail.common.util.UUIDv7Generator;
import com.workith.mail.domain.entity.Mailbox;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.MailboxType;
import com.workith.mail.dto.MessageDto;
import com.workith.mail.dto.AttachmentDto;
import com.workith.mail.repository.MailboxRepository;
import com.workith.mail.repository.MessageRepository;
import com.workith.mail.repository.UserRepository;
import com.workith.mail.repository.AttachmentRepository;
import com.workith.mail.domain.entity.Attachment;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@Service
@Transactional(readOnly = true)
public class MessageService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final MailboxRepository mailboxRepository;
    private final EmailService emailService;
    private final AttachmentRepository attachmentRepository;
    private FilterService filterService;
    private NotificationService notificationService;
    private FileUploadService fileUploadService;

    @Autowired
    public MessageService(MessageRepository messageRepository, 
                         UserRepository userRepository, 
                         MailboxRepository mailboxRepository,
                         EmailService emailService,
                         AttachmentRepository attachmentRepository) {
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.mailboxRepository = mailboxRepository;
        this.emailService = emailService;
        this.attachmentRepository = attachmentRepository;
    }

    @Autowired
    public void setFilterService(FilterService filterService) {
        this.filterService = filterService;
    }

    @Autowired
    public void setNotificationService(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Autowired(required = false)
    public void setFileUploadService(FileUploadService fileUploadService) {
        this.fileUploadService = fileUploadService;
    }

    /**
     * 메일함의 메시지 목록 조회
     */
    public Page<Message> getMessagesByMailbox(UUID mailboxId, Pageable pageable) {
        // 메일함 타입 확인
        Optional<Mailbox> mailboxOpt = mailboxRepository.findById(mailboxId);
        
        if (mailboxOpt.isPresent()) {
            Mailbox mailbox = mailboxOpt.get();
            System.out.println("Mailbox found - ID: " + mailboxId + ", Type: " + mailbox.getType() + ", Name: " + mailbox.getName());
            
            // 보낸메일함인 경우 sentAt으로 정렬을 바꿔서 전달
            if (mailbox.getType() == MailboxType.SENT) {
                // sentAt으로 정렬하는 새로운 Pageable 생성
                Pageable sentPageable = PageRequest.of(
                    pageable.getPageNumber(), 
                    pageable.getPageSize(), 
                    Sort.by(Sort.Direction.DESC, "sentAt")
                );
                Page<Message> result = messageRepository.findByMailboxId(mailboxId, sentPageable);
                System.out.println("SENT mailbox messages count: " + result.getTotalElements() + ", Content size: " + result.getContent().size());
                if (!result.isEmpty()) {
                    result.getContent().forEach(msg -> {
                        System.out.println("  - Message: id=" + msg.getId() + ", subject=" + msg.getSubject() + 
                                         ", sentAt=" + msg.getSentAt() + ", receivedAt=" + msg.getReceivedAt());
                    });
                }
                return result;
            }
        }
        
        // 기본적으로 receivedAt으로 정렬
        Page<Message> result = messageRepository.findByMailboxIdOrderByReceivedAtDesc(mailboxId, pageable);
        System.out.println("Default mailbox messages count: " + result.getTotalElements() + ", Content size: " + result.getContent().size());
        return result;
    }

    /**
     * 사용자의 모든 메시지 조회
     */
    public Page<Message> getUserMessages(UUID userId, Pageable pageable) {
        return messageRepository.findByUserIdOrderByReceivedAtDesc(userId, pageable);
    }

    /**
     * 읽지 않은 메시지 조회
     */
    public Page<Message> getUnreadMessages(UUID userId, Pageable pageable) {
        return messageRepository.findUnreadMessagesByUserId(userId, pageable);
    }

    /**
     * 별표 표시된 메시지 조회
     */
    public Page<Message> getStarredMessages(UUID userId, Pageable pageable) {
        return messageRepository.findStarredMessagesByUserId(userId, pageable);
    }

    /**
     * 첨부파일이 있는 메시지 조회
     */
    public Page<Message> getMessagesWithAttachments(UUID userId, Pageable pageable) {
        return messageRepository.findMessagesWithAttachmentsByUserId(userId, pageable);
    }

    /**
     * 메시지 ID로 조회
     */
    public Optional<Message> findById(UUID messageId) {
        return messageRepository.findById(messageId);
    }

    /**
     * 메시지 검색
     */
    public Page<Message> searchMessages(UUID userId, String keyword, Pageable pageable) {
        return messageRepository.searchMessages(userId, keyword, pageable);
    }

    /**
     * 날짜 범위로 메시지 조회
     */
    public Page<Message> getMessagesByDateRange(UUID userId, LocalDateTime startDate, LocalDateTime endDate, Pageable pageable) {
        return messageRepository.findMessagesByDateRange(userId, startDate, endDate, pageable);
    }

    /**
     * 메시지 답장 (Reply)
     */
    @Transactional
    public Message replyToMessage(UUID userId, MessageDto.ReplyRequest request) {
        // 원본 메시지 조회
        Message originalMessage = messageRepository.findById(request.getOriginalMessageId())
                .orElseThrow(() -> new IllegalArgumentException("원본 메시지를 찾을 수 없습니다: " + request.getOriginalMessageId()));

        // 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 보낸메일함 조회
        Mailbox sentMailbox = mailboxRepository.findUserMailboxByType(userId, MailboxType.SENT)
                .orElseThrow(() -> new IllegalArgumentException("보낸메일함을 찾을 수 없습니다"));

        // 답장 메시지 생성
        String replySubject = generateReplySubject(originalMessage.getSubject());
        String replyBody = generateReplyBody(request.getBodyText(), originalMessage);
        
        // Thread ID 설정 (원본의 thread ID 또는 원본 ID 사용)
        UUID threadId = originalMessage.getThreadId() != null ? 
                       originalMessage.getThreadId() : originalMessage.getId();

        // 첨부파일 존재 여부 확인
        boolean hasAttachments = request.getAttachmentIds() != null && !request.getAttachmentIds().isEmpty();

        Message replyMessage = Message.builder()
                .messageId(generateMessageId(user.getEmail()))
                .threadId(threadId)
                .user(user)
                .mailbox(sentMailbox)
                .subject(replySubject)
                .fromAddress(user.getEmail())
                .fromName(user.getName())
                .toAddresses(List.of(originalMessage.getFromAddress())) // 원본 발신자에게 답장
                .replyTo(originalMessage.getFromAddress())
                .bodyText(replyBody)
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .labels(request.getLabels())
                .hasAttachments(hasAttachments)
                .isRead(true)
                .sentAt(LocalDateTime.now())
                .receivedAt(LocalDateTime.now())
                .build();

        Message savedMessage = messageRepository.save(replyMessage);

        // 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
        if (hasAttachments) {
            processAttachments(savedMessage, request.getAttachmentIds());
        }

        // 실제 메일 발송
        try {
            emailService.sendMail(savedMessage);
        } catch (Exception e) {
            System.err.println("답장 메일 발송 실패: " + e.getMessage());
        }

        return savedMessage;
    }

    /**
     * 메시지 전체 답장 (Reply All)
     */
    @Transactional
    public Message replyAllToMessage(UUID userId, MessageDto.ReplyRequest request) {
        // 원본 메시지 조회
        Message originalMessage = messageRepository.findById(request.getOriginalMessageId())
                .orElseThrow(() -> new IllegalArgumentException("원본 메시지를 찾을 수 없습니다: " + request.getOriginalMessageId()));

        // 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 보낸메일함 조회
        Mailbox sentMailbox = mailboxRepository.findUserMailboxByType(userId, MailboxType.SENT)
                .orElseThrow(() -> new IllegalArgumentException("보낸메일함을 찾을 수 없습니다"));

        // 답장 수신자 생성 (원본 발신자 + 원본 수신자들, 자신 제외)
        List<String> replyToAddresses = new ArrayList<>();
        replyToAddresses.add(originalMessage.getFromAddress());
        
        List<String> replyCcAddresses = new ArrayList<>();
        if (originalMessage.getToAddresses() != null) {
            for (String address : originalMessage.getToAddresses()) {
                if (!address.equals(user.getEmail())) {
                    replyCcAddresses.add(address);
                }
            }
        }
        if (originalMessage.getCcAddresses() != null) {
            for (String address : originalMessage.getCcAddresses()) {
                if (!address.equals(user.getEmail())) {
                    replyCcAddresses.add(address);
                }
            }
        }

        String replySubject = generateReplySubject(originalMessage.getSubject());
        String replyBody = generateReplyBody(request.getBodyText(), originalMessage);
        
        UUID threadId = originalMessage.getThreadId() != null ? 
                       originalMessage.getThreadId() : originalMessage.getId();

        // 첨부파일 존재 여부 확인
        boolean hasAttachments = request.getAttachmentIds() != null && !request.getAttachmentIds().isEmpty();

        Message replyMessage = Message.builder()
                .messageId(generateMessageId(user.getEmail()))
                .threadId(threadId)
                .user(user)
                .mailbox(sentMailbox)
                .subject(replySubject)
                .fromAddress(user.getEmail())
                .fromName(user.getName())
                .toAddresses(replyToAddresses)
                .ccAddresses(replyCcAddresses)
                .replyTo(originalMessage.getFromAddress())
                .bodyText(replyBody)
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .labels(request.getLabels())
                .hasAttachments(hasAttachments)
                .isRead(true)
                .sentAt(LocalDateTime.now())
                .receivedAt(LocalDateTime.now())
                .build();

        Message savedMessage = messageRepository.save(replyMessage);

        // 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
        if (hasAttachments) {
            processAttachments(savedMessage, request.getAttachmentIds());
        }

        // 실제 메일 발송
        try {
            emailService.sendMail(savedMessage);
        } catch (Exception e) {
            System.err.println("전체 답장 메일 발송 실패: " + e.getMessage());
        }

        return savedMessage;
    }

    /**
     * 메시지 전달 (Forward)
     */
    @Transactional
    public Message forwardMessage(UUID userId, MessageDto.ForwardRequest request) {
        // 원본 메시지 조회
        Message originalMessage = messageRepository.findById(request.getOriginalMessageId())
                .orElseThrow(() -> new IllegalArgumentException("원본 메시지를 찾을 수 없습니다: " + request.getOriginalMessageId()));

        // 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 보낸메일함 조회
        Mailbox sentMailbox = mailboxRepository.findUserMailboxByType(userId, MailboxType.SENT)
                .orElseThrow(() -> new IllegalArgumentException("보낸메일함을 찾을 수 없습니다"));

        // 전달 제목과 본문 생성
        String forwardSubject = generateForwardSubject(originalMessage.getSubject());
        String forwardBody = generateForwardBody(request.getBodyText(), originalMessage);

        // 첨부파일 존재 여부 확인
        boolean hasAttachments = request.getAttachmentIds() != null && !request.getAttachmentIds().isEmpty();

        Message forwardMessage = Message.builder()
                .messageId(generateMessageId(user.getEmail()))
                .user(user)
                .mailbox(sentMailbox)
                .subject(forwardSubject)
                .fromAddress(user.getEmail())
                .fromName(user.getName())
                .toAddresses(request.getToAddresses())
                .ccAddresses(request.getCcAddresses())
                .bccAddresses(request.getBccAddresses())
                .bodyText(forwardBody)
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .labels(request.getLabels())
                .hasAttachments(hasAttachments)
                .isRead(true)
                .sentAt(LocalDateTime.now())
                .receivedAt(LocalDateTime.now())
                .build();

        Message savedMessage = messageRepository.save(forwardMessage);

        // 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
        if (hasAttachments) {
            processAttachments(savedMessage, request.getAttachmentIds());
        }

        // 실제 메일 발송
        try {
            emailService.sendMail(savedMessage);
        } catch (Exception e) {
            System.err.println("전달 메일 발송 실패: " + e.getMessage());
        }

        return savedMessage;
    }

    /**
     * 새 메시지 생성 (메일 발송)
     */
    @Transactional
    public Message sendMessage(UUID userId, MessageDto.Request request) {
        // 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 보낸메일함 조회
        Mailbox sentMailbox = mailboxRepository.findUserMailboxByType(userId, MailboxType.SENT)
                .orElseThrow(() -> new IllegalArgumentException("보낸메일함을 찾을 수 없습니다"));

        // 메시지 ID 생성 (RFC 5322 형식)
        String messageId = generateMessageId(user.getEmail());

        // 첨부파일 존재 여부 확인
        boolean hasAttachments = request.getAttachmentIds() != null && !request.getAttachmentIds().isEmpty();

        Message message = Message.builder()
                .messageId(messageId)
                .user(user)
                .mailbox(sentMailbox)
                .subject(request.getSubject())
                .fromAddress(user.getEmail())
                .fromName(user.getName())
                .toAddresses(request.getToAddresses())
                .ccAddresses(request.getCcAddresses())
                .bccAddresses(request.getBccAddresses())
                .replyTo(request.getReplyTo())
                .bodyText(request.getBodyText())
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .labels(request.getLabels())
                .hasAttachments(hasAttachments)
                .isRead(true) // 보낸 메일은 읽음 처리
                .sentAt(LocalDateTime.now())
                .receivedAt(LocalDateTime.now())
                .build();

        Message savedMessage = messageRepository.save(message);

        // 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
        if (hasAttachments) {
            processAttachments(savedMessage, request.getAttachmentIds());
        }

        // 실제 메일 발송
        try {
            CompletableFuture<Boolean> sendResult = emailService.sendMail(savedMessage);
            // 비동기 처리 결과 로깅 (블로킹하지 않음)
            sendResult.thenAccept(success -> {
                if (success) {
                    System.out.println("메일 발송 성공: " + savedMessage.getMessageId());
                } else {
                    System.err.println("메일 발송 실패: " + savedMessage.getMessageId());
                }
            }).exceptionally(ex -> {
                System.err.println("메일 발송 예외: " + ex.getMessage());
                return null;
            });
        } catch (Exception e) {
            // 메일 발송 실패시 로그만 남기고 메시지는 저장된 상태로 유지
            System.err.println("메일 발송 실패: " + e.getMessage());
        }

        return savedMessage;
    }

    /**
     * 메시지 임시저장 (초안)
     */
    @Transactional
    public Message saveDraft(UUID userId, MessageDto.Request request) {
        // 사용자 조회
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 임시보관함 조회
        Mailbox draftsMailbox = mailboxRepository.findUserMailboxByType(userId, MailboxType.DRAFTS)
                .orElseThrow(() -> new IllegalArgumentException("임시보관함을 찾을 수 없습니다"));

        // 메시지 ID 생성
        String messageId = generateMessageId(user.getEmail());

        // 첨부파일 존재 여부 확인
        boolean hasAttachments = request.getAttachmentIds() != null && !request.getAttachmentIds().isEmpty();

        Message message = Message.builder()
                .messageId(messageId)
                .user(user)
                .mailbox(draftsMailbox)
                .subject(request.getSubject())
                .fromAddress(user.getEmail())
                .fromName(user.getName())
                .toAddresses(request.getToAddresses())
                .ccAddresses(request.getCcAddresses())
                .bccAddresses(request.getBccAddresses())
                .replyTo(request.getReplyTo())
                .bodyText(request.getBodyText())
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .labels(request.getLabels())
                .hasAttachments(hasAttachments)
                .isRead(false)
                .build();

        Message savedMessage = messageRepository.save(message);

        // 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
        if (hasAttachments) {
            processAttachments(savedMessage, request.getAttachmentIds());
        }

        return savedMessage;
    }

    /**
     * 메시지 읽음 상태 변경
     */
    @Transactional
    public void updateReadStatus(UUID messageId, boolean isRead) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("메시지를 찾을 수 없습니다: " + messageId));
        
        messageRepository.updateReadStatus(messageId, isRead);
        
        // 알림 발송
        if (notificationService != null) {
            try {
                String action = isRead ? "읽음" : "읽지 않음";
                notificationService.notifyMessageStatusChange(
                    message.getUser().getEmail(),
                    action,
                    message.getDisplaySubject(),
                    messageId
                );
            } catch (Exception e) {
                System.err.println("메시지 상태 변경 알림 실패: " + e.getMessage());
            }
        }
    }

    /**
     * 메시지 별표 상태 변경
     */
    @Transactional
    public void updateStarredStatus(UUID messageId, boolean isStarred) {
        messageRepository.updateStarredStatus(messageId, isStarred);
    }

    /**
     * 메시지를 다른 메일함으로 이동
     */
    @Transactional
    public void moveMessage(UUID messageId, UUID newMailboxId) {
        // 메시지 존재 확인
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("메시지를 찾을 수 없습니다: " + messageId));

        // 새 메일함 존재 확인
        Mailbox newMailbox = mailboxRepository.findById(newMailboxId)
                .orElseThrow(() -> new IllegalArgumentException("메일함을 찾을 수 없습니다: " + newMailboxId));

        // 같은 사용자의 메일함인지 확인
        if (!message.getUser().getId().equals(newMailbox.getUser().getId())) {
            throw new IllegalArgumentException("다른 사용자의 메일함으로 이동할 수 없습니다");
        }

        String oldMailboxName = message.getMailbox().getName();
        messageRepository.moveMessageToMailbox(messageId, newMailboxId);
        
        // 알림 발송
        if (notificationService != null) {
            try {
                String action = String.format("'%s'에서 '%s'로 이동", oldMailboxName, newMailbox.getName());
                notificationService.notifyMessageStatusChange(
                    message.getUser().getEmail(),
                    action,
                    message.getDisplaySubject(),
                    messageId
                );
                
                // 메일함 업데이트 알림
                long newCount = getUnreadMessageCountByMailbox(newMailboxId);
                long totalCount = messageRepository.countMessagesByMailboxId(newMailboxId);
                notificationService.notifyMailboxUpdate(
                    message.getUser().getEmail(),
                    newMailbox.getName(),
                    newCount,
                    totalCount
                );
            } catch (Exception e) {
                System.err.println("메시지 이동 알림 실패: " + e.getMessage());
            }
        }
    }

    /**
     * 메시지 삭제 (휴지통으로 이동)
     */
    @Transactional
    public void deleteMessage(UUID messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("메시지를 찾을 수 없습니다: " + messageId));

        // 이미 휴지통에 있는 경우 영구 삭제
        if (message.getMailbox().getType().equals(MailboxType.TRASH)) {
            messageRepository.delete(message);
        } else {
            // 휴지통으로 이동
            Mailbox trashMailbox = mailboxRepository.findUserMailboxByType(message.getUser().getId(), MailboxType.TRASH)
                    .orElseThrow(() -> new IllegalArgumentException("휴지통을 찾을 수 없습니다"));
            
            moveMessage(messageId, trashMailbox.getId());
        }
    }

    /**
     * 메시지 영구 삭제
     */
    @Transactional
    public void permanentlyDeleteMessage(UUID messageId) {
        if (!messageRepository.existsById(messageId)) {
            throw new IllegalArgumentException("메시지를 찾을 수 없습니다: " + messageId);
        }
        messageRepository.deleteById(messageId);
    }

    /**
     * 읽지 않은 메시지 개수 조회
     */
    public long getUnreadMessageCount(UUID userId) {
        return messageRepository.countUnreadMessagesByUserId(userId);
    }

    /**
     * 메일함의 읽지 않은 메시지 개수 조회
     */
    public long getUnreadMessageCountByMailbox(UUID mailboxId) {
        return messageRepository.countUnreadMessagesByMailboxId(mailboxId);
    }

    /**
     * Message ID 생성
     */
    private String generateMessageId(String email) {
        String domain = email.substring(email.indexOf('@') + 1);
        return UUIDv7Generator.generateAsString() + "@" + domain;
    }

    /**
     * 답장 제목 생성
     */
    private String generateReplySubject(String originalSubject) {
        if (originalSubject == null || originalSubject.trim().isEmpty()) {
            return "Re: (제목 없음)";
        }
        
        // 이미 Re: 가 있는 경우 중복 추가하지 않음
        if (originalSubject.toLowerCase().startsWith("re:")) {
            return originalSubject;
        }
        
        return "Re: " + originalSubject;
    }

    /**
     * 전달 제목 생성
     */
    private String generateForwardSubject(String originalSubject) {
        if (originalSubject == null || originalSubject.trim().isEmpty()) {
            return "Fwd: (제목 없음)";
        }
        
        // 이미 Fwd: 가 있는 경우 중복 추가하지 않음
        if (originalSubject.toLowerCase().startsWith("fwd:")) {
            return originalSubject;
        }
        
        return "Fwd: " + originalSubject;
    }

    /**
     * 답장 본문 생성 (원본 메시지 인용)
     */
    private String generateReplyBody(String newContent, Message originalMessage) {
        StringBuilder replyBody = new StringBuilder();
        
        if (newContent != null && !newContent.trim().isEmpty()) {
            replyBody.append(newContent).append("\n\n");
        }
        
        replyBody.append("---------- 원본 메시지 ----------\n");
        replyBody.append("보낸사람: ").append(originalMessage.getDisplayFrom()).append("\n");
        replyBody.append("날짜: ").append(originalMessage.getSentAt() != null ? 
                         originalMessage.getSentAt().toString() : "알 수 없음").append("\n");
        replyBody.append("받는사람: ");
        if (originalMessage.getToAddresses() != null && !originalMessage.getToAddresses().isEmpty()) {
            replyBody.append(String.join(", ", originalMessage.getToAddresses()));
        }
        replyBody.append("\n");
        
        if (originalMessage.getCcAddresses() != null && !originalMessage.getCcAddresses().isEmpty()) {
            replyBody.append("참조: ").append(String.join(", ", originalMessage.getCcAddresses())).append("\n");
        }
        
        replyBody.append("제목: ").append(originalMessage.getDisplaySubject()).append("\n\n");
        
        String originalContent = originalMessage.getBodyText() != null ? 
                                originalMessage.getBodyText() : "";
        
        // 원본 내용을 > 기호로 인용
        String[] lines = originalContent.split("\n");
        for (String line : lines) {
            replyBody.append("> ").append(line).append("\n");
        }
        
        return replyBody.toString();
    }

    /**
     * 전달 본문 생성 (원본 메시지 포함)
     */
    private String generateForwardBody(String newContent, Message originalMessage) {
        StringBuilder forwardBody = new StringBuilder();
        
        if (newContent != null && !newContent.trim().isEmpty()) {
            forwardBody.append(newContent).append("\n\n");
        }
        
        forwardBody.append("---------- 전달된 메시지 ----------\n");
        forwardBody.append("보낸사람: ").append(originalMessage.getDisplayFrom()).append("\n");
        forwardBody.append("날짜: ").append(originalMessage.getSentAt() != null ? 
                          originalMessage.getSentAt().toString() : "알 수 없음").append("\n");
        forwardBody.append("받는사람: ");
        if (originalMessage.getToAddresses() != null && !originalMessage.getToAddresses().isEmpty()) {
            forwardBody.append(String.join(", ", originalMessage.getToAddresses()));
        }
        forwardBody.append("\n");
        
        if (originalMessage.getCcAddresses() != null && !originalMessage.getCcAddresses().isEmpty()) {
            forwardBody.append("참조: ").append(String.join(", ", originalMessage.getCcAddresses())).append("\n");
        }
        
        forwardBody.append("제목: ").append(originalMessage.getDisplaySubject()).append("\n\n");
        
        String originalContent = originalMessage.getBodyText() != null ? 
                                originalMessage.getBodyText() : "";
        forwardBody.append(originalContent);
        
        return forwardBody.toString();
    }

    /**
     * Entity를 DTO로 변환
     */
    public MessageDto.Response toDto(Message message) {
        MessageDto.Response dto = new MessageDto.Response();
        dto.setId(message.getId());
        dto.setMessageId(message.getMessageId());
        dto.setThreadId(message.getThreadId());
        dto.setUserId(message.getUser().getId());
        dto.setMailboxId(message.getMailbox().getId());
        dto.setSubject(message.getSubject());
        dto.setFromAddress(message.getFromAddress());
        dto.setFromName(message.getFromName());
        
        dto.setToAddresses(message.getToAddresses() != null ? message.getToAddresses() : new ArrayList<>());
        dto.setCcAddresses(message.getCcAddresses() != null ? message.getCcAddresses() : new ArrayList<>());
        dto.setBccAddresses(message.getBccAddresses() != null ? message.getBccAddresses() : new ArrayList<>());
        dto.setFlags(message.getFlags() != null ? message.getFlags() : new ArrayList<>());
        dto.setLabels(message.getLabels() != null ? message.getLabels() : new ArrayList<>());

        dto.setReplyTo(message.getReplyTo());
        dto.setBodyText(message.getBodyText());
        dto.setBodyHtml(message.getBodyHtml());
        dto.setPriority(message.getPriority());
        dto.setImportance(message.getImportance());
        dto.setSizeBytes(message.getSizeBytes() != null ? message.getSizeBytes().longValue() : 0L);
        dto.setHasAttachments(message.getHasAttachments());
        dto.setIsRead(message.getIsRead());
        dto.setIsStarred(message.getIsStarred());
        dto.setIsSpam(message.getIsSpam());
        dto.setSentAt(message.getSentAt());
        dto.setReceivedAt(message.getReceivedAt());
        dto.setCreatedAt(message.getCreatedAt());
        dto.setUpdatedAt(message.getUpdatedAt());

        // 첨부파일 정보 설정
        if (message.getHasAttachments()) {
            List<Attachment> attachments = attachmentRepository.findByMessageIdOrderByCreatedAtDesc(message.getId());
            List<UUID> attachmentIds = attachments.stream()
                    .map(Attachment::getId)
                    .toList();
            dto.setAttachmentIds(attachmentIds);
            dto.setAttachmentCount(attachments.size());
            
            // 첨부파일 상세 정보 추가 - 프론트엔드 호환성을 위해
            List<AttachmentDto.Info> attachmentInfos = attachments.stream()
                    .map(attachment -> AttachmentDto.Info.builder()
                            .id(attachment.getId())
                            .displayName(attachment.getOriginalFilename())
                            .contentType(attachment.getContentType())
                            .formattedSize(formatFileSize(attachment.getSizeBytes()))
                            .downloadUrl("/api/v1/attachments/" + attachment.getId() + "/download")
                            .fileType(getFileType(attachment.getContentType()))
                            .createdAt(attachment.getCreatedAt())
                            .isInline(attachment.getIsInline())
                            .build())
                    .toList();
            dto.setAttachments(attachmentInfos);
        } else {
            dto.setAttachmentIds(new ArrayList<>());
            dto.setAttachmentCount(0);
            dto.setAttachments(new ArrayList<>());
        }

        return dto;
    }

    /**
     * 새 메일 수신 처리 (필터 자동 적용 포함)
     */
    @Transactional
    public Message receiveMessage(MessageDto.ReceiveRequest request) {
        // 수신자 조회
        User user = userRepository.findByEmail(request.getToAddress())
                .orElseThrow(() -> new IllegalArgumentException("수신자를 찾을 수 없습니다: " + request.getToAddress()));

        // 받은메일함 조회
        Mailbox inboxMailbox = mailboxRepository.findUserMailboxByType(user.getId(), MailboxType.INBOX)
                .orElseThrow(() -> new IllegalArgumentException("받은메일함을 찾을 수 없습니다"));

        // 메시지 생성
        Message message = Message.builder()
                .messageId(request.getMessageId())
                .threadId(request.getThreadId())
                .user(user)
                .mailbox(inboxMailbox)
                .subject(request.getSubject())
                .fromAddress(request.getFromAddress())
                .fromName(request.getFromName())
                .toAddresses(request.getToAddresses())
                .ccAddresses(request.getCcAddresses())
                .bccAddresses(request.getBccAddresses())
                .replyTo(request.getReplyTo())
                .bodyText(request.getBodyText())
                .bodyHtml(request.getBodyHtml())
                .priority(request.getPriority())
                .importance(request.getImportance())
                .flags(request.getFlags())
                .labels(request.getLabels())
                .sizeBytes(request.getSizeBytes())
                .hasAttachments(request.getHasAttachments())
                .isRead(false) // 수신된 메일은 기본적으로 읽지 않음
                .isStarred(false)
                .isSpam(false)
                .sentAt(request.getSentAt())
                .receivedAt(LocalDateTime.now())
                .build();

        // 메시지 저장
        Message savedMessage = messageRepository.save(message);

        // 새 메일 도착 알림 발송
        if (notificationService != null) {
            try {
                notificationService.notifyNewMessage(
                    user.getEmail(),
                    request.getFromName() != null ? request.getFromName() : request.getFromAddress(),
                    request.getSubject(),
                    savedMessage.getId()
                );
                
                // 받은메일함 업데이트 알림
                long unreadCount = getUnreadMessageCountByMailbox(inboxMailbox.getId());
                long totalCount = messageRepository.countMessagesByMailboxId(inboxMailbox.getId());
                notificationService.notifyMailboxUpdate(
                    user.getEmail(),
                    "받은메일함",
                    unreadCount,
                    totalCount
                );
            } catch (Exception e) {
                System.err.println("새 메일 알림 실패: " + e.getMessage());
            }
        }

        // 필터 자동 적용
        if (filterService != null) {
            try {
                List<String> appliedActions = filterService.applyFiltersToMessage(savedMessage.getId());
                if (!appliedActions.isEmpty()) {
                    // 필터 적용으로 메시지가 변경되었을 수 있으므로 다시 조회
                    savedMessage = messageRepository.findById(savedMessage.getId()).orElse(savedMessage);
                    System.out.println("메일 수신 시 필터 적용됨: 메시지=" + savedMessage.getId() + 
                                     ", 적용 액션=" + appliedActions);
                    
                    // 필터 실행 알림
                    if (notificationService != null) {
                        try {
                            notificationService.notifyFilterExecution(
                                user.getEmail(),
                                "자동 필터",
                                1
                            );
                        } catch (Exception e) {
                            System.err.println("필터 실행 알림 실패: " + e.getMessage());
                        }
                    }
                }
            } catch (Exception e) {
                System.err.println("메일 수신 시 필터 적용 실패: " + e.getMessage());
                // 필터 적용 실패가 메일 수신을 방해하지 않도록 예외를 삼킴
            }
        }

        return savedMessage;
    }

    /**
     * 기존 메일들에 필터 일괄 적용
     */
    @Transactional
    public void applyFiltersToExistingMessages(UUID userId, UUID filterId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));

        // 사용자의 모든 메시지 조회 (페이징 처리)
        int pageSize = 100;
        int page = 0;
        Pageable pageable = PageRequest.of(page, pageSize);
        Page<Message> messagePage;
        int totalProcessed = 0;

        do {
            messagePage = messageRepository.findByUserIdOrderByReceivedAtDesc(userId, pageable);
            
            for (Message message : messagePage.getContent()) {
                try {
                    if (filterService != null) {
                        List<String> appliedActions = filterService.applyFiltersToMessage(message.getId());
                        if (!appliedActions.isEmpty()) {
                            totalProcessed++;
                        }
                    }
                } catch (Exception e) {
                    System.err.println("필터 일괄 적용 실패: 메시지=" + message.getId() + 
                                     ", 오류=" + e.getMessage());
                }
            }
            
            page++;
            pageable = PageRequest.of(page, pageSize);
            
        } while (messagePage.hasNext());

        System.out.println("기존 메일에 필터 일괄 적용 완료: 사용자=" + userId + 
                          ", 처리된 메시지 수=" + totalProcessed);
    }

    /**
     * 파일 크기를 사람이 읽기 쉬운 형태로 변환
     */
    private String formatFileSize(Integer bytes) {
        if (bytes == null || bytes == 0) return "0 Bytes";
        
        int k = 1024;
        String[] sizes = {"Bytes", "KB", "MB", "GB"};
        int i = (int) Math.floor(Math.log(bytes) / Math.log(k));
        
        return String.format("%.2f %s", bytes / Math.pow(k, i), sizes[Math.min(i, sizes.length - 1)]);
    }

    /**
     * Content-Type으로부터 파일 타입 분류
     */
    private String getFileType(String contentType) {
        if (contentType == null) return "file";
        
        if (contentType.startsWith("image/")) return "image";
        if (contentType.startsWith("video/")) return "video";
        if (contentType.startsWith("audio/")) return "audio";
        if (contentType.contains("pdf")) return "pdf";
        if (contentType.contains("word") || contentType.contains("document")) return "document";
        if (contentType.contains("sheet") || contentType.contains("excel")) return "spreadsheet";
        if (contentType.contains("presentation") || contentType.contains("powerpoint")) return "presentation";
        if (contentType.contains("zip") || contentType.contains("compressed")) return "archive";
        if (contentType.startsWith("text/")) return "text";
        
        return "file";
    }

    /**
     * 첨부파일 처리 - 업로드된 첨부파일들을 메시지와 연결
     * MinIO에 업로드된 파일들을 메시지 엔티티와 연결하여 관계 설정
     * 
     * @param message 첨부파일을 연결할 메시지
     * @param attachmentIds 연결할 첨부파일 UUID 목록
     */
    @Transactional
    private void processAttachments(Message message, List<UUID> attachmentIds) {
        if (attachmentIds == null || attachmentIds.isEmpty()) {
            return;
        }

        try {
            // 첨부파일 조회 및 메시지 연결
            List<Attachment> attachments = attachmentRepository.findAllById(attachmentIds);
            
            // 존재하지 않는 첨부파일 ID 확인
            List<UUID> foundIds = attachments.stream()
                    .map(Attachment::getId)
                    .toList();
            
            List<UUID> notFoundIds = attachmentIds.stream()
                    .filter(id -> !foundIds.contains(id))
                    .toList();
            
            if (!notFoundIds.isEmpty()) {
                System.err.println("존재하지 않는 첨부파일 ID들: " + notFoundIds);
                // 존재하지 않는 ID가 있어도 처리 계속 진행
            }

            // 각 첨부파일을 메시지와 연결
            for (Attachment attachment : attachments) {
                // 이미 다른 메시지에 연결된 첨부파일인지 확인
                if (attachment.getMessage() != null) {
                    System.err.println("첨부파일이 이미 다른 메시지에 연결되어 있습니다: " + 
                                     attachment.getId() + " -> " + attachment.getMessage().getId());
                    continue;
                }

                // 메시지와 연결
                attachment.setMessage(message);
                attachmentRepository.save(attachment);
            }

            System.out.println("첨부파일 처리 완료 - 메시지: " + message.getId() + 
                             ", 연결된 파일 수: " + attachments.size());

        } catch (Exception e) {
            System.err.println("첨부파일 처리 중 오류 발생 - 메시지: " + message.getId() + 
                             ", 오류: " + e.getMessage());
            // 첨부파일 처리 실패가 메일 발송을 방해하지 않도록 예외를 삼킴
        }
    }

    /**
     * 메시지 저장
     */
    @Transactional
    public Message save(Message message) {
        return messageRepository.save(message);
    }
}