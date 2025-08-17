package com.workith.mail.mail.config;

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
        
        log.info("SMTP JavaMailSender 설정 완료 - 호스트: {}:{}, 인증: {}, TLS: {}", 
                smtp.getHost(), smtp.getPort(), smtp.isAuth(), smtp.isStartTlsEnable());
        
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
            
            log.info("=== 이메일 서비스 설정 정보 ===");
            log.info("프로바이더: {}", provider);
            
            switch (provider) {
                case "ses":
                    EmailProperties.SesProperties ses = emailProperties.getSes();
                    log.info("AWS SES 리전: {}", ses.getRegion());
                    log.info("AWS SES 발신자 이메일: {}", ses.getFromEmail());
                    log.info("AWS SES 재시도 횟수: {}", ses.getMaxRetries());
                    break;
                    
                case "smtp":
                default:
                    EmailProperties.SmtpProperties smtp = emailProperties.getSmtp();
                    log.info("SMTP 호스트: {}:{}", smtp.getHost(), smtp.getPort());
                    log.info("SMTP 인증: {}", smtp.isAuth());
                    log.info("SMTP TLS: {}", smtp.isStartTlsEnable());
                    log.info("SMTP SSL: {}", smtp.isSslEnable());
                    break;
            }
            
            log.info("기본 발신자: {}", emailProperties.getDefaultFromEmail());
            log.info("기본 발신자 이름: {}", emailProperties.getDefaultFromName());
            log.info("비동기 발송: {}", emailProperties.isAsyncEnabled());
            log.info("재시도 활성화: {}", emailProperties.getRetry().isEnabled());
            log.info("최대 재시도: {}", emailProperties.getRetry().getMaxAttempts());
            log.info("===============================");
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
                return "이메일 서비스 설정이 올바르게 구성되었습니다.";
            }
            
            String provider = emailProperties.getProvider();
            switch (provider) {
                case "ses":
                    return "AWS SES 설정이 불완전합니다. region과 fromEmail을 확인하세요.";
                case "smtp":
                default:
                    return "SMTP 설정이 불완전합니다. host와 port를 확인하세요.";
            }
        }
    }
}