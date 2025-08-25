package com.workith.mail.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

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
    
    /**
     * LocaleResolver 설정
     * Accept-Language 헤더를 기반으로 언어를 감지합니다.
     */
    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setDefaultLocale(Locale.KOREA);  // 기본 언어를 한국어로 설정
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
}
