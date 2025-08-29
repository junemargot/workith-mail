package com.workith.mail.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.web.servlet.LocaleResolver;

import java.util.Locale;

/**
 * MessageSource 설정 클래스
 * 
 * 다국어 메시지 처리를 위한 MessageSource Bean을 설정합니다.
 * - 메시지 리소스 파일 위치 설정
 * - 인코딩 설정
 * - 캐시 설정
 * - 폴백 메시지 처리
 */
@Configuration
public class MessageSourceConfig {
    
    @Value("${spring.messages.basename:messages}")
    private String basename;
    
    @Value("${spring.messages.encoding:UTF-8}")
    private String encoding;
    
    @Value("${spring.messages.fallback-to-system-locale:false}")
    private boolean fallbackToSystemLocale;
    
    @Value("${spring.messages.cache-duration:3600}")
    private int cacheDuration;
    
    @Value("${app.i18n.default-locale}")
    private String defaultLocale;
    
    /**
     * MessageSource Bean 설정
     * 
     * @return 설정된 MessageSource 인스턴스
     */
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource messageSource = new ResourceBundleMessageSource();
        
        // 메시지 리소스 파일 위치 설정
        messageSource.setBasename(basename);
        
        // 인코딩 설정
        messageSource.setDefaultEncoding(encoding);
        
        // 시스템 로케일 폴백 설정
        messageSource.setFallbackToSystemLocale(fallbackToSystemLocale);
        
        // 캐시 설정 (초 단위)
        messageSource.setCacheSeconds(cacheDuration);
        
        // 기본 로케일 설정
        messageSource.setDefaultLocale(parseLocale(defaultLocale));
        
        return messageSource;
    }
    
    /**
     * 문자열을 Locale 객체로 변환합니다.
     * 
     * @param localeString 로케일 문자열 (예: "ko", "en", "ko_KR", "en_US")
     * @return Locale 객체
     */
    private Locale parseLocale(String localeString) {
        if (localeString == null || localeString.trim().isEmpty()) {
            // defaultLocale이 null일 수 있으므로 null 안전성 확보
            return defaultLocale != null ? parseLocale(defaultLocale) : Locale.ENGLISH;
        }
        
        String[] parts = localeString.split("_");
        if (parts.length == 1) {
            return new Locale(parts[0]);
        } else if (parts.length == 2) {
            return new Locale(parts[0], parts[1]);
        } else {
            return new Locale(parts[0], parts[1], parts[2]);
        }
    }
}
