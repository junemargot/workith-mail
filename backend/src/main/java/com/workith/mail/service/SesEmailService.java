package com.workith.mail.service;

import com.workith.mail.domain.entity.Message;
import com.workith.mail.mail.config.EmailProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ses.SesClient;
import software.amazon.awssdk.services.ses.model.*;

import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * AWS SES를 사용한 이메일 발송 서비스
 * 
 * mail.provider=ses일 때 활성화됩니다.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "mail.provider", havingValue = "ses")
public class SesEmailService {

    private final SesClient sesClient;
    private final EmailProperties emailProperties;
    private final String fromEmail;
    private final String fromName;

    public SesEmailService(EmailProperties emailProperties) {
        this.emailProperties = emailProperties;
        EmailProperties.SesProperties sesProps = emailProperties.getSes();
        
        // AWS SES 클라이언트 초기화
        this.sesClient = SesClient.builder()
                .region(Region.of(sesProps.getRegion()))
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build();
        
        // 발신자 정보 설정
        this.fromEmail = sesProps.getFromEmail() != null ? 
                sesProps.getFromEmail() : emailProperties.getDefaultFromEmail();
        this.fromName = sesProps.getFromName() != null ? 
                sesProps.getFromName() : emailProperties.getDefaultFromName();
        
        log.info("AWS SES EmailService 초기화 완료 - Region: {}, From: {} <{}>", 
                sesProps.getRegion(), fromName, fromEmail);
    }

    /**
     * AWS SES를 통한 메일 발송 (비동기)
     */
    @Async
    public CompletableFuture<Boolean> sendMail(Message message) {
        try {
            // 발신자 설정
            String senderEmail = message.getFromAddress() != null ? 
                    message.getFromAddress() : fromEmail;
            String senderName = message.getFromName() != null ? 
                    message.getFromName() : fromName;
            String sender = String.format("%s <%s>", senderName, senderEmail);

            // Destination 설정 (수신자, CC, BCC)
            Destination.Builder destinationBuilder = Destination.builder()
                    .toAddresses(message.getToAddresses());
            
            if (message.getCcAddresses() != null && !message.getCcAddresses().isEmpty()) {
                destinationBuilder.ccAddresses(message.getCcAddresses());
            }
            
            if (message.getBccAddresses() != null && !message.getBccAddresses().isEmpty()) {
                destinationBuilder.bccAddresses(message.getBccAddresses());
            }

            // 메시지 본문 설정
            Body.Builder bodyBuilder = Body.builder();
            
            // HTML 본문이 있으면 HTML로, 없으면 텍스트로
            if (message.getBodyHtml() != null && !message.getBodyHtml().trim().isEmpty()) {
                bodyBuilder.html(Content.builder()
                        .charset("UTF-8")
                        .data(message.getBodyHtml())
                        .build());
                
                // 텍스트 본문도 함께 설정 (멀티파트)
                if (message.getBodyText() != null) {
                    bodyBuilder.text(Content.builder()
                            .charset("UTF-8")
                            .data(message.getBodyText())
                            .build());
                }
            } else if (message.getBodyText() != null) {
                bodyBuilder.text(Content.builder()
                        .charset("UTF-8")
                        .data(message.getBodyText())
                        .build());
            } else {
                // 본문이 없는 경우 빈 텍스트 설정
                bodyBuilder.text(Content.builder()
                        .charset("UTF-8")
                        .data("")
                        .build());
            }

            // 이메일 메시지 구성
            software.amazon.awssdk.services.ses.model.Message sesMessage = 
                    software.amazon.awssdk.services.ses.model.Message.builder()
                    .subject(Content.builder()
                            .charset("UTF-8")
                            .data(message.getSubject())
                            .build())
                    .body(bodyBuilder.build())
                    .build();

            // SendEmailRequest 생성
            SendEmailRequest.Builder requestBuilder = SendEmailRequest.builder()
                    .source(sender)
                    .destination(destinationBuilder.build())
                    .message(sesMessage);

            // Configuration Set 설정 (옵션)
            EmailProperties.SesProperties sesProps = emailProperties.getSes();
            if (sesProps.getConfigurationSet() != null && 
                !sesProps.getConfigurationSet().trim().isEmpty()) {
                requestBuilder.configurationSetName(sesProps.getConfigurationSet());
            }

            // Reply-To 설정
            if (message.getReplyTo() != null && !message.getReplyTo().trim().isEmpty()) {
                requestBuilder.replyToAddresses(message.getReplyTo());
            }

            // 메일 발송
            SendEmailRequest request = requestBuilder.build();
            SendEmailResponse response = sesClient.sendEmail(request);
            
            log.info("AWS SES 메일 발송 성공 - MessageId: {}, SES MessageId: {}, 수신자: {}, 제목: {}", 
                    message.getMessageId(), response.messageId(), 
                    message.getToAddresses(), message.getSubject());
            
            return CompletableFuture.completedFuture(true);
            
        } catch (MessageRejectedException e) {
            log.error("AWS SES 메일 거부됨 - ID: {}, 이유: {}", 
                    message.getMessageId(), e.getMessage());
            return CompletableFuture.completedFuture(false);
            
        } catch (MailFromDomainNotVerifiedException e) {
            log.error("AWS SES 발신 도메인 미검증 - ID: {}, 도메인: {}", 
                    message.getMessageId(), e.getMessage());
            return CompletableFuture.completedFuture(false);
            
        } catch (ConfigurationSetDoesNotExistException e) {
            log.error("AWS SES Configuration Set 없음 - ID: {}, Set: {}", 
                    message.getMessageId(), e.getMessage());
            return CompletableFuture.completedFuture(false);
            
        } catch (SesException e) {
            log.error("AWS SES 오류 - ID: {}, 오류: {}", 
                    message.getMessageId(), e.getMessage(), e);
            return CompletableFuture.completedFuture(false);
            
        } catch (Exception e) {
            log.error("메일 발송 실패 - ID: {}, 오류: {}", 
                    message.getMessageId(), e.getMessage(), e);
            return CompletableFuture.completedFuture(false);
        }
    }

