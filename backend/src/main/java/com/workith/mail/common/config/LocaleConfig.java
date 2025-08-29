package com.workith.mail.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Spring Boot i18n 설정
 * 
 * 다국어 지원을 위한 LocaleResolver와 LocaleChangeInterceptor를 설정합니다.
 * - Accept-Language 헤더 기반 언어 감지
 * - URL 파라미터를 통한 언어 변경 (?lang=en)
 */
@Configuration
public class LocaleConfig implements WebMvcConfigurer {
    
    @Value("${app.i18n.default-locale}")
    private String defaultLocale;
    
    @Value("${app.i18n.supported-locales}")
    private String supportedLocales;
    
    /**
     * LocaleResolver 설정
     * Accept-Language 헤더를 기반으로 언어를 감지합니다.
     */
    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        
        // defaultLocale이 null이면 영어를 기본값으로 설정
        Locale defaultLocaleObj = (defaultLocale != null && !defaultLocale.trim().isEmpty()) 
            ? parseLocale(defaultLocale) 
            : Locale.ENGLISH;
            
        resolver.setDefaultLocale(defaultLocaleObj);
        List<Locale> supportedLocaleList = parseSupportedLocales(supportedLocales);
        resolver.setSupportedLocales(supportedLocaleList);
        return resolver;
    }
    
    /**
     * LocaleChangeInterceptor 설정
     * URL 파라미터를 통해 언어를 변경할 수 있도록 합니다.
     * 예: ?lang=en, ?lang=ko
     */
    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");  // URL 파라미터 이름 설정
        return interceptor;
    }
    
    /**
     * 인터셉터 등록
     * 모든 요청에 LocaleChangeInterceptor를 적용합니다.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor());
    }
    
    /**
     * 문자열을 Locale 객체로 변환
     */
    private Locale parseLocale(String localeString) {
        if (localeString == null || localeString.trim().isEmpty()) {
            // defaultLocale이 null이거나 비어있으면 영어를 기본값으로 사용
            return (defaultLocale != null && !defaultLocale.trim().isEmpty()) 
                ? parseLocale(defaultLocale)  // 재귀 호출로 순환 참조 버그 수정
                : Locale.ENGLISH;
        }
        
        String[] parts = localeString.split("_");
        if (parts.length >= 2) {
            return new Locale(parts[0], parts[1]);
        } else {
            return new Locale(parts[0]);
        }
    }
    
    /**
     * 쉼표로 구분된 로케일 문자열을 Locale 리스트로 변환
     */
    private List<Locale> parseSupportedLocales(String localesString) {
        if (localesString == null || localesString.trim().isEmpty()) {
            return Arrays.asList(new Locale("en"), new Locale("ko")); // 지원하는 로케일은 고정
        }
        
        return Arrays.stream(localesString.split(","))
                .map(String::trim)
                .map(this::parseLocale)
                .toList();
    }
}
