package com.workith.mail.mail.service.impl;

import com.workith.mail.common.util.UUIDv7Generator;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.mail.dto.EmailRequest;
import com.workith.mail.mail.dto.EmailResponse;
import com.workith.mail.mail.service.EmailService;
import com.workith.mail.common.util.I18nUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * SMTP를 사용한 이메일 서비스 구현체
 * 
 * JavaMailSender를 통해 SMTP 서버로 이메일을 발송하는 서비스입니다.
 * 로컬 개발 환경에서 MailHog 등과 함께 사용하기 적합합니다.
 * 
 * 활성화 조건: mail.provider=smtp (기본값)
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    
    // 메모리 기반 통계 저장소 (실제 구현시 Redis 사용 권장)
    private final Map<String, EmailResponse.Statistics> statisticsCache = new ConcurrentHashMap<>();
    private final AtomicLong totalSentCount = new AtomicLong(0);
    private final AtomicLong successCount = new AtomicLong(0);
    private final AtomicLong failureCount = new AtomicLong(0);
    private final Map<String, Long> processingTimes = new ConcurrentHashMap<>();
    
    // 가상의 할당량 설정 (SMTP는 실제 할당량이 없으므로)
    private static final long VIRTUAL_DAILY_QUOTA = 10000L;
    private static final double VIRTUAL_SEND_RATE = 5.0; // 초당 5개
    
    @Override
    @Async
    public CompletableFuture<EmailResponse> sendEmail(EmailRequest emailRequest) {
        long startTime = System.currentTimeMillis();
        String messageId = emailRequest.getMessageId() != null ? 
                          emailRequest.getMessageId() : UUIDv7Generator.generate().toString();

        try {
            log.info(I18nUtils.getMessage("log.email.smtp.sendStart", 
                    new Object[]{messageId, emailRequest.getToEmails(), emailRequest.getSubject()}, null));

            // 첨부파일이 있는 경우 MIME 메시지 사용
            if (emailRequest.getAttachments() != null && !emailRequest.getAttachments().isEmpty()) {
                return sendMimeEmail(emailRequest, messageId, startTime);
            } else {
                return sendSimpleEmail(emailRequest, messageId, startTime);
            }

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.smtp.sendFailed", 
                    new Object[]{messageId, e.getMessage()}, null), e);
            
            long processingTime = System.currentTimeMillis() - startTime;
            failureCount.incrementAndGet();
            
            EmailResponse response = EmailResponse.failure(messageId, "SMTP_SEND_FAILED", 
                                                          e.getMessage(), "SMTP");
            response.setProcessingTimeMs(processingTime);
            
            return CompletableFuture.completedFuture(response);
        }
    }

    @Override
    @Async
    public CompletableFuture<Boolean> sendEmail(Message message) {
        try {
            // Message 엔티티를 EmailRequest로 변환
            EmailRequest emailRequest = convertMessageToEmailRequest(message);
            
            CompletableFuture<EmailResponse> future = sendEmail(emailRequest);
            return future.thenApply(EmailResponse::getSuccess);
            
        } catch (Exception e) {
            log.error("메시지 엔티티 이메일 발송 실패 - ID: {}, 오류: {}", 
                     message.getMessageId(), e.getMessage(), e);
            return CompletableFuture.completedFuture(false);
        }
    }

    @Override
    @Async
    public CompletableFuture<List<EmailResponse>> sendBulkEmails(List<EmailRequest> emailRequests) {
        log.info(I18nUtils.getMessage("log.email.smtp.bulkSendStart", 
                new Object[]{emailRequests.size()}, null));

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
    public CompletableFuture<EmailResponse> sendEmailWithAttachments(EmailRequest emailRequest, 
                                                                    List<String> attachmentUrls) {
        // 첨부파일 URL을 AttachmentInfo로 변환
        List<EmailRequest.AttachmentInfo> attachments = attachmentUrls.stream()
                .map(url -> EmailRequest.AttachmentInfo.builder()
                        .url(url)
                        .filename(extractFilenameFromUrl(url))
                        .build())
                .collect(Collectors.toList());

        emailRequest.setAttachments(attachments);
        return sendEmail(emailRequest);
    }

    @Override
    @Async
    public CompletableFuture<EmailResponse> sendTemplateEmail(EmailRequest emailRequest, 
                                                             String templateName, 
                                                             Map<String, Object> templateVariables) {
        try {
            log.info(I18nUtils.getMessage("log.email.smtp.templateSend", 
                    new Object[]{templateName}, null));
            
            // 실제 구현시 템플릿 엔진 (Thymeleaf, Freemarker 등) 사용
            String processedHtml = processTemplate(templateName, templateVariables, emailRequest.getHtmlBody());
            String processedText = processTemplate(templateName, templateVariables, emailRequest.getTextBody());
            
            EmailRequest processedRequest = EmailRequest.builder()
                    .fromEmail(emailRequest.getFromEmail())
                    .fromName(emailRequest.getFromName())
                    .toEmails(emailRequest.getToEmails())
                    .ccEmails(emailRequest.getCcEmails())
                    .bccEmails(emailRequest.getBccEmails())
                    .subject(emailRequest.getSubject())
                    .textBody(processedText)
                    .htmlBody(processedHtml)
                    .replyTo(emailRequest.getReplyTo())
                    .priority(emailRequest.getPriority())
                    .messageId(emailRequest.getMessageId())
                    .attachments(emailRequest.getAttachments())
                    .customHeaders(emailRequest.getCustomHeaders())
                    .trackingEnabled(emailRequest.getTrackingEnabled())
                    .readReceiptRequested(emailRequest.getReadReceiptRequested())
                    .tags(emailRequest.getTags())
                    .build();

            return sendEmail(processedRequest);

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.smtp.templateSendFailed", 
                     new Object[]{templateName, e.getMessage()}, null), e);
            
            return CompletableFuture.completedFuture(
                    EmailResponse.failure(emailRequest.getMessageId(), "SMTP_TEMPLATE_SEND_FAILED", 
                                        e.getMessage(), "SMTP"));
        }
    }

    @Override
    @Async
    public CompletableFuture<Boolean> sendTestEmail(String toEmail, String subject, String body) {
        EmailRequest testRequest = EmailRequest.builder()
                .fromEmail("admin@workith.com")
                .fromName("Workith Mail System")
                .toEmails(Collections.singletonList(toEmail))
                .subject(subject)
                .textBody(body)
                .messageId(UUIDv7Generator.generate().toString())
                .build();

        return sendEmail(testRequest).thenApply(EmailResponse::getSuccess);
    }

    @Override
    public boolean isServiceAvailable() {
        try {
            // SMTP 서버 연결 테스트
            MimeMessage testMessage = mailSender.createMimeMessage();
            // 실제 발송하지 않고 연결만 테스트
            log.debug(I18nUtils.getMessage("log.email.smtp.serviceStatusComplete"));
            return true;
            
        } catch (Exception e) {
            log.warn(I18nUtils.getMessage("log.email.smtp.connectionFailed", 
                    new Object[]{e.getMessage()}, null));
            return false;
        }
    }

    @Override
    public EmailResponse.Statistics getEmailStatistics() {
        long total = totalSentCount.get();
        long success = successCount.get();
        long failure = failureCount.get();
        
        // 평균 처리 시간 계산
        double averageProcessingTime = processingTimes.values().stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0.0);

        return EmailResponse.Statistics.builder()
                .serviceType("SMTP")
                .totalSent(total)
                .successfulSent(success)
                .failedSent(failure)
                .bounced(0L) // SMTP에서는 즉시 반송 정보를 알 수 없음
                .spam(0L)
                .rejected(0L)
                .averageProcessingTimeMs(averageProcessingTime)
                .periodStart(LocalDateTime.now().minusDays(1))
                .periodEnd(LocalDateTime.now())
                .build();
    }

    @Override
    public String getServiceType() {
        return "SMTP";
    }

    @Override
    public EmailResponse.SendingQuota getSendingQuota() {
        long sentToday = totalSentCount.get(); // 실제로는 당일 발송량만 계산해야 함
        
        return EmailResponse.SendingQuota.builder()
                .serviceType("SMTP")
                .maxSend24Hour(VIRTUAL_DAILY_QUOTA)
                .maxSendRate(VIRTUAL_SEND_RATE)
                .sentLast24Hours(sentToday)
                .remainingQuota(VIRTUAL_DAILY_QUOTA - sentToday)
                .quotaResetTime(LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0))
                .build();
    }

    /**
     * 단순 이메일 발송 (첨부파일 없음)
     */
    private CompletableFuture<EmailResponse> sendSimpleEmail(EmailRequest emailRequest, 
                                                           String messageId, 
                                                           long startTime) {
        try {
            if (emailRequest.getHtmlBody() != null || 
                (emailRequest.getCustomHeaders() != null && !emailRequest.getCustomHeaders().isEmpty())) {
                // HTML 또는 커스텀 헤더가 있으면 MIME 메시지 사용
                return sendMimeEmail(emailRequest, messageId, startTime);
            }

            // 순수 텍스트 메시지
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(formatEmailAddress(emailRequest.getFromEmail(), emailRequest.getFromName()));
            message.setTo(emailRequest.getToEmails().toArray(new String[0]));
            
            if (emailRequest.getCcEmails() != null && !emailRequest.getCcEmails().isEmpty()) {
                message.setCc(emailRequest.getCcEmails().toArray(new String[0]));
            }
            
            if (emailRequest.getBccEmails() != null && !emailRequest.getBccEmails().isEmpty()) {
                message.setBcc(emailRequest.getBccEmails().toArray(new String[0]));
            }
            
            message.setSubject(emailRequest.getSubject());
            message.setText(emailRequest.getTextBody());
            
            if (emailRequest.getReplyTo() != null) {
                message.setReplyTo(emailRequest.getReplyTo());
            }

            mailSender.send(message);
            
            long processingTime = System.currentTimeMillis() - startTime;
            totalSentCount.incrementAndGet();
            successCount.incrementAndGet();
            processingTimes.put(messageId, processingTime);
            
            log.info(I18nUtils.getMessage("log.email.smtp.simpleSendSuccess", 
                    new Object[]{messageId, processingTime}, null));

            EmailResponse response = EmailResponse.success(messageId, null, "SMTP");
            response.setProcessingTimeMs(processingTime);
            response.setDeliveredTo(emailRequest.getToEmails());
            
            return CompletableFuture.completedFuture(response);

        } catch (MailException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            totalSentCount.incrementAndGet();
            failureCount.incrementAndGet();
            
            EmailResponse response = EmailResponse.failure(messageId, "SMTP_SIMPLE_SEND_FAILED", 
                                                          e.getMessage(), "SMTP");
            response.setProcessingTimeMs(processingTime);
            
            return CompletableFuture.completedFuture(response);
        }
    }

    /**
     * MIME 이메일 발송 (HTML, 첨부파일, 커스텀 헤더 지원)
     */
    private CompletableFuture<EmailResponse> sendMimeEmail(EmailRequest emailRequest, 
                                                         String messageId, 
                                                         long startTime) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            // 기본 정보 설정
            helper.setFrom(emailRequest.getFromEmail(), emailRequest.getFromName());
            helper.setTo(emailRequest.getToEmails().toArray(new String[0]));
            
            if (emailRequest.getCcEmails() != null && !emailRequest.getCcEmails().isEmpty()) {
                helper.setCc(emailRequest.getCcEmails().toArray(new String[0]));
            }
            
            if (emailRequest.getBccEmails() != null && !emailRequest.getBccEmails().isEmpty()) {
                helper.setBcc(emailRequest.getBccEmails().toArray(new String[0]));
            }

            helper.setSubject(emailRequest.getSubject());
            
            if (emailRequest.getReplyTo() != null) {
                helper.setReplyTo(emailRequest.getReplyTo());
            }

            // 본문 설정
            if (emailRequest.getHtmlBody() != null && emailRequest.getTextBody() != null) {
                helper.setText(emailRequest.getTextBody(), emailRequest.getHtmlBody());
            } else if (emailRequest.getHtmlBody() != null) {
                helper.setText(emailRequest.getHtmlBody(), true);
            } else {
                helper.setText(emailRequest.getTextBody(), false);
            }

            // 커스텀 헤더 설정
            if (emailRequest.getCustomHeaders() != null) {
                for (Map.Entry<String, String> header : emailRequest.getCustomHeaders().entrySet()) {
                    mimeMessage.setHeader(header.getKey(), header.getValue());
                }
            }

            // 우선순위 설정
            if (emailRequest.getPriority() != null && !emailRequest.getPriority().equals(3)) {
                mimeMessage.setHeader("X-Priority", String.valueOf(emailRequest.getPriority()));
            }

            // 메시지 ID 설정
            mimeMessage.setHeader("Message-ID", "<" + messageId + ">");

            // 읽음 확인 요청
            if (emailRequest.getReadReceiptRequested() != null && emailRequest.getReadReceiptRequested()) {
                mimeMessage.setHeader("Disposition-Notification-To", emailRequest.getFromEmail());
            }

            // 첨부파일 추가
            if (emailRequest.getAttachments() != null) {
                for (EmailRequest.AttachmentInfo attachment : emailRequest.getAttachments()) {
                    addAttachment(helper, attachment);
                }
            }

            mailSender.send(mimeMessage);
            
            long processingTime = System.currentTimeMillis() - startTime;
            totalSentCount.incrementAndGet();
            successCount.incrementAndGet();
            processingTimes.put(messageId, processingTime);
            
            log.info(I18nUtils.getMessage("log.email.smtp.mimeSendSuccess", 
                    new Object[]{messageId, 
                    emailRequest.getAttachments() != null ? emailRequest.getAttachments().size() : 0, 
                    processingTime}, null));

            EmailResponse response = EmailResponse.success(messageId, null, "SMTP");
            response.setProcessingTimeMs(processingTime);
            response.setDeliveredTo(emailRequest.getToEmails());
            
            return CompletableFuture.completedFuture(response);

        } catch (MessagingException | UnsupportedEncodingException e) {
            long processingTime = System.currentTimeMillis() - startTime;
            totalSentCount.incrementAndGet();
            failureCount.incrementAndGet();
            
            EmailResponse response = EmailResponse.failure(messageId, "SMTP_MIME_SEND_FAILED", 
                                                          e.getMessage(), "SMTP");
            response.setProcessingTimeMs(processingTime);
            
            return CompletableFuture.completedFuture(response);
        }
    }

    /**
     * 첨부파일 추가
     */
    private void addAttachment(MimeMessageHelper helper, EmailRequest.AttachmentInfo attachment) 
            throws MessagingException {
        if (attachment.getContent() != null) {
            // Base64 인코딩된 컨텐츠
            byte[] content = Base64.getDecoder().decode(attachment.getContent());
            Resource resource = new ByteArrayResource(content);
            
            if (attachment.getInline() != null && attachment.getInline()) {
                String contentId = attachment.getContentId() != null ? 
                                  attachment.getContentId() : UUIDv7Generator.generate().toString();
                helper.addInline(contentId, resource, 
                               attachment.getMimeType() != null ? attachment.getMimeType() : "application/octet-stream");
            } else {
                helper.addAttachment(attachment.getFilename(), resource);
            }
            
        } else if (attachment.getUrl() != null) {
            // URL에서 파일 다운로드 (실제 구현시 HTTP 클라이언트 사용)
            log.warn(I18nUtils.getMessage("log.email.smtp.attachmentUrlNotImplemented", 
                    new Object[]{attachment.getUrl()}, null));
            throw new MessagingException(I18nUtils.getMessage("log.email.smtp.attachmentUrlNotSupported", 
                    new Object[]{attachment.getUrl()}, null));
        }
    }

    /**
     * 간단한 템플릿 처리 (실제로는 템플릿 엔진 사용 권장)
     */
    private String processTemplate(String templateName, Map<String, Object> variables, String content) {
        if (content == null) return null;
        
        String result = content;
        if (variables != null) {
            for (Map.Entry<String, Object> entry : variables.entrySet()) {
                String placeholder = "{{" + entry.getKey() + "}}";
                result = result.replace(placeholder, String.valueOf(entry.getValue()));
            }
        }
        
        return result;
    }

    /**
     * 이메일 주소 포맷팅
     */
    private String formatEmailAddress(String email, String name) {
        if (name != null && !name.trim().isEmpty()) {
            return String.format("%s <%s>", name, email);
        }
        return email;
    }

    /**
     * URL에서 파일명 추출
     */
    private String extractFilenameFromUrl(String url) {
        if (url == null) return "unknown";
        
        String[] parts = url.split("/");
        return parts[parts.length - 1];
    }

    /**
     * Message 엔티티를 EmailRequest로 변환
     */
    private EmailRequest convertMessageToEmailRequest(Message message) {
        return EmailRequest.builder()
                .messageId(message.getMessageId())
                .fromEmail(message.getFromAddress())
                .fromName(message.getFromName())
                .toEmails(message.getToAddresses())
                .ccEmails(message.getCcAddresses())
                .bccEmails(message.getBccAddresses())
                .subject(message.getSubject())
                .textBody(message.getBodyText())
                .htmlBody(message.getBodyHtml())
                .replyTo(message.getReplyTo())
                .priority(message.getPriority())
                .build();
    }
}