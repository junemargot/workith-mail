package com.workith.mail.common.util;

import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;

/**
 * 국제화(i18n) 유틸리티 클래스
 * 
 * 다국어 메시지 처리를 위한 편의 메서드들을 제공합니다.
 * - 현재 요청의 로케일 감지
 * - 메시지 키를 통한 다국어 메시지 해결
 * - 기본 로케일 처리
 */
public class I18nUtils {
    
    /**
     * 현재 요청의 로케일을 가져옵니다.
     * 
     * @return 현재 로케일, 요청이 없으면 기본 로케일
     */
    public static Locale getCurrentLocale() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                if (request != null) {
                    return request.getLocale();
                }
            }
        } catch (Exception e) {
            // 로그는 남기지 않고 기본값 반환
        }
        return Locale.getDefault();
    }
    
    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다.
     * 
     * @param messageKey 메시지 키
     * @param args 메시지 파라미터
     * @param defaultMessage 기본 메시지
     * @return 해결된 메시지
     */
    public static String getMessage(String messageKey, Object[] args, String defaultMessage) {
        return getMessage(messageKey, args, defaultMessage, getCurrentLocale());
    }
    
    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다.
     * 
     * @param messageKey 메시지 키
     * @param defaultMessage 기본 메시지
     * @return 해결된 메시지
     */
    public static String getMessage(String messageKey, String defaultMessage) {
        return getMessage(messageKey, null, defaultMessage, getCurrentLocale());
    }
    
    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다.
     * 
     * @param messageKey 메시지 키
     * @param args 메시지 파라미터
     * @param defaultMessage 기본 메시지
     * @param locale 로케일
     * @return 해결된 메시지
     */
    public static String getMessage(String messageKey, Object[] args, String defaultMessage, Locale locale) {
        if (!ApplicationContextProvider.isInitialized()) {
            return defaultMessage != null ? defaultMessage : messageKey;
        }
        
        try {
            MessageSource messageSource = ApplicationContextProvider.getBean(MessageSource.class);
            return messageSource.getMessage(messageKey, args, defaultMessage, locale);
        } catch (NoSuchMessageException e) {
            // 메시지 키가 없으면 기본 메시지 또는 메시지 키 반환
            return defaultMessage != null ? defaultMessage : messageKey;
        } catch (Exception e) {
            // 기타 예외 발생 시 기본 메시지 또는 메시지 키 반환
            return defaultMessage != null ? defaultMessage : messageKey;
        }
    }
    
    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다 (파라미터 없음).
     * 
     * @param messageKey 메시지 키
     * @param locale 로케일
     * @return 해결된 메시지
     */
    public static String getMessage(String messageKey, Locale locale) {
        return getMessage(messageKey, null, messageKey, locale);
    }
    
    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다 (현재 로케일 사용).
     * 
     * @param messageKey 메시지 키
     * @return 해결된 메시지
     */
    public static String getMessage(String messageKey) {
        return getMessage(messageKey, getCurrentLocale());
    }
    
    /**
     * 메시지 키가 존재하는지 확인합니다.
     * 
     * @param messageKey 메시지 키
     * @param locale 로케일
     * @return 메시지 키 존재 여부
     */
    public static boolean hasMessage(String messageKey, Locale locale) {
        if (!ApplicationContextProvider.isInitialized()) {
            return false;
        }
        
        // locale이 null인 경우 기본 로케일 사용
        if (locale == null) {
            locale = Locale.getDefault();
        }
        
        try {
            MessageSource messageSource = ApplicationContextProvider.getBean(MessageSource.class);
            messageSource.getMessage(messageKey, null, locale);
            return true;
        } catch (NoSuchMessageException e) {
            return false;
        }
    }
    
    /**
     * 메시지 키가 존재하는지 확인합니다 (현재 로케일 사용).
     * 
     * @param messageKey 메시지 키
     * @return 메시지 키 존재 여부
     */
    public static boolean hasMessage(String messageKey) {
        return hasMessage(messageKey, getCurrentLocale());
    }
}
