package com.workith.mail.mailserver.service;

import com.workith.mail.mailserver.entity.VirtualDomain;
import com.workith.mail.mailserver.repository.VirtualDomainRepository;
import com.workith.mail.mailserver.config.SmtpProperties;
import com.workith.mail.mail.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 메일 서버 통합 서비스 (Phase 1 간소화 버전)
 * 
 * SMTP와 IMAP 서비스를 통합하여 관리하는 서비스입니다.
 * Phase 1에서는 기본적인 기능만 구현합니다.
 * 
 * @author Workith Mail Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "mail.provider", havingValue = "smtp")
public class MailServerIntegrationService {

    private final VirtualDomainRepository virtualDomainRepository;
    private final VirtualUserService virtualUserService;
    private final SmtpProperties smtpProperties;
    private final EmailService smtpEmailService;
    
    // 서비스 상태 관리
    private volatile boolean initialized = false;
    private volatile boolean healthy = false;
    
    // 통계 카운터
    private final AtomicLong totalSyncOperations = new AtomicLong(0);
    private final AtomicLong successfulSyncOperations = new AtomicLong(0);
    private final AtomicLong failedSyncOperations = new AtomicLong(0);

    /**
     * 서비스 초기화 상태 확인
     */
    public boolean isInitialized() {
        return initialized;
    }

    /**
     * 서비스 헬스 상태 확인
     */
    public boolean isHealthy() {
        return healthy && initialized;
    }

    /**
     * 애플리케이션 시작 시 메일 서버 초기화
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void initializeMailServer() {
        if (initialized) {
            log.info("메일 서버가 이미 초기화되었습니다");
            return;
        }
        
        log.info("메일 서버 초기화 시작");
        
        try {
            // 1. 기본 도메인 생성/확인
            initializeDefaultDomain();
            
            // 2. 서비스 상태 확인
            healthy = checkServiceHealth();
            
            initialized = true;
            log.info("메일 서버 초기화 완료");
            
        } catch (Exception e) {
            log.error("메일 서버 초기화 실패", e);
            healthy = false;
            throw new RuntimeException("메일 서버 초기화 실패", e);
        }
    }

    /**
     * 기본 도메인 초기화
     */
    @Transactional
    public void initializeDefaultDomain() {
        String defaultDomainName = smtpProperties.getDefaultDomain();
        log.info("기본 도메인 초기화: {}", defaultDomainName);
        
        VirtualDomain defaultDomain = virtualDomainRepository.findByName(defaultDomainName)
                .orElse(null);
        
        if (defaultDomain == null) {
            log.info("기본 도메인 생성: {}", defaultDomainName);
            
            defaultDomain = VirtualDomain.builder()
                    .domain(defaultDomainName)
                    .description("Default domain for " + defaultDomainName)
                    .active(true)
                    .build();
            
            virtualDomainRepository.save(defaultDomain);
            log.info("기본 도메인 생성 완료: {}", defaultDomainName);
        } else {
            log.info("기본 도메인이 이미 존재합니다: {}", defaultDomainName);
        }
    }

    /**
     * 서비스 헬스 체크
     */
    private boolean checkServiceHealth() {
        try {
            // SMTP 서비스 상태 확인
            boolean smtpHealthy = smtpEmailService.isServiceAvailable();
            
            // 데이터베이스 연결 확인
            boolean dbHealthy = virtualUserService.isServiceAvailable();
            
            log.info("서비스 헬스 체크 - SMTP: {}, DB: {}", smtpHealthy, dbHealthy);
            return smtpHealthy && dbHealthy;
            
        } catch (Exception e) {
            log.error("서비스 헬스 체크 실패", e);
            return false;
        }
    }

    /**
     * OAuth2 사용자와 가상 사용자 동기화 (Phase 1 기본 구현)
     */
    @Transactional
    public void syncOAuth2UsersWithVirtualUsers() {
        log.info("OAuth2 사용자와 가상 사용자 동기화 시작");
        
        // TODO: OAuth2 사용자와 가상 사용자 동기화 로직 구현
        log.info("OAuth2 사용자와 가상 사용자 동기화 완료 - Phase 1에서는 기본 구현");
    }

    /**
     * 메일 서버 상태 정보 클래스
     */
    @lombok.Data
    public static class MailServerStatus {
        private boolean initialized;
        private boolean healthy;
        private String smtpServiceType;
        private long totalSyncOperations;
        private long successfulSyncOperations;
        private long failedSyncOperations;
        private int activeSyncedUsers;
        private LocalDateTime lastSyncTime;
        // TODO: Phase 2에서 추가 예정
        // private ImapService.ImapServiceMetrics imapMetrics;
        // private com.workith.mail.mail.dto.EmailResponse.Statistics smtpStatistics;
    }
}