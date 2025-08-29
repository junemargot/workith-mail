package com.workith.mail.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 메일 수신 설정
 * Lambda에서 호출되는 API의 인증 및 도메인 설정
 */
@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "mail-reception")
public class MailReceptionConfig {
    
    /**
     * Lambda에서 사용하는 API 키
     */
    private String apiKey = "workith-mail-lambda-key-2024";
    
    /**
     * 메일 수신을 허용하는 도메인 목록
     */
    private List<String> allowedDomains = new ArrayList<>();
    
    /**
     * 기본 생성자에서 기본 도메인 추가
     */
    public MailReceptionConfig() {
        this.allowedDomains.add("wrkth.in");
        this.allowedDomains.add("dev.wrkth.in");
    }
    
    /**
     * API 키 검증
     */
    public boolean isValidApiKey(String key) {
        return this.apiKey != null && this.apiKey.equals(key);
    }
    
    /**
     * 도메인이 허용 목록에 있는지 확인
     */
    public boolean isAllowedDomain(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        
        String domain = email.substring(email.lastIndexOf("@") + 1);
        return allowedDomains.stream()
                .anyMatch(allowed -> domain.equals(allowed) || domain.endsWith("." + allowed));
    }
}