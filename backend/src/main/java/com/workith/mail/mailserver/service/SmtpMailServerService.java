package com.workith.mail.mailserver.service;

import com.workith.mail.common.util.UUIDv7Generator;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.mail.dto.EmailRequest;
import com.workith.mail.mail.dto.EmailResponse;
import com.workith.mail.mail.service.EmailService;
import com.workith.mail.mailserver.entity.MailLog;
import com.workith.mail.mailserver.entity.VirtualUser;
import com.workith.mail.mailserver.repository.MailLogRepository;
import com.workith.mail.mailserver.repository.VirtualUserRepository;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * SMTP 메일 서버 서비스 구현체
 * 
 * Postfix/Dovecot 기반의 실제 메일 서버를 사용하는 서비스입니다.
 * mail.provider=smtp 설정 시 활성화됩니다.
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
public class SmtpMailServerService implements EmailService {

    private final VirtualUserRepository virtualUserRepository;
    private final MailLogRepository mailLogRepository;
    private final VirtualUserService virtualUserService;
    
    @Value("${mail.smtp.host:postfix}")
    private String smtpHost;
    
    @Value("${mail.smtp.port:587}")
    private int smtpPort;
    
    @Value("${mail.smtp.auth:true}")
    private boolean smtpAuth;
    
    @Value("${mail.smtp.starttls:true}")
    private boolean starttls;
    
    @Value("${mail.smtp.ssl:false}")
    private boolean ssl;
    
    @Value("${mail.smtp.timeout:10000}")
    private int timeout;
    
    @Value("${mail.default-from:noreply@wrkth.in}")
    private String defaultFrom;
    
    @Value("${mail.max-message-size:52428800}")
    private long maxMessageSize;
    
    private final AtomicInteger sentCount = new AtomicInteger(0);
    private final AtomicInteger failedCount = new AtomicInteger(0);

    @Override
    @Async
    public CompletableFuture<EmailResponse> sendEmail(EmailRequest emailRequest) {
        log.info("SMTP 메일 발송 시작: to={}, subject={}", 
                emailRequest.getTo(), emailRequest.getSubject());
        
        try {
            // 발송자 확인 및 검증
            VirtualUser sender = validateAndGetSender(emailRequest.getFrom());
            if (!canSendEmail(sender)) {
                throw new IllegalStateException("발송 제한 초과: " + sender.getEmail());
            }
            
            // JavaMailSender 설정
            JavaMailSenderImpl mailSender = createMailSender(sender);
            
            // 메시지 생성
            MimeMessage message = createMimeMessage(mailSender.getSession(), emailRequest);
            
            // 메일 발송
            mailSender.send(message);
            
            // 발송 로그 저장
            saveMailLog(emailRequest, "SENT", null);
            
            // 발송 카운트 업데이트
            virtualUserService.incrementSentCount(sender);
            sentCount.incrementAndGet();
            
            EmailResponse response = EmailResponse.builder()
                    .messageId(message.getMessageID())
                    .success(true)
                    .message("메일이 성공적으로 발송되었습니다")
                    .timestamp(LocalDateTime.now())
                    .build();
            
            log.info("SMTP 메일 발송 성공: messageId={}", response.getMessageId());
            return CompletableFuture.completedFuture(response);
            
        } catch (Exception e) {
            log.error("SMTP 메일 발송 실패: {}", e.getMessage(), e);
            failedCount.incrementAndGet();
            
            // 실패 로그 저장
            saveMailLog(emailRequest, "FAILED", e.getMessage());
            
            EmailResponse response = EmailResponse.builder()
                    .success(false)
                    .message("메일 발송 실패: " + e.getMessage())
                    .timestamp(LocalDateTime.now())
                    .build();
            
            return CompletableFuture.completedFuture(response);
        }
    }

