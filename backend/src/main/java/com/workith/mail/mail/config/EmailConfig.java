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
        // 시스템 프로퍼티로 SIZE 확장을 완전히 비활성화
        System.setProperty("mail.smtp.ehlo", "false");
        System.setProperty("mail.smtp.mailextension", "false");
        System.setProperty("mail.smtp.allow8bitmime", "false");
        System.setProperty("mail.smtp.userset", "false");
        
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
        
        // SMTP 디버그 로깅 강화 - JavaMail과 Postfix 간 SIZE 오류 분석용
        props.put("mail.debug", "true");  // 기본 JavaMail 디버그
        props.put("mail.debug.auth", "true");  // 인증 과정 디버그
        props.put("mail.session.debug", "true");  // 세션 디버그
        props.put("mail.smtp.debug", "true");  // SMTP 프로토콜 디버그
        
        // SSL/TLS 설정
        if (smtp.isSslEnable()) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.protocols", "TLSv1.2");
        }
        
        // 연결 타임아웃 설정
        props.put("mail.smtp.connectiontimeout", smtp.getConnectionTimeout());
        props.put("mail.smtp.timeout", smtp.getTimeout());
        props.put("mail.smtp.writetimeout", smtp.getWriteTimeout());
        
        // Postfix 로컬 환경 호환성 설정
        props.put("mail.smtp.localhost", "localhost");
        props.put("mail.smtp.sendpartial", "true");
        props.put("mail.smtp.dsn.notify", "NEVER");
        
        // SIZE 확장 완전 비활성화 - Postfix SIZE 오류 해결
        // 여러 접근법을 동시에 적용하여 SIZE 확장을 완전히 차단
        props.put("mail.smtp.ehlo", "false");            // EHLO 명령 비활성화 - HELO만 사용
        props.put("mail.smtp.mailextension", "false");   // 모든 메일 확장 기능 비활성화 (SIZE 포함)
        
        // SIZE 확장을 명시적으로 비활성화하는 추가 설정
        props.put("mail.smtp.allow8bitmime", "false");   // 8BITMIME 확장 비활성화
        props.put("mail.smtp.userset", "false");         // USET 명령 비활성화
        
        // 메시지 크기 관련 설정을 무효화
        props.put("mail.mime.allowutf8", "false");       // UTF-8 지원 비활성화
        props.put("mail.smtp.reportsuccess", "false");   // 성공 보고 비활성화
        
        // Postfix를 통한 MailHog 릴레이 설정
        // Postfix에서 SIZE 옵션을 필터링하므로 JavaMail은 기본 설정 유지
        // smtp_discard_ehlo_keyword_address_maps가 SIZE 옵션을 처리
        props.put("mail.smtp.quitwait", "false");                    // QUIT 명령 대기 안함
        
        // 신뢰할 수 있는 호스트 설정 (개발환경용)
        if (smtp.isTrustAll()) {
            props.put("mail.smtp.ssl.trust", "*");
        }
        
        log.info("SMTP JavaMailSender 설정 완료 - 호스트: {}:{}, 인증: {}, TLS: {}", 
                smtp.getHost(), smtp.getPort(), smtp.isAuth(), smtp.isStartTlsEnable());
        
        // SIZE 확장 비활성화 로깅
        log.info("SMTP SIZE 확장 완전 비활성화 설정 완료:");
        log.info("  - 시스템 프로퍼티로 SIZE 확장 강제 비활성화 적용");
        log.info("  - mail.debug: true (JavaMail 프로토콜 로깅)");
        log.info("  - mail.smtp.ehlo: false (EHLO 명령 비활성화 - HELO만 사용)");
        log.info("  - mail.smtp.mailextension: false (모든 메일 확장 기능 비활성화)");
        log.info("  - mail.smtp.allow8bitmime: false (8BITMIME 확장 비활성화)");
        log.info("  - mail.smtp.userset: false (USET 명령 비활성화)");
        log.info("JavaMail이 HELO 명령만 사용하여 SIZE 옵션을 완전히 방지합니다");
        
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