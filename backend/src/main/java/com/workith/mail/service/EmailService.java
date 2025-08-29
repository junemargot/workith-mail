package com.workith.mail.service;

import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.mail.config.EmailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final SesEmailService sesEmailService;
    private final EmailProperties emailProperties;

    @Autowired
    public EmailService(@Autowired(required = false) JavaMailSender mailSender,
                       @Autowired(required = false) SesEmailService sesEmailService,
                       EmailProperties emailProperties) {
        this.mailSender = mailSender;
        this.sesEmailService = sesEmailService;
        this.emailProperties = emailProperties;
        
        // 초기화 로그
        if ("ses".equals(emailProperties.getProvider())) {
            log.info(I18nUtils.getMessage("email.initializationSes", new Object[]{I18nUtils.getMessage("email.sesMode")}, null));
        } else {
            log.info(I18nUtils.getMessage("email.initializationSmtp", new Object[]{I18nUtils.getMessage("email.smtpMode")}, null));
        }
    }

    /**
     * 메일 발송 (비동기)
     */
    @Async("mailTaskExecutor")
    public CompletableFuture<Boolean> sendMail(Message message) {
        log.info("====== 메일 발송 시작 ======");
        log.info("Provider: {}", emailProperties.getProvider());
        log.info("Message ID: {}, To: {}, Subject: {}", 
            message.getMessageId(), message.getToAddresses(), message.getSubject());
        
        // Provider에 따라 적절한 서비스로 라우팅
        if ("ses".equals(emailProperties.getProvider())) {
            if (sesEmailService != null) {
                log.debug(I18nUtils.getMessage("email.sesSendStart", 
                    new Object[]{message.getMessageId(), message.getToAddresses()}, null));
                return sesEmailService.sendMail(message);
            } else {
                log.error(I18nUtils.getMessage("email.sesNotInitialized"));
                return CompletableFuture.completedFuture(false);
            }
        } else {
            // SMTP 모드
            if (mailSender == null) {
                log.error(I18nUtils.getMessage("email.smtpNotInitialized"));
                return CompletableFuture.completedFuture(false);
            }
            
            try {
                MimeMessage mimeMessage = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

                // 발신자 설정
                helper.setFrom(message.getFromAddress(), message.getFromName());
                
                // 수신자 설정
                String[] toArray = message.getToAddresses().toArray(new String[0]);
                helper.setTo(toArray);
                
                // 참조 설정 (CC)
                if (message.getCcAddresses() != null && !message.getCcAddresses().isEmpty()) {
                    String[] ccArray = message.getCcAddresses().toArray(new String[0]);
                    helper.setCc(ccArray);
                }
                
                // 숨은 참조 설정 (BCC)
                if (message.getBccAddresses() != null && !message.getBccAddresses().isEmpty()) {
                    String[] bccArray = message.getBccAddresses().toArray(new String[0]);
                    helper.setBcc(bccArray);
                }

                // 제목 설정
                helper.setSubject(message.getSubject());

                // 본문 설정 (HTML 우선)
                if (message.getBodyHtml() != null && !message.getBodyHtml().trim().isEmpty()) {
                    helper.setText(message.getBodyText(), message.getBodyHtml());
                } else {
                    helper.setText(message.getBodyText(), false);
                }

                // 회신 주소 설정
                if (message.getReplyTo() != null && !message.getReplyTo().trim().isEmpty()) {
                    helper.setReplyTo(message.getReplyTo());
                }

                // 우선순위 설정 (X-Priority 헤더)
                if (message.getPriority() != null && message.getPriority() != 3) {
                    mimeMessage.setHeader("X-Priority", String.valueOf(message.getPriority()));
                }

                // 메시지 ID 설정
                mimeMessage.setHeader("Message-ID", "<" + message.getMessageId() + ">");

                // 메일 발송
                mailSender.send(mimeMessage);
                
                log.info(I18nUtils.getMessage("email.smtpSendSuccess", 
                    new Object[]{message.getMessageId(), message.getToAddresses().toString(), message.getSubject()}, null));
                
                return CompletableFuture.completedFuture(true);
                
            } catch (MessagingException | UnsupportedEncodingException e) {
                log.error(I18nUtils.getMessage("email.smtpSendFailed", 
                    new Object[]{message.getMessageId(), e.getMessage()}, null), e);
                return CompletableFuture.completedFuture(false);
            }
        }
    }

    /**
     * 메일 발송 가능 여부 확인
     */
    public boolean isMailServerAvailable() {
        try {
            // JavaMailSender 연결 테스트
            MimeMessage testMessage = mailSender.createMimeMessage();
            // 실제 발송하지 않고 연결만 테스트
            return true;
        } catch (Exception e) {
            log.warn(I18nUtils.getMessage("email.serverConnectionFailed", new Object[]{e.getMessage()}, null));
            return false;
        }
    }

    /**
     * 테스트 메일 발송
     */
    public CompletableFuture<Boolean> sendTestMail(String toEmail, String subject, String body) {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");

            helper.setFrom("admin@wrkth.in", "Workith Mail System");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(body, false);

            mailSender.send(mimeMessage);
            log.info(I18nUtils.getMessage("email.testSendSuccess", new Object[]{toEmail}, null));
            
            return CompletableFuture.completedFuture(true);
            
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.error(I18nUtils.getMessage("email.testSendFailed", new Object[]{toEmail, e.getMessage()}, null), e);
            return CompletableFuture.completedFuture(false);
        }
    }
}