    @Override
    @Async
    public CompletableFuture<Boolean> sendEmail(Message message) {
        EmailRequest request = EmailRequest.builder()
                .fromEmail(message.getFromAddress())
                .toEmails(Collections.singletonList(message.getToAddress()))
                .subject(message.getSubject())
                .textBody(message.getBodyText())
                .htmlBody(message.getBodyHtml())
                .build();
        
        return sendEmail(request).thenApply(EmailResponse::isSuccess);
    }

    @Override
    @Async
    public CompletableFuture<List<EmailResponse>> sendBulkEmails(List<EmailRequest> emailRequests) {
        log.info("대량 메일 발송 시작: {} 건", emailRequests.size());
        
        List<CompletableFuture<EmailResponse>> futures = emailRequests.stream()
                .map(this::sendEmail)
                .collect(Collectors.toList());
        
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(v -> futures.stream()
                        .map(CompletableFuture::join)
                        .collect(Collectors.toList()));
    }

    @Override
    @Async
    public CompletableFuture<EmailResponse> sendEmailWithAttachments(
            EmailRequest emailRequest, List<String> attachmentUrls) {
        // 첨부파일 처리 로직은 MinIO 통합 후 구현
        log.info("첨부파일 포함 메일 발송: attachments={}", attachmentUrls.size());
        return sendEmail(emailRequest);
    }

    @Override
    @Async
    public CompletableFuture<EmailResponse> sendTemplateEmail(
            EmailRequest emailRequest, 
            String templateName, 
            Map<String, Object> templateVariables) {
        // 템플릿 처리 로직 구현
        log.info("템플릿 메일 발송: template={}", templateName);
        return sendEmail(emailRequest);
    }

    @Override
    @Async
    public CompletableFuture<Boolean> sendTestEmail(String toEmail, String subject, String body) {
        EmailRequest request = EmailRequest.builder()
                .fromEmail(defaultFrom)
                .toEmails(Collections.singletonList(toEmail))
                .subject("[TEST] " + subject)
                .textBody(body)
                .build();
        
        return sendEmail(request).thenApply(EmailResponse::isSuccess);
    }

    @Override
    public boolean isServiceAvailable() {
        return testConnection();
    }

