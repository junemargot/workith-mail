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
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.*;

import jakarta.activation.DataHandler;
import jakarta.activation.DataSource;
import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.util.ByteArrayDataSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * AWS SES를 사용한 이메일 서비스 구현체
 * 
 * Amazon Simple Email Service(SES)를 통해 이메일을 발송하는 서비스입니다.
 * 대용량 이메일 발송과 상세한 전송 통계를 지원합니다.
 * 
 * 활성화 조건: mail.provider=ses
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "ses")
public class AwsSesEmailService implements EmailService {

    private final SesClient sesClient;
    
    // SES 발송 통계 캐시 (실제 구현시 Redis 사용 권장)
    private final Map<String, EmailResponse.Statistics> statisticsCache = new HashMap<>();
    
    // 최대 파일 크기 (10MB)
    private static final long MAX_ATTACHMENT_SIZE = 10 * 1024 * 1024;
    
    // 최대 전체 메시지 크기 (10MB)
    private static final long MAX_MESSAGE_SIZE = 10 * 1024 * 1024;

    @Override
    @Async
    public CompletableFuture<EmailResponse> sendEmail(EmailRequest emailRequest) {
        long startTime = System.currentTimeMillis();
        String messageId = emailRequest.getMessageId() != null ? 
                          emailRequest.getMessageId() : UUIDv7Generator.generate().toString();

        try {
            log.info(I18nUtils.getMessage("log.email.ses.sendStart", 
                    new Object[]{messageId, emailRequest.getToEmails(), emailRequest.getSubject()}, null));

            // 첨부파일이 있는 경우 Raw 메시지로 발송
            if (emailRequest.getAttachments() != null && !emailRequest.getAttachments().isEmpty()) {
                return sendRawEmail(emailRequest, messageId, startTime);
            } else {
                return sendSimpleEmail(emailRequest, messageId, startTime);
            }

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.ses.sendFailed", 
                    new Object[]{messageId, e.getMessage()}, null), e);
            
