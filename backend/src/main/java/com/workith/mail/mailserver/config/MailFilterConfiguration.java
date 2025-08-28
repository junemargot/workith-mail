package com.workith.mail.mailserver.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;

/**
 * Mail Filter 전용 설정
 * mail-filter 프로파일에서만 활성화
 */
@Slf4j
@Configuration
@Profile("mail-filter")
@ConditionalOnProperty(name = "mail.filter.enabled", havingValue = "true")
public class MailFilterConfiguration {
    
    /**
     * Mail Filter 서비스 시작 로그
     */
    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        log.info("========================================");
        log.info("   Workith Mail Filter Service Started  ");
        log.info("========================================");
        log.info("Profile: mail-filter");
        log.info("Port: 10025 (Content Filter)");
        log.info("Ready to process emails from Postfix");
        log.info("========================================");
    }
    
    /**
     * Content Filter 관련 Bean 설정들이 여기에 추가될 수 있음
     * 예: ThreadPoolTaskExecutor, MessageConverter 등
     */
}