    /**
     * SMTP 서버 연결 테스트
     */
    public boolean testConnection() {
        try {
            JavaMailSenderImpl mailSender = createMailSender(null);
            mailSender.testConnection();
            log.info("SMTP 서버 연결 성공: {}:{}", smtpHost, smtpPort);
            return true;
        } catch (Exception e) {
            log.warn("SMTP 서버 연결 실패: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public EmailResponse.Statistics getEmailStatistics() {
        return EmailResponse.Statistics.builder()
                .sentCount(sentCount.get())
                .failedCount(failedCount.get())
                .queuedCount(0)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
    public String getServiceType() {
        return "SMTP";
    }

    @Override
    public EmailResponse.SendingQuota getSendingQuota() {
        // 기본 쿼터 정보 반환
        return EmailResponse.SendingQuota.builder()
                .maxSendRate(100.0)  // 초당 100개
                .max24HourSend(10000.0)  // 일일 10,000개
                .sentLast24Hours((long) sentCount.get())
                .build();
    }

    /**
     * JavaMailSender 생성
     */
    private JavaMailSenderImpl createMailSender(VirtualUser sender) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        mailSender.setHost(smtpHost);
        mailSender.setPort(smtpPort);
        
        if (sender != null && smtpAuth) {
            mailSender.setUsername(sender.getEmail());
            // 실제 구현에서는 암호화된 비밀번호를 복호화해야 함
            mailSender.setPassword(sender.getPassword());
        }
        
        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", String.valueOf(smtpAuth));
        props.put("mail.smtp.starttls.enable", String.valueOf(starttls));
        props.put("mail.smtp.ssl.enable", String.valueOf(ssl));
        props.put("mail.smtp.timeout", String.valueOf(timeout));
        props.put("mail.smtp.connectiontimeout", String.valueOf(timeout));
        props.put("mail.debug", "true");
        
        return mailSender;
    }

    /**
     * MimeMessage 생성
     */
    private MimeMessage createMimeMessage(Session session, EmailRequest emailRequest) 
            throws MessagingException {
        MimeMessage message = new MimeMessage(session);
        
        // 발신자
        String from = emailRequest.getFrom() != null ? emailRequest.getFrom() : defaultFrom;
        message.setFrom(new InternetAddress(from));
        
        // 수신자
        for (String to : emailRequest.getTo()) {
            message.addRecipient(jakarta.mail.Message.RecipientType.TO, 
                    new InternetAddress(to));
        }
        
        // 참조
        if (emailRequest.getCc() != null) {
            for (String cc : emailRequest.getCc()) {
                message.addRecipient(jakarta.mail.Message.RecipientType.CC, 
                        new InternetAddress(cc));
            }
        }
        
        // 숨은 참조
        if (emailRequest.getBcc() != null) {
            for (String bcc : emailRequest.getBcc()) {
                message.addRecipient(jakarta.mail.Message.RecipientType.BCC, 
                        new InternetAddress(bcc));
            }
        }
        
        // 제목
        message.setSubject(emailRequest.getSubject(), "UTF-8");
        
        // 본문
        if (emailRequest.isHtml()) {
            MimeBodyPart htmlPart = new MimeBodyPart();
            htmlPart.setContent(emailRequest.getBody(), "text/html; charset=UTF-8");
            
            Multipart multipart = new MimeMultipart();
            multipart.addBodyPart(htmlPart);
            message.setContent(multipart);
        } else {
            message.setText(emailRequest.getBody(), "UTF-8");
        }
        
        // 헤더 설정
        message.setHeader("X-Mailer", "Workith Mail Server");
        message.setHeader("X-Priority", emailRequest.getPriority() != null ? 
                String.valueOf(emailRequest.getPriority()) : "3");
        message.setSentDate(new Date());
        
        return message;
    }

    /**
     * 발송자 검증
     */
    private VirtualUser validateAndGetSender(String email) {
        final String finalEmail = email != null ? email : defaultFrom;
        
        return virtualUserRepository.findByEmail(finalEmail)
                .orElseThrow(() -> new IllegalArgumentException(
                        "등록되지 않은 발송자: " + finalEmail));
    }

    /**
     * 발송 가능 여부 확인
     */
    private boolean canSendEmail(VirtualUser user) {
        if (!user.isActive()) {
            return false;
        }
        
        // 일일 발송 제한 확인
        if (user.getDailySentCount() >= user.getDailySendLimit()) {
            log.warn("일일 발송 제한 초과: user={}, limit={}", 
                    user.getEmail(), user.getDailySendLimit());
            return false;
        }
        
        // 시간당 발송 제한 확인
        if (user.getHourlySentCount() >= user.getHourlySendLimit()) {
            log.warn("시간당 발송 제한 초과: user={}, limit={}", 
                    user.getEmail(), user.getHourlySendLimit());
            return false;
        }
        
        return true;
    }

    /**
     * 메일 로그 저장
     */
    private void saveMailLog(EmailRequest request, String status, String errorMessage) {
        try {
            MailLog log = MailLog.builder()
                    .messageId(UUIDv7Generator.generateAsString())
                    .fromAddress(request.getFrom() != null ? request.getFrom() : defaultFrom)
                    .toAddress(String.join(",", request.getTo()))
                    .subject(request.getSubject())
                    .status(status)
                    .size(request.getBody() != null ? request.getBody().length() : 0)
                    .errorMessage(errorMessage)
                    .createdAt(LocalDateTime.now())
                    .build();
            
            mailLogRepository.save(log);
        } catch (Exception e) {
            log.error("메일 로그 저장 실패: {}", e.getMessage());
        }
    }
}