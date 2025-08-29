package com.workith.mail.mail.config;

import com.workith.mail.common.util.I18nUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

/**
 * 이메일 서비스 설정 클래스
 * 
 * 프로파일 설정에 따라 적절한 이메일 서비스 구현체를 활성화합니다.
 * - mail.provider=ses: AWS SES 서비스 사용
 * - mail.provider=smtp: SMTP 서비스 사용 (기본값, 로컬 개발용)
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Configuration
@EnableConfigurationProperties({EmailProperties.class})
public class EmailConfig {

    /**
     * SMTP 기반 JavaMailSender 설정
     * 
     * mail.provider=smtp일 때 활성화됩니다.
     * MailHog 등의 로컬 SMTP 서버와 함께 사용하기 적합합니다.
     * 
     * @param emailProperties 이메일 설정 속성
     * @return JavaMailSender 인스턴스
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp", matchIfMissing = true)
    public JavaMailSender javaMailSender(EmailProperties emailProperties) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        
        EmailProperties.SmtpProperties smtp = emailProperties.getSmtp();
        
        // SMTP 서버 설정
        mailSender.setHost(smtp.getHost());
        mailSender.setPort(smtp.getPort());
        mailSender.setUsername(smtp.getUsername());
        mailSender.setPassword(smtp.getPassword());
        mailSender.setDefaultEncoding("UTF-8");
        
        // JavaMail 속성 설정
        Properties props = mailSender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", smtp.isAuth());
        props.put("mail.smtp.starttls.enable", smtp.isStartTlsEnable());
        props.put("mail.smtp.starttls.required", smtp.isStartTlsRequired());
        props.put("mail.debug", smtp.isDebug());
        
        // SSL/TLS 설정
        if (smtp.isSslEnable()) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.protocols", "TLSv1.2");
        }
        
        // 연결 타임아웃 설정
        props.put("mail.smtp.connectiontimeout", smtp.getConnectionTimeout());
        props.put("mail.smtp.timeout", smtp.getTimeout());
        props.put("mail.smtp.writetimeout", smtp.getWriteTimeout());
        
        // 신뢰할 수 있는 호스트 설정 (개발환경용)
        if (smtp.isTrustAll()) {
            props.put("mail.smtp.ssl.trust", "*");
        }
        
        log.info(I18nUtils.getMessage("log.email.config.smtp.host", 
                new Object[]{smtp.getHost(), smtp.getPort()}, null) + 
                ", " + I18nUtils.getMessage("log.email.config.smtp.auth", 
                new Object[]{smtp.isAuth()}, null) + 
                ", " + I18nUtils.getMessage("log.email.config.smtp.tls", 
                new Object[]{smtp.isStartTlsEnable()}, null));
        
        return mailSender;
    }

    /**
     * 이메일 서비스 상태 확인 빈
     * 
     * 애플리케이션 시작시 이메일 서비스 설정을 확인하고 로깅합니다.
     */
    @Bean
    public EmailServiceHealthChecker emailServiceHealthChecker(EmailProperties emailProperties) {
        return new EmailServiceHealthChecker(emailProperties);
    }

    /**
     * 이메일 서비스 상태 확인 클래스
     */
    public static class EmailServiceHealthChecker {
        private final EmailProperties emailProperties;

        public EmailServiceHealthChecker(EmailProperties emailProperties) {
            this.emailProperties = emailProperties;
            logEmailServiceConfiguration();
        }

        /**
         * 이메일 서비스 설정 정보 로깅
         */
        private void logEmailServiceConfiguration() {
            String provider = emailProperties.getProvider();
            
            log.info(I18nUtils.getMessage("log.email.config.serviceInfo"));
            log.info(I18nUtils.getMessage("log.email.config.provider", 
                    new Object[]{provider}, null));
            
            switch (provider) {
                case "ses":
                    EmailProperties.SesProperties ses = emailProperties.getSes();
                    log.info(I18nUtils.getMessage("log.email.config.ses.region", 
                            new Object[]{ses.getRegion()}, null));
                    log.info(I18nUtils.getMessage("log.email.config.ses.fromEmail", 
                            new Object[]{ses.getFromEmail()}, null));
                    log.info(I18nUtils.getMessage("log.email.config.ses.maxRetries", 
                            new Object[]{ses.getMaxRetries()}, null));
                    break;
                    
                case "smtp":
                default:
                    EmailProperties.SmtpProperties smtp = emailProperties.getSmtp();
                    log.info(I18nUtils.getMessage("log.email.config.smtp.host", 
                            new Object[]{smtp.getHost(), smtp.getPort()}, null));
                    log.info(I18nUtils.getMessage("log.email.config.smtp.auth", 
                            new Object[]{smtp.isAuth()}, null));
                    log.info(I18nUtils.getMessage("log.email.config.smtp.tls", 
                            new Object[]{smtp.isStartTlsEnable()}, null));
                    log.info(I18nUtils.getMessage("log.email.config.smtp.ssl", 
                            new Object[]{smtp.isSslEnable()}, null));
                    break;
            }
            
            log.info(I18nUtils.getMessage("log.email.config.defaultFromEmail", 
                    new Object[]{emailProperties.getDefaultFromEmail()}, null));
            log.info(I18nUtils.getMessage("log.email.config.defaultFromName", 
                    new Object[]{emailProperties.getDefaultFromName()}, null));
            log.info(I18nUtils.getMessage("log.email.config.asyncEnabled", 
                    new Object[]{emailProperties.isAsyncEnabled()}, null));
            log.info(I18nUtils.getMessage("log.email.config.retryEnabled", 
                    new Object[]{emailProperties.getRetry().isEnabled()}, null));
            log.info(I18nUtils.getMessage("log.email.config.maxRetryAttempts", 
                    new Object[]{emailProperties.getRetry().getMaxAttempts()}, null));
        }

        /**
         * 이메일 서비스 준비 상태 확인
         * 
         * @return 서비스 준비 완료 여부
         */
        public boolean isReady() {
            String provider = emailProperties.getProvider();
            
            switch (provider) {
                case "ses":
                    EmailProperties.SesProperties ses = emailProperties.getSes();
                    return ses.getRegion() != null && 
                           ses.getFromEmail() != null && 
                           !ses.getFromEmail().trim().isEmpty();
                           
                case "smtp":
                default:
                    EmailProperties.SmtpProperties smtp = emailProperties.getSmtp();
                    return smtp.getHost() != null && 
                           !smtp.getHost().trim().isEmpty() && 
                           smtp.getPort() > 0;
            }
        }

        /**
         * 설정 검증 메시지 반환
         * 
         * @return 검증 결과 메시지
         */
            public String getValidationMessage() {
        if (isReady()) {
            return I18nUtils.getMessage("email.config.validation.success");
        }

        String provider = emailProperties.getProvider();
        switch (provider) {
            case "ses":
                return I18nUtils.getMessage("email.config.validation.sesIncomplete");
            case "smtp":
            default:
                return I18nUtils.getMessage("email.config.validation.smtpIncomplete");
        }
    }
    }
}