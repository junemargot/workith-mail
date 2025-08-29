package com.workith.mail.mailserver.service;

import com.workith.mail.domain.entity.Message;
import com.workith.mail.domain.entity.User;
import com.workith.mail.mailserver.filter.dto.MessageMetadata;
import com.workith.mail.repository.MessageRepository;
import com.workith.mail.repository.UserRepository;
import com.workith.mail.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.Address;
import jakarta.mail.Header;
import jakarta.mail.Message.RecipientType;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 메시지 처리 서비스
 * 메일 메타데이터 추출, 저장, 알림 처리
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MessageProcessingService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    /**
     * MIME 메시지에서 메타데이터 추출
     */
    public MessageMetadata extractMetadata(MimeMessage message) throws MessagingException, IOException {
        MessageMetadata.MessageMetadataBuilder builder = MessageMetadata.builder();
        
        // 기본 정보 추출
        builder.messageId(message.getMessageID());
        builder.subject(decodeText(message.getSubject()));
        builder.sentDate(message.getSentDate());
        builder.receivedDate(new Date());
        
        // 발신자 정보
        Address[] fromAddresses = message.getFrom();
        if (fromAddresses != null && fromAddresses.length > 0) {
            InternetAddress from = (InternetAddress) fromAddresses[0];
            builder.from(from.getAddress());
            builder.fromName(decodeText(from.getPersonal()));
        }
        
        // 수신자 정보
        builder.to(extractRecipients(message, RecipientType.TO));
        builder.cc(extractRecipients(message, RecipientType.CC));
        builder.bcc(extractRecipients(message, RecipientType.BCC));
        
        // Reply-To
        Address[] replyTo = message.getReplyTo();
        if (replyTo != null && replyTo.length > 0) {
            builder.replyTo(((InternetAddress) replyTo[0]).getAddress());
        }
        
        // Content-Type
        builder.contentType(message.getContentType());
        
        // 메시지 크기 계산
        builder.size(calculateMessageSize(message));
        
        // 본문 및 첨부파일 처리
        processMessageContent(message, builder);
        
        // 헤더 추출
        Map<String, String> headers = extractHeaders(message);
        builder.headers(headers);
        
        // SPF/DKIM/DMARC 결과 추출
        builder.spfResult(headers.get("Received-SPF"));
        builder.dkimResult(headers.get("DKIM-Signature"));
        builder.dmarcResult(headers.get("DMARC-Status"));
        
        // 발신 IP 추출
        builder.senderIp(extractSenderIp(headers));
        
        // 중요도
        builder.priority(headers.getOrDefault("X-Priority", 
            headers.getOrDefault("Importance", "normal")));
        
        return builder.build();
    }
    
    /**
     * 메타데이터를 데이터베이스에 저장
     */
    @Transactional
    public Long saveMetadata(MessageMetadata metadata) {
        log.info("메타데이터 저장 시작: messageId={}", metadata.getMessageId());
        
        // 메시지 엔티티 생성
        Message message = Message.builder()
            .messageId(metadata.getMessageId())
            .subject(metadata.getSubject())
            .fromAddress(metadata.getFrom())
            .toAddresses(metadata.getTo())  // List<String> 직접 전달
            .ccAddresses(metadata.getCc() != null ? metadata.getCc() : new ArrayList<>())
            .bccAddresses(metadata.getBcc() != null ? metadata.getBcc() : new ArrayList<>())
            .sentAt(metadata.getSentDate() != null ? 
                metadata.getSentDate().toInstant()
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDateTime() : null)
            .receivedAt(LocalDateTime.now())
            .sizeBytes(metadata.getSize() != null ? metadata.getSize().intValue() : 0)
            .hasAttachments(metadata.getAttachmentCount() > 0)
            .isRead(false)
            .isStarred(false)
            .isSpam(false)
            .spamScore(0.0)
            .build();
        
        // 각 수신자별로 메시지 저장 (멀티테넌트)
        Long savedMessageId = null;
        for (String recipientEmail : metadata.getTo()) {
            Optional<User> userOpt = userRepository.findByEmail(recipientEmail);
            
            if (userOpt.isPresent()) {
                User user = userOpt.get();
                message.setUser(user);  // User 엔티티 직접 설정
                message.setUserId(user.getId());  // Transient 필드도 설정
                
                // 받은편지함 설정 (기본값 - inbox)
                // TODO: 실제 사용자의 inbox mailbox 조회
                message.setMailboxId(1L); // Transient 필드 설정
                
                Message saved = messageRepository.save(message);
                savedMessageId = saved.getId().getMostSignificantBits();  // UUID를 Long으로 변환
                
                // 실시간 알림 전송
                try {
                    notificationService.sendNewMailNotification(user.getId(), saved.getId().toString());
                    log.info("새 메일 알림 전송: userId={}, messageId={}", user.getId(), saved.getId());
                } catch (Exception e) {
                    log.error("알림 전송 실패: {}", e.getMessage());
                }
            } else {
                log.warn("사용자를 찾을 수 없음: {}", recipientEmail);
            }
        }
        
        return savedMessageId;
    }
    
    /**
     * 새 메일 알림 전송
     */
    public void sendNewMailNotification(String username) {
        try {
            Optional<User> userOpt = userRepository.findByEmail(username);
            if (userOpt.isPresent()) {
                User user = userOpt.get();
                notificationService.sendNewMailNotification(user.getId(), "");
                log.info("IMAP IDLE 알림 전송 완료: user={}", username);
            }
        } catch (Exception e) {
            log.error("IMAP IDLE 알림 전송 실패: {}", e.getMessage(), e);
        }
    }
    
    /**
     * 수신자 목록 추출
     */
    private List<String> extractRecipients(MimeMessage message, RecipientType type) 
            throws MessagingException {
        Address[] addresses = message.getRecipients(type);
        if (addresses == null || addresses.length == 0) {
            return new ArrayList<>();
        }
        
        return Arrays.stream(addresses)
            .map(addr -> ((InternetAddress) addr).getAddress())
            .collect(Collectors.toList());
    }
    
    /**
     * 메시지 본문 및 첨부파일 처리
     */
    private void processMessageContent(MimeMessage message, 
            MessageMetadata.MessageMetadataBuilder builder) 
            throws MessagingException, IOException {
        
        List<MessageMetadata.AttachmentInfo> attachments = new ArrayList<>();
        StringBuilder textContent = new StringBuilder();
        StringBuilder htmlContent = new StringBuilder();
        
        // Content 처리
        Object content = message.getContent();
        if (content instanceof String) {
            // 단순 텍스트
            if (message.isMimeType("text/html")) {
                htmlContent.append((String) content);
            } else {
                textContent.append((String) content);
            }
        } else if (content instanceof Multipart) {
            // Multipart 메시지
            processMultipart((Multipart) content, textContent, htmlContent, attachments);
        }
        
        builder.textContent(textContent.toString());
        builder.htmlContent(htmlContent.toString());
        builder.attachments(attachments);
        builder.attachmentCount(attachments.size());
    }
    
    /**
     * Multipart 메시지 처리
     */
    private void processMultipart(Multipart multipart, 
            StringBuilder textContent, StringBuilder htmlContent,
            List<MessageMetadata.AttachmentInfo> attachments) 
            throws MessagingException, IOException {
        
        int count = multipart.getCount();
        for (int i = 0; i < count; i++) {
            Part part = multipart.getBodyPart(i);
            String disposition = part.getDisposition();
            
            if (disposition != null && 
                (disposition.equalsIgnoreCase(Part.ATTACHMENT) || 
                 disposition.equalsIgnoreCase(Part.INLINE))) {
                // 첨부파일
                MessageMetadata.AttachmentInfo attachment = MessageMetadata.AttachmentInfo.builder()
                    .fileName(decodeText(part.getFileName()))
                    .contentType(part.getContentType())
                    .size((long) part.getSize())
                    .contentId(extractContentId(part))
                    .inline(disposition.equalsIgnoreCase(Part.INLINE))
                    .build();
                attachments.add(attachment);
                
            } else if (part.isMimeType("text/plain")) {
                // 텍스트 본문
                textContent.append((String) part.getContent());
                
            } else if (part.isMimeType("text/html")) {
                // HTML 본문
                htmlContent.append((String) part.getContent());
                
            } else if (part.getContent() instanceof Multipart) {
                // 중첩된 Multipart
                processMultipart((Multipart) part.getContent(), 
                    textContent, htmlContent, attachments);
            }
        }
    }
    
    /**
     * 메시지 크기 계산
     */
    private Long calculateMessageSize(MimeMessage message) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            message.writeTo(baos);
            return (long) baos.size();
        } catch (Exception e) {
            log.error("메시지 크기 계산 실패", e);
            return 0L;
        }
    }
    
    /**
     * 헤더 추출
     */
    private Map<String, String> extractHeaders(MimeMessage message) 
            throws MessagingException {
        Map<String, String> headers = new HashMap<>();
        
        Enumeration<Header> allHeaders = message.getAllHeaders();
        while (allHeaders.hasMoreElements()) {
            Header header = allHeaders.nextElement();
            headers.put(header.getName(), header.getValue());
        }
        
        return headers;
    }
    
    /**
     * 발신 IP 추출
     */
    private String extractSenderIp(Map<String, String> headers) {
        String received = headers.get("Received");
        if (received != null) {
            // IP 주소 패턴 매칭
            String ipPattern = "\\b(?:[0-9]{1,3}\\.){3}[0-9]{1,3}\\b";
            java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(ipPattern);
            java.util.regex.Matcher matcher = pattern.matcher(received);
            if (matcher.find()) {
                return matcher.group();
            }
        }
        return null;
    }
    
    /**
     * Content-ID 추출
     */
    private String extractContentId(Part part) throws MessagingException {
        String[] contentIds = part.getHeader("Content-ID");
        if (contentIds != null && contentIds.length > 0) {
            String contentId = contentIds[0];
            // < > 제거
            if (contentId.startsWith("<") && contentId.endsWith(">")) {
                return contentId.substring(1, contentId.length() - 1);
            }
            return contentId;
        }
        return null;
    }
    
    /**
     * MIME 인코딩된 텍스트 디코딩
     */
    private String decodeText(String encodedText) {
        if (encodedText == null) {
            return null;
        }
        
        try {
            return MimeUtility.decodeText(encodedText);
        } catch (Exception e) {
            log.error("텍스트 디코딩 실패: {}", encodedText, e);
            return encodedText;
        }
    }
}