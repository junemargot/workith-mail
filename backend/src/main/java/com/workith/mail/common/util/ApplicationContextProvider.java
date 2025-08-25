package com.workith.mail.common.util;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

/**
 * ApplicationContext 접근을 위한 유틸리티 클래스
 * 
 * 정적 메서드에서 Spring Bean에 접근할 수 있도록 ApplicationContext를 제공합니다.
 * 주로 MessageSource에 접근하여 다국어 메시지를 가져올 때 사용됩니다.
 */
@Component
public class ApplicationContextProvider implements ApplicationContextAware {
    
    private static ApplicationContext applicationContext;
    
    /**
     * ApplicationContext 설정
     * Spring이 애플리케이션 시작 시 자동으로 호출합니다.
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        ApplicationContextProvider.applicationContext = applicationContext;
    }
    
    /**
     * ApplicationContext 반환
     * 정적 메서드에서 Spring Bean에 접근할 때 사용합니다.
     * 
     * @return ApplicationContext 인스턴스
     */
    public static ApplicationContext getApplicationContext() {
        return applicationContext;
    }
    
    /**
     * 특정 타입의 Bean을 반환
     * 
     * @param type Bean의 타입
     * @param <T> Bean의 타입 파라미터
     * @return Bean 인스턴스
     */
    public static <T> T getBean(Class<T> type) {
        if (applicationContext == null) {
            throw new IllegalStateException("ApplicationContext is not initialized yet");
        }
        return applicationContext.getBean(type);
    }
    
    /**
     * 특정 이름의 Bean을 반환
     * 
     * @param name Bean의 이름
     * @return Bean 인스턴스
     */
    public static Object getBean(String name) {
        if (applicationContext == null) {
            throw new IllegalStateException("ApplicationContext is not initialized yet");
        }
        return applicationContext.getBean(name);
    }
    
    /**
     * ApplicationContext가 할당되었는지 확인
     * 
     * @return 
     */
    public static boolean isInitialized() {
        return applicationContext != null;
    }
}
