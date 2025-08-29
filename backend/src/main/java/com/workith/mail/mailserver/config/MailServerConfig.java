package com.workith.mail.mailserver.config;

import com.workith.mail.mailserver.service.ImapService;
import com.workith.mail.mailserver.service.MailServerIntegrationService;
import com.workith.mail.mailserver.service.SmtpMailServerService;
import com.workith.mail.mailserver.service.VirtualUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.task.TaskExecutor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import java.util.Properties;
import java.util.concurrent.Executor;

/**
 * 메일 서버 통합 설정
 * SMTP provider가 활성화된 경우에만 메일 서버 관련 빈들을 생성
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Configuration
@EnableAsync
@EnableScheduling
@RequiredArgsConstructor
@EnableConfigurationProperties({ImapProperties.class, SmtpProperties.class})
@ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
public class MailServerConfig {

    private final ImapProperties imapProperties;
    private final SmtpProperties smtpProperties;

    /**
     * SMTP용 JavaMailSender 설정
     * SMTP provider일 때 사용되는 메일 전송용 설정
     */
    @Bean
    @Primary
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public JavaMailSender smtpJavaMailSender() {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        
        // SMTP 서버 설정
        mailSender.setHost(smtpProperties.getHost());
        mailSender.setPort(smtpProperties.getPort());
        mailSender.setUsername(smtpProperties.getUsername());
        mailSender.setPassword(smtpProperties.getPassword());
        mailSender.setProtocol("smtp");
        mailSender.setDefaultEncoding("UTF-8");
        
        // JavaMail 프로퍼티 설정
        Properties props = smtpProperties.toJavaMailProperties();
        mailSender.setJavaMailProperties(props);
        
        log.info("SMTP JavaMailSender 설정 완료: {}", smtpProperties.getSummary());
        
        return mailSender;
    }

    /**
     * IMAP 연결을 위한 Session 설정
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public Session imapSession() {
        Properties props = imapProperties.toJavaMailProperties();
        
        // 인증 정보가 있는 경우 Authenticator 사용
        if (imapProperties.getUsername() != null && imapProperties.getPassword() != null) {
            return Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(
                        imapProperties.getUsername(), 
                        imapProperties.getPassword()
                    );
                }
            });
        } else {
            return Session.getInstance(props);
        }
    }

    /**
     * 메일 처리용 비동기 작업 실행기
     */
    @Bean("mailServerTaskExecutor")
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public TaskExecutor mailServerTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("MailServer-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        
        log.info("메일 서버용 TaskExecutor 설정 완료: core={}, max={}, queue={}", 
                 5, 20, 100);
        
        return executor;
    }

    /**
     * IMAP IDLE 처리용 별도 실행기
     */
    @Bean("imapIdleExecutor")
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public Executor imapIdleExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setKeepAliveSeconds(120);
        executor.setThreadNamePrefix("IMAP-IDLE-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        executor.initialize();
        
        log.info("IMAP IDLE용 Executor 설정 완료");
        
        return executor;
    }

    /**
     * 메일 동기화 처리용 실행기
     */
    @Bean("mailSyncExecutor")
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public Executor mailSyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(30);
        executor.setKeepAliveSeconds(300);
        executor.setThreadNamePrefix("MailSync-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(15);
        executor.initialize();
        
        log.info("메일 동기화용 Executor 설정 완료");
        
        return executor;
    }

    /**
     * 메일 서버 시스템 관리자 주소 설정
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public InternetAddress systemAdminAddress() {
        try {
            String adminEmail = smtpProperties.getSystemAdminEmail();
            if (adminEmail == null || adminEmail.trim().isEmpty()) {
                adminEmail = "admin@" + smtpProperties.getDefaultDomain();
            }
            
            InternetAddress address = new InternetAddress(adminEmail);
            address.setPersonal("Mail System Administrator", "UTF-8");
            
            log.info("시스템 관리자 이메일 설정: {}", adminEmail);
            
            return address;
        } catch (Exception e) {
            log.error("시스템 관리자 이메일 설정 실패", e);
            throw new RuntimeException("시스템 관리자 이메일 설정 실패", e);
        }
    }

    /**
     * 메일 서버 상태 모니터링 설정
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public MailServerHealthIndicator mailServerHealthIndicator(
            SmtpMailServerService smtpService,
            ImapService imapService,
            VirtualUserService virtualUserService) {
        
        return new MailServerHealthIndicator(smtpService, imapService, virtualUserService);
    }

    /**
     * 메일 서버 메트릭 수집기
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public MailServerMetrics mailServerMetrics() {
        return new MailServerMetrics();
    }

    /**
     * 메일 서버 이벤트 퍼블리셔 설정
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public MailServerEventPublisher mailServerEventPublisher() {
        return new MailServerEventPublisher();
    }

    /**
     * 메일 서버 보안 설정
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public MailServerSecurityConfig mailServerSecurityConfig() {
        MailServerSecurityConfig config = new MailServerSecurityConfig();
        
        // 기본 보안 설정
        config.setMaxConnectionsPerIp(smtpProperties.getMaxConnectionsPerIp());
        config.setConnectionTimeout(smtpProperties.getConnectionTimeout());
        config.setEnableRateLimiting(true);
        config.setMaxEmailsPerHour(smtpProperties.getMaxEmailsPerHour());
        config.setMaxEmailsPerDay(smtpProperties.getMaxEmailsPerDay());
        config.setEnableSpamProtection(true);
        config.setEnableVirusScanning(true);
        config.setEnableDkimValidation(true);
        config.setEnableSpfValidation(true);
        config.setEnableDmarcValidation(true);
        
        // IP 화이트리스트/블랙리스트 설정
        config.setTrustedIpRanges(smtpProperties.getTrustedIpRanges());
        config.setBlockedIpRanges(smtpProperties.getBlockedIpRanges());
        
        log.info("메일 서버 보안 설정 완료");
        
        return config;
    }

    /**
     * 메일 서버 설정 검증
     */
    @Bean
    @ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
    public MailServerConfigValidator configValidator() {
        MailServerConfigValidator validator = new MailServerConfigValidator();
        
        // 설정 검증 실행
        validator.validateSmtpConfig(smtpProperties);
        validator.validateImapConfig(imapProperties);
        
        log.info("메일 서버 설정 검증 완료");
        
        return validator;
    }

    /**
     * 메일 서버 Health Indicator
     */
    public static class MailServerHealthIndicator {
        private final SmtpMailServerService smtpService;
        private final ImapService imapService;
        private final VirtualUserService virtualUserService;

        public MailServerHealthIndicator(SmtpMailServerService smtpService, 
                                       ImapService imapService,
                                       VirtualUserService virtualUserService) {
            this.smtpService = smtpService;
            this.imapService = imapService;
            this.virtualUserService = virtualUserService;
        }

        public boolean isHealthy() {
            try {
                // SMTP 연결 테스트
                boolean smtpHealthy = smtpService.testConnection();
                
                // IMAP 연결 테스트
                boolean imapHealthy = imapService.testConnection();
                
                // 데이터베이스 연결 테스트
                boolean dbHealthy = virtualUserService.isServiceAvailable();
                
                return smtpHealthy && imapHealthy && dbHealthy;
            } catch (Exception e) {
                log.error("메일 서버 상태 확인 실패", e);
                return false;
            }
        }
    }

    /**
     * 메일 서버 메트릭 수집기
     */
    public static class MailServerMetrics {
        private volatile long totalEmailsSent = 0L;
        private volatile long totalEmailsReceived = 0L;
        private volatile long totalEmailsFailed = 0L;
        private volatile long activeConnections = 0L;

        public void incrementEmailsSent() { totalEmailsSent++; }
        public void incrementEmailsReceived() { totalEmailsReceived++; }
        public void incrementEmailsFailed() { totalEmailsFailed++; }
        public void setActiveConnections(long count) { activeConnections = count; }

        public long getTotalEmailsSent() { return totalEmailsSent; }
        public long getTotalEmailsReceived() { return totalEmailsReceived; }
        public long getTotalEmailsFailed() { return totalEmailsFailed; }
        public long getActiveConnections() { return activeConnections; }
    }

    /**
     * 메일 서버 이벤트 퍼블리셔
     */
    public static class MailServerEventPublisher {
        private final java.util.List<MailServerEventListener> listeners = 
            new java.util.concurrent.CopyOnWriteArrayList<>();

        public void addEventListener(MailServerEventListener listener) {
            listeners.add(listener);
        }

        public void removeEventListener(MailServerEventListener listener) {
            listeners.remove(listener);
        }

        public void publishEvent(MailServerEvent event) {
            listeners.parallelStream().forEach(listener -> {
                try {
                    listener.onEvent(event);
                } catch (Exception e) {
                    log.error("이벤트 처리 실패", e);
                }
            });
        }
    }

    /**
     * 메일 서버 이벤트 리스너 인터페이스
     */
    public interface MailServerEventListener {
        void onEvent(MailServerEvent event);
    }

    /**
     * 메일 서버 이벤트
     */
    public static class MailServerEvent {
        private final String type;
        private final String message;
        private final long timestamp;

        public MailServerEvent(String type, String message) {
            this.type = type;
            this.message = message;
            this.timestamp = System.currentTimeMillis();
        }

        public String getType() { return type; }
        public String getMessage() { return message; }
        public long getTimestamp() { return timestamp; }
    }

    /**
     * 메일 서버 보안 설정
     */
    public static class MailServerSecurityConfig {
        private int maxConnectionsPerIp = 10;
        private int connectionTimeout = 30000;
        private boolean enableRateLimiting = true;
        private int maxEmailsPerHour = 100;
        private int maxEmailsPerDay = 1000;
        private boolean enableSpamProtection = true;
        private boolean enableVirusScanning = true;
        private boolean enableDkimValidation = true;
        private boolean enableSpfValidation = true;
        private boolean enableDmarcValidation = true;
        private String[] trustedIpRanges = {};
        private String[] blockedIpRanges = {};

        // Getter/Setter methods
        public int getMaxConnectionsPerIp() { return maxConnectionsPerIp; }
        public void setMaxConnectionsPerIp(int maxConnectionsPerIp) { this.maxConnectionsPerIp = maxConnectionsPerIp; }
        public int getConnectionTimeout() { return connectionTimeout; }
        public void setConnectionTimeout(int connectionTimeout) { this.connectionTimeout = connectionTimeout; }
        public boolean isEnableRateLimiting() { return enableRateLimiting; }
        public void setEnableRateLimiting(boolean enableRateLimiting) { this.enableRateLimiting = enableRateLimiting; }
        public int getMaxEmailsPerHour() { return maxEmailsPerHour; }
        public void setMaxEmailsPerHour(int maxEmailsPerHour) { this.maxEmailsPerHour = maxEmailsPerHour; }
        public int getMaxEmailsPerDay() { return maxEmailsPerDay; }
        public void setMaxEmailsPerDay(int maxEmailsPerDay) { this.maxEmailsPerDay = maxEmailsPerDay; }
        public boolean isEnableSpamProtection() { return enableSpamProtection; }
        public void setEnableSpamProtection(boolean enableSpamProtection) { this.enableSpamProtection = enableSpamProtection; }
        public boolean isEnableVirusScanning() { return enableVirusScanning; }
        public void setEnableVirusScanning(boolean enableVirusScanning) { this.enableVirusScanning = enableVirusScanning; }
        public boolean isEnableDkimValidation() { return enableDkimValidation; }
        public void setEnableDkimValidation(boolean enableDkimValidation) { this.enableDkimValidation = enableDkimValidation; }
        public boolean isEnableSpfValidation() { return enableSpfValidation; }
        public void setEnableSpfValidation(boolean enableSpfValidation) { this.enableSpfValidation = enableSpfValidation; }
        public boolean isEnableDmarcValidation() { return enableDmarcValidation; }
        public void setEnableDmarcValidation(boolean enableDmarcValidation) { this.enableDmarcValidation = enableDmarcValidation; }
        public String[] getTrustedIpRanges() { return trustedIpRanges; }
        public void setTrustedIpRanges(String[] trustedIpRanges) { this.trustedIpRanges = trustedIpRanges; }
        public String[] getBlockedIpRanges() { return blockedIpRanges; }
        public void setBlockedIpRanges(String[] blockedIpRanges) { this.blockedIpRanges = blockedIpRanges; }
    }

    /**
     * 메일 서버 설정 검증기
     */
    public static class MailServerConfigValidator {
        public void validateSmtpConfig(SmtpProperties config) {
            if (!config.isValid()) {
                throw new IllegalStateException("잘못된 SMTP 설정: " + config.getSummary());
            }
        }

        public void validateImapConfig(ImapProperties config) {
            if (!config.isValid()) {
                throw new IllegalStateException("잘못된 IMAP 설정: " + config.getSummary());
            }
        }
    }
}