            long processingTime = System.currentTimeMillis() - startTime;
            EmailResponse response = EmailResponse.failure(messageId, "SES_SEND_FAILED", 
                                                          e.getMessage(), "AWS_SES");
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
            log.error(I18nUtils.getMessage("log.email.ses.messageEntitySendFailed", 
                     new Object[]{message.getMessageId(), e.getMessage()}, null), e);
            return CompletableFuture.completedFuture(false);
        }
    }

    @Override
    @Async
    public CompletableFuture<List<EmailResponse>> sendBulkEmails(List<EmailRequest> emailRequests) {
        log.info(I18nUtils.getMessage("log.email.ses.bulkSendStart", 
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
            // SES 템플릿 발송
            SendTemplatedEmailRequest request = SendTemplatedEmailRequest.builder()
                    .source(formatEmailAddress(emailRequest.getFromEmail(), emailRequest.getFromName()))
                    .destination(Destination.builder()
                            .toAddresses(emailRequest.getToEmails())
                            .ccAddresses(emailRequest.getCcEmails())
                            .bccAddresses(emailRequest.getBccEmails())
                            .build())
                    .template(templateName)
                    .templateData(convertTemplateVariablesToJson(templateVariables))
                    .build();

            SendTemplatedEmailResponse response = sesClient.sendTemplatedEmail(request);
            
            log.info(I18nUtils.getMessage("log.email.ses.templateSendSuccess", 
                    new Object[]{response.messageId(), templateName}, null));

            return CompletableFuture.completedFuture(
                    EmailResponse.success(emailRequest.getMessageId(), response.messageId(), "AWS_SES"));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.ses.templateSendFailed", 
                    new Object[]{templateName, e.getMessage()}, null), e);
            
            return CompletableFuture.completedFuture(
                    EmailResponse.failure(emailRequest.getMessageId(), "SES_TEMPLATE_SEND_FAILED", 
                                        e.getMessage(), "AWS_SES"));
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
            // SES 서비스 상태 확인 (발송 할당량 조회)
            GetSendQuotaRequest request = GetSendQuotaRequest.builder().build();
            GetSendQuotaResponse response = sesClient.getSendQuota(request);
            
            log.debug(I18nUtils.getMessage("log.email.ses.serviceStatusComplete", 
                    new Object[]{response.max24HourSend()}, null));
            return true;
            
        } catch (Exception e) {
            log.warn(I18nUtils.getMessage("log.email.ses.connectionFailed", 
                    new Object[]{e.getMessage()}, null));
            return false;
        }
    }

    @Override
    public EmailResponse.Statistics getEmailStatistics() {
        try {
            // SES 발송 통계 조회
            GetSendStatisticsRequest request = GetSendStatisticsRequest.builder().build();
            GetSendStatisticsResponse response = sesClient.getSendStatistics(request);

            List<SendDataPoint> dataPoints = response.sendDataPoints();
            
            if (dataPoints.isEmpty()) {
                return EmailResponse.Statistics.builder()
                        .serviceType("AWS_SES")
                        .totalSent(0L)
                        .successfulSent(0L)
                        .failedSent(0L)
                        .bounced(0L)
                        .spam(0L)
                        .rejected(0L)
                        .periodStart(LocalDateTime.now().minusDays(1))
                        .periodEnd(LocalDateTime.now())
                        .build();
            }

            // 최근 24시간 통계 집계
            SendDataPoint latestStats = dataPoints.get(dataPoints.size() - 1);
            
            return EmailResponse.Statistics.builder()
                    .serviceType("AWS_SES")
                    .totalSent(latestStats.deliveryAttempts())
                    .successfulSent(latestStats.deliveryAttempts() - latestStats.bounces() - latestStats.complaints() - latestStats.rejects())
                    .failedSent(latestStats.bounces() + latestStats.complaints() + latestStats.rejects())
                    .bounced(latestStats.bounces())
                    .spam(latestStats.complaints())
                    .rejected(latestStats.rejects())
                    .periodStart(LocalDateTime.now().minusHours(1)) // SES는 1시간 단위 통계
                    .periodEnd(LocalDateTime.now())
                    .build();

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.ses.statisticsFailed", 
                    new Object[]{e.getMessage()}, null), e);
            return EmailResponse.Statistics.builder()
                    .serviceType("AWS_SES")
                    .totalSent(0L)
                    .build();
        }
    }

    @Override
    public String getServiceType() {
        return "AWS_SES";
    }

    @Override
    public EmailResponse.SendingQuota getSendingQuota() {
        try {
            GetSendQuotaRequest request = GetSendQuotaRequest.builder().build();
            GetSendQuotaResponse response = sesClient.getSendQuota(request);

            return EmailResponse.SendingQuota.builder()
                    .serviceType("AWS_SES")
                    .maxSend24Hour(Math.round(response.max24HourSend()))
                    .maxSendRate(response.maxSendRate())
                    .sentLast24Hours(Math.round(response.sentLast24Hours()))
                    .remainingQuota((long) (response.max24HourSend() - response.sentLast24Hours()))
                    .quotaResetTime(LocalDateTime.now().plusDays(1).withHour(0).withMinute(0).withSecond(0))
                    .build();

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.email.ses.quotaFailed", 
                    new Object[]{e.getMessage()}, null), e);
            return EmailResponse.SendingQuota.builder()
                    .serviceType("AWS_SES")
                    .maxSend24Hour(0L)
                    .maxSendRate(0.0)
                    .sentLast24Hours(0L)
                    .remainingQuota(0L)
                    .build();
        }
    }

    /**
     * 단순 이메일 발송 (첨부파일 없음)
     */
    private CompletableFuture<EmailResponse> sendSimpleEmail(EmailRequest emailRequest, 
                                                           String messageId, 
                                                           long startTime) {
        try {
            SendEmailRequest.Builder requestBuilder = SendEmailRequest.builder()
                    .source(formatEmailAddress(emailRequest.getFromEmail(), emailRequest.getFromName()))
                    .destination(Destination.builder()
                            .toAddresses(emailRequest.getToEmails())
                            .ccAddresses(emailRequest.getCcEmails())
                            .bccAddresses(emailRequest.getBccEmails())
                            .build())
                    .message(software.amazon.awssdk.services.ses.model.Message.builder()
                            .subject(Content.builder()
                                    .data(emailRequest.getSubject())
                                    .charset("UTF-8")
                                    .build())
                            .body(Body.builder()
                                    .text(emailRequest.getTextBody() != null ? 
                                          Content.builder()
                                                  .data(emailRequest.getTextBody())
                                                  .charset("UTF-8")
                                                  .build() : null)
                                    .html(emailRequest.getHtmlBody() != null ? 
                                          Content.builder()
                                                  .data(emailRequest.getHtmlBody())
                                                  .charset("UTF-8")
                                                  .build() : null)
                                    .build())
                            .build());

            // 회신 주소 설정
            if (emailRequest.getReplyTo() != null) {
                requestBuilder.replyToAddresses(emailRequest.getReplyTo());
            }

            SendEmailResponse response = sesClient.sendEmail(requestBuilder.build());
            
            long processingTime = System.currentTimeMillis() - startTime;
            
            log.info(I18nUtils.getMessage("log.email.ses.simpleSendSuccess", 
                    new Object[]{messageId, response.messageId(), processingTime}, null));

            EmailResponse emailResponse = EmailResponse.success(messageId, response.messageId(), "AWS_SES");
            emailResponse.setProcessingTimeMs(processingTime);
            emailResponse.setDeliveredTo(emailRequest.getToEmails());
            
            return CompletableFuture.completedFuture(emailResponse);

        } catch (Exception e) {
            long processingTime = System.currentTimeMillis() - startTime;
            EmailResponse response = EmailResponse.failure(messageId, "SES_SIMPLE_SEND_FAILED", 
                                                          e.getMessage(), "AWS_SES");
            response.setProcessingTimeMs(processingTime);
            
            return CompletableFuture.completedFuture(response);
        }
    }

    /**
     * Raw 이메일 발송 (첨부파일 포함)
     */
    private CompletableFuture<EmailResponse> sendRawEmail(EmailRequest emailRequest, 
                                                        String messageId, 
                                                        long startTime) {
        try {
            // MIME 메시지 생성
            MimeMessage mimeMessage = createMimeMessage(emailRequest);
            
            // 메시지를 바이트 배열로 변환
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            mimeMessage.writeTo(outputStream);
            
            byte[] rawMessageData = outputStream.toByteArray();
            
            // 메시지 크기 검증
            if (rawMessageData.length > MAX_MESSAGE_SIZE) {
                throw new MessagingException(I18nUtils.getMessage("log.email.ses.messageSizeExceeded", 
                        new Object[]{rawMessageData.length}, null));
            }

            SendRawEmailRequest rawEmailRequest = SendRawEmailRequest.builder()
                    .source(emailRequest.getFromEmail())
                    .destinations(getAllRecipients(emailRequest))
                    .rawMessage(RawMessage.builder()
                            .data(SdkBytes.fromByteArray(rawMessageData))
                            .build())
                    .build();

            SendRawEmailResponse response = sesClient.sendRawEmail(rawEmailRequest);
            
            long processingTime = System.currentTimeMillis() - startTime;
            
            log.info(I18nUtils.getMessage("log.email.ses.rawSendSuccess", 
                    new Object[]{messageId, response.messageId(), 
                    emailRequest.getAttachments().size(), processingTime}, null));

            EmailResponse emailResponse = EmailResponse.success(messageId, response.messageId(), "AWS_SES");
            emailResponse.setProcessingTimeMs(processingTime);
            emailResponse.setDeliveredTo(emailRequest.getToEmails());
            
            return CompletableFuture.completedFuture(emailResponse);

        } catch (Exception e) {
            long processingTime = System.currentTimeMillis() - startTime;
            EmailResponse response = EmailResponse.failure(messageId, "SES_RAW_SEND_FAILED", 
                                                          e.getMessage(), "AWS_SES");
            response.setProcessingTimeMs(processingTime);
            
            return CompletableFuture.completedFuture(response);
        }
    }

    /**
     * MIME 메시지 생성 (첨부파일 포함)
     */
    private MimeMessage createMimeMessage(EmailRequest emailRequest) throws MessagingException, IOException {
        Session session = Session.getDefaultInstance(new Properties());
        MimeMessage mimeMessage = new MimeMessage(session);

        // 기본 헤더 설정
        mimeMessage.setFrom(new InternetAddress(emailRequest.getFromEmail(), emailRequest.getFromName()));
        
        // 수신자 설정
        for (String to : emailRequest.getToEmails()) {
            mimeMessage.addRecipient(jakarta.mail.Message.RecipientType.TO, new InternetAddress(to));
        }
        
        if (emailRequest.getCcEmails() != null) {
            for (String cc : emailRequest.getCcEmails()) {
                mimeMessage.addRecipient(jakarta.mail.Message.RecipientType.CC, new InternetAddress(cc));
            }
        }
        
        if (emailRequest.getBccEmails() != null) {
            for (String bcc : emailRequest.getBccEmails()) {
                mimeMessage.addRecipient(jakarta.mail.Message.RecipientType.BCC, new InternetAddress(bcc));
            }
        }

        mimeMessage.setSubject(emailRequest.getSubject(), "UTF-8");
        
        if (emailRequest.getReplyTo() != null) {
            mimeMessage.setReplyTo(new InternetAddress[]{new InternetAddress(emailRequest.getReplyTo())});
        }

        // 멀티파트 컨테이너 생성
        MimeMultipart multipart = new MimeMultipart("mixed");

        // 본문 파트 추가
        MimeBodyPart bodyPart = new MimeBodyPart();
        if (emailRequest.getHtmlBody() != null) {
            bodyPart.setContent(emailRequest.getHtmlBody(), "text/html; charset=UTF-8");
        } else {
            bodyPart.setText(emailRequest.getTextBody(), "UTF-8");
        }
        multipart.addBodyPart(bodyPart);

        // 첨부파일 파트 추가
        if (emailRequest.getAttachments() != null) {
            for (EmailRequest.AttachmentInfo attachment : emailRequest.getAttachments()) {
                MimeBodyPart attachmentPart = createAttachmentPart(attachment);
                multipart.addBodyPart(attachmentPart);
            }
        }

        mimeMessage.setContent(multipart);
        mimeMessage.saveChanges();

        return mimeMessage;
    }

    /**
     * 첨부파일 파트 생성
     */
    private MimeBodyPart createAttachmentPart(EmailRequest.AttachmentInfo attachment) 
            throws MessagingException, IOException {
        MimeBodyPart attachmentPart = new MimeBodyPart();

        if (attachment.getContent() != null) {
            // Base64 인코딩된 컨텐츠
            byte[] content = Base64.getDecoder().decode(attachment.getContent());
            
                        if (content.length > MAX_ATTACHMENT_SIZE) {
                throw new MessagingException(I18nUtils.getMessage("email.attachment.sizeExceeded",
                                           new Object[]{attachment.getFilename(), content.length},
                                           "첨부파일 크기가 제한을 초과했습니다: " + attachment.getFilename() + " (" + content.length + " bytes)"));
            }
            
            DataSource dataSource = new ByteArrayDataSource(content, 
                    attachment.getMimeType() != null ? attachment.getMimeType() : "application/octet-stream");
            attachmentPart.setDataHandler(new DataHandler(dataSource));
            
        } else if (attachment.getUrl() != null) {
            // URL에서 파일 다운로드 (실제 구현시 HTTP 클라이언트 사용)
            // 여기서는 URL 정보만 로깅
            log.warn(I18nUtils.getMessage("log.email.ses.attachmentUrlNotImplemented", 
                    new Object[]{attachment.getUrl()}, null));
            throw new MessagingException(I18nUtils.getMessage("log.email.ses.attachmentUrlNotSupported", 
                    new Object[]{attachment.getUrl()}, null));
        }

        attachmentPart.setFileName(attachment.getFilename());
        
        if (attachment.getInline() != null && attachment.getInline()) {
            attachmentPart.setDisposition(BodyPart.INLINE);
            if (attachment.getContentId() != null) {
                attachmentPart.setContentID("<" + attachment.getContentId() + ">");
            }
        } else {
            attachmentPart.setDisposition(BodyPart.ATTACHMENT);
        }

        return attachmentPart;
    }

    /**
     * 모든 수신자 목록 반환
     */
    private List<String> getAllRecipients(EmailRequest emailRequest) {
        List<String> recipients = new ArrayList<>(emailRequest.getToEmails());
        
        if (emailRequest.getCcEmails() != null) {
            recipients.addAll(emailRequest.getCcEmails());
        }
        
        if (emailRequest.getBccEmails() != null) {
            recipients.addAll(emailRequest.getBccEmails());
        }
        
        return recipients;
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
     * 템플릿 변수를 JSON 문자열로 변환
     */
    private String convertTemplateVariablesToJson(Map<String, Object> variables) {
        if (variables == null || variables.isEmpty()) {
            return "{}";
        }
        
        // 실제 구현시 Jackson ObjectMapper 사용 권장
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            if (!first) json.append(",");
            json.append("\"").append(entry.getKey()).append("\":\"").append(entry.getValue()).append("\"");
            first = false;
        }
        json.append("}");
        
        return json.toString();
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