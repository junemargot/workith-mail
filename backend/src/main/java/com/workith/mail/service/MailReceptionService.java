package com.workith.mail.service;

import com.workith.mail.domain.entity.*;
import com.workith.mail.domain.enums.MailboxType;
import com.workith.mail.dto.IncomingEmailDto;
import com.workith.mail.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 수신 메일 처리 서비스
 * Lambda에서 파싱된 이메일 데이터를 받아 데이터베이스에 저장하고
 * 가상 메일박스에 배달합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MailReceptionService {

    private final MessageRepository messageRepository;
    private final UserRepository userRepository;
    private final AttachmentRepository attachmentRepository;
    private final MailboxRepository mailboxRepository;
    
    /**
     * 수신된 이메일 처리
     * 
     * @param emailDto Lambda에서 파싱된 이메일 데이터
     */
    @Transactional
    public void processIncomingEmail(IncomingEmailDto emailDto) {
        log.info("이메일 처리 시작: messageId={}", emailDto.getMessageId());
        
        // 1. wrkth.in 도메인 수신자 처리
        List<String> recipients = emailDto.getWorkithRecipients();
        if (recipients == null || recipients.isEmpty()) {
            log.warn("wrkth.in 도메인 수신자가 없습니다: messageId={}", emailDto.getMessageId());
            return;
        }
        
        // 2. 각 수신자별로 메시지 저장
        for (String recipientEmail : recipients) {
            try {
                processForRecipient(emailDto, recipientEmail);
            } catch (Exception e) {
                log.error("수신자 {} 에 대한 이메일 처리 실패: {}", recipientEmail, e.getMessage(), e);
                // 다른 수신자는 계속 처리
            }
        }
        
        log.info("이메일 처리 완료: messageId={}", emailDto.getMessageId());
    }
    
    /**
     * 특정 수신자에 대한 이메일 처리
     */
    private void processForRecipient(IncomingEmailDto emailDto, String recipientEmail) {
        log.debug("수신자 {} 에 대한 이메일 처리", recipientEmail);
        
        // 1. 사용자 찾기
        User user = userRepository.findByEmail(recipientEmail)
                .orElse(null);
        
        if (user == null) {
            log.warn("사용자를 찾을 수 없습니다: email={}", recipientEmail);
            // 사용자가 없어도 나중에 생성될 수 있으므로 로그만 남기고 계속 진행
            return;
        }
        
        // 2. 받은편지함 찾기 또는 생성
        Mailbox inbox = getOrCreateInbox(user);
        
        // 3. 메시지 엔티티 생성
        Message message = Message.builder()
                .messageId(emailDto.getMessageId())
                .fromAddress(emailDto.getFrom())
                .fromName(extractNameFromEmail(emailDto.getFrom()))
                .toAddresses(parseAddresses(emailDto.getTo()))
                .ccAddresses(parseAddresses(emailDto.getCc()))
                .bccAddresses(parseAddresses(emailDto.getBcc()))
                .subject(emailDto.getSubject())
                .bodyText(emailDto.getBodyPlain())
                .bodyHtml(emailDto.getBodyHtml())
                .sentAt(parseDate(emailDto.getDate()))
                .receivedAt(LocalDateTime.now())
                .isRead(false)
                .isStarred(false)
                .isSpam(false)
                .hasAttachments(emailDto.getAttachments() != null && !emailDto.getAttachments().isEmpty())
                .sizeBytes(calculateSize(emailDto))
                .user(user)
                .mailbox(inbox)
                .build();
        
        // S3 정보 저장 (확장 필드 사용)
        message.setS3Bucket(emailDto.getS3Bucket());
        message.setS3Key(emailDto.getS3Key());
        message.setSesMessageId(emailDto.getMessageId());
        
        // 4. 메시지 저장
        message = messageRepository.save(message);
        log.info("메시지 저장 완료: id={}, recipient={}", message.getId(), recipientEmail);
        
        // 5. 첨부파일 처리
        if (emailDto.getAttachments() != null && !emailDto.getAttachments().isEmpty()) {
            saveAttachments(message, emailDto);
        }
    }
    
    /**
     * 받은편지함 찾기 또는 생성
     */
    private Mailbox getOrCreateInbox(User user) {
        return mailboxRepository.findByUserAndName(user, "INBOX")
                .orElseGet(() -> {
                    log.info("받은편지함 생성: userId={}", user.getId());
                    Mailbox inbox = Mailbox.builder()
                            .name("INBOX")
                            .name("받은편지함")
                            .type(MailboxType.INBOX)
                            .user(user)
                            .unreadCount(0)
                            .totalCount(0)
                            .build();
                    return mailboxRepository.save(inbox);
                });
    }
    
    /**
     * 첨부파일 저장
     */
    private void saveAttachments(Message message, IncomingEmailDto emailDto) {
        List<Attachment> attachments = new ArrayList<>();
        
        for (IncomingEmailDto.AttachmentDto dto : emailDto.getAttachments()) {
            Attachment attachment = Attachment.builder()
                    .filename(dto.getFilename())
                    .originalFilename(dto.getFilename())
                    .contentType(dto.getContentType())
                    .sizeBytes(dto.getSize() != null ? dto.getSize().intValue() : 0)
                    .filePath(dto.getS3Key())  // S3 키를 파일 경로로 사용
                    .bucketName(emailDto.getS3Bucket())
                    .objectName(dto.getS3Key())
                    .message(message)
                    .build();
            attachments.add(attachment);
        }
        
        attachmentRepository.saveAll(attachments);
        log.info("첨부파일 {} 개 저장 완료", attachments.size());
    }
    
    /**
     * 이메일 주소에서 이름 추출
     */
    private String extractNameFromEmail(String email) {
        if (email == null) return null;
        
        // "Name <email@domain.com>" 형식 처리
        if (email.contains("<") && email.contains(">")) {
            int start = email.indexOf("<");
            if (start > 0) {
                return email.substring(0, start).trim().replace("\"", "");
            }
        }
        
        // 이메일 주소만 있는 경우
        return email.split("@")[0];
    }
    
    /**
     * 주소 문자열을 List로 변환
     */
    private List<String> parseAddresses(String addresses) {
        if (addresses == null || addresses.trim().isEmpty()) {
            return new ArrayList<>();
        }
        // 콤마로 분리된 주소들을 처리
        return Arrays.asList(addresses.split(","))
                .stream()
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }
    
    /**
     * 날짜 문자열 파싱
     */
    private LocalDateTime parseDate(String dateStr) {
        if (dateStr == null) return LocalDateTime.now();
        
        try {
            // RFC 2822 형식 처리
            // 예: "Mon, 21 Aug 2023 14:30:00 +0900"
            return LocalDateTime.parse(dateStr, 
                    DateTimeFormatter.RFC_1123_DATE_TIME);
        } catch (Exception e) {
            log.warn("날짜 파싱 실패, 현재 시간 사용: {}", dateStr);
            return LocalDateTime.now();
        }
    }
    
    /**
     * 이메일 크기 계산
     */
    private Integer calculateSize(IncomingEmailDto emailDto) {
        int size = 0;
        
        if (emailDto.getBodyPlain() != null) {
            size += emailDto.getBodyPlain().length();
        }
        if (emailDto.getBodyHtml() != null) {
            size += emailDto.getBodyHtml().length();
        }
        if (emailDto.getAttachments() != null) {
            for (IncomingEmailDto.AttachmentDto attachment : emailDto.getAttachments()) {
                if (attachment.getSize() != null) {
                    size += attachment.getSize();
                }
            }
        }
        
        return size;
    }
}