    /**
     * AWS SES 서비스 가용성 확인
     */
    public boolean isMailServerAvailable() {
        try {
            // 발송 할당량 조회로 연결 테스트
            GetSendQuotaResponse response = sesClient.getSendQuota();
            log.debug("AWS SES 연결 확인 - 일일 한도: {}, 초당 한도: {}, 24시간 발송: {}", 
                    response.max24HourSend(), response.maxSendRate(), response.sentLast24Hours());
            return true;
        } catch (Exception e) {
            log.warn("AWS SES 연결 확인 실패: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 테스트 메일 발송
     */
    public CompletableFuture<Boolean> sendTestMail(String toEmail, String subject, String body) {
        try {
            SendEmailRequest request = SendEmailRequest.builder()
                    .source(String.format("%s <%s>", fromName, fromEmail))
                    .destination(Destination.builder()
                            .toAddresses(toEmail)
                            .build())
                    .message(software.amazon.awssdk.services.ses.model.Message.builder()
                            .subject(Content.builder()
                                    .charset("UTF-8")
                                    .data(subject)
                                    .build())
                            .body(Body.builder()
                                    .text(Content.builder()
                                            .charset("UTF-8")
                                            .data(body)
                                            .build())
                                    .build())
                            .build())
                    .build();

            SendEmailResponse response = sesClient.sendEmail(request);
            log.info("AWS SES 테스트 메일 발송 성공 - SES MessageId: {}, 수신자: {}", 
                    response.messageId(), toEmail);
            
            return CompletableFuture.completedFuture(true);
            
        } catch (Exception e) {
            log.error("AWS SES 테스트 메일 발송 실패 - 수신자: {}, 오류: {}", 
                    toEmail, e.getMessage(), e);
            return CompletableFuture.completedFuture(false);
        }
    }
}