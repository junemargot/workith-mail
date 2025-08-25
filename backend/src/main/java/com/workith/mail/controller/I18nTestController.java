package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * i18n 테스트를 위한 컨트롤러
 * Phase 1에서 다국어 설정이 제대로 작동하는지 확인하기 위한 테스트 엔드포인트
 */
@RestController
@RequestMapping("/api/v1/i18n-test")
public class I18nTestController {
    
    @Autowired
    private MessageSource messageSource;
    
    /**
     * 현재 로케일 정보와 메시지 테스트
     * 
     * @param locale 현재 요청의 로케일
     * @return 로케일 정보와 번역된 메시지들
     */
    @GetMapping("/locale")
    @PreAuthorize("permitAll()")
    // 이 메서드는 "하나의 로케일 정보"를 반환, 만약 List를 사용한다면 여러 로케일 정보를 반환하는 것처럼 보여서 부적절.
    // 여러 개의 로케일이 아니라, 현재 요청의 로케일 정보만 반환
    public ResponseEntity<Map<String, Object>> testLocale(Locale locale) {
    // locale은 하나의 객체 (현재 요청의 로케일)
    // 따라서 응답도 하나의 객체로 반환하는 것이 자연스럽다
        Map<String, Object> response = new HashMap<>();
        
        try {
            // 현재 로케일 정보
            response.put("locale", locale.toString());
            response.put("language", locale.getLanguage());
            response.put("country", locale.getCountry());
            response.put("displayName", locale.getDisplayName());
            
            // 메시지 테스트
            response.put("successMessage", messageSource.getMessage("api.success.general", null, locale));
            response.put("errorMessage", messageSource.getMessage("api.error.general", null, locale));
            response.put("authMessage", messageSource.getMessage("api.auth.unauthorized", null, locale));
            response.put("validationMessage", messageSource.getMessage("api.validation.failed", null, locale));
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            // 오류 발생 시 디버깅 정보 포함
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "MessageSource error");
            errorResponse.put("message", e.getMessage());
            errorResponse.put("locale", locale.toString());
            errorResponse.put("messageSource", messageSource != null ? "initialized" : "null");
            return ResponseEntity.status(500).body(errorResponse);
        }
    }
    
    /**
     * 기본 테스트 엔드포인트
     * 
     * @return 간단한 테스트 응답
     */
    @GetMapping("/test")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Map<String, Object>> test() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "ok");
        response.put("message", "i18n test controller is working");
        response.put("timestamp", System.currentTimeMillis());
        return ResponseEntity.ok(response);
    }

    /**
     * 간단한 언어 변경 테스트 (MessageSource 사용하지 않음)
     * 
     * @return 현재 설정된 언어 정보
     */
    @GetMapping("/language-change-simple")
    public ResponseEntity<Map<String, Object>> testLanguageChangeSimple() {
        Map<String, Object> response = new HashMap<>();
        
        try {
            // 기본 정보만 반환
            response.put("status", "ok");
            response.put("message", "Simple language change test");
            response.put("timestamp", System.currentTimeMillis());
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            // 오류 발생 시 상세 정보 포함
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Simple test error");
            errorResponse.put("message", e.getMessage());
            errorResponse.put("exceptionType", e.getClass().getSimpleName());
            errorResponse.put("stackTrace", e.getStackTrace()[0].toString());
            
            return ResponseEntity.status(500).body(errorResponse);
        }
    }
    
    /**
     * 특정 메시지 키의 번역 테스트
     * 
     * @param messageKey 테스트할 메시지 키
     * @param locale 현재 요청의 로케일
     * @return 번역된 메시지
     */
    @GetMapping("/message")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Map<String, String>> testMessage(
            @RequestParam String messageKey, 
            Locale locale) {
        
        Map<String, String> response = new HashMap<>();
        String translatedMessage = messageSource.getMessage(messageKey, null, locale);
        // getMessage 인자 : 메시지 키, 메시지 인자, 로케일
        
        response.put("messageKey", messageKey); 
        response.put("translatedMessage", translatedMessage);
        response.put("locale", locale.toString());
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 언어 변경 테스트
     * URL 파라미터 ?lang=en 또는 ?lang=ko로 언어 변경 테스트
     * 
     * @param locale 현재 요청의 로케일
     * @return 현재 설정된 언어 정보
     */
    @GetMapping("/language-change")
    @PreAuthorize("permitAll()")
    public ResponseEntity<Map<String, Object>> testLanguageChange(Locale locale) {
        Map<String, Object> response = new HashMap<>();
        
        try {
            // 기본 로케일 정보만 반환
            response.put("currentLocale", locale.toString());
            response.put("language", locale.getLanguage());
            response.put("country", locale.getCountry());
            response.put("message", "Language change test successful");
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            // 오류 발생 시 상세 정보 포함
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("error", "Language change test error");
            errorResponse.put("message", e.getMessage());
            errorResponse.put("exceptionType", e.getClass().getSimpleName());
            errorResponse.put("locale", locale.toString());
            
            return ResponseEntity.status(500).body(errorResponse);
        }
    }

    /**
     * ApiResponse i18n 기능 테스트 - 성공 응답
     * 
     * @param locale 현재 요청의 로케일
     * @return 다국어 메시지가 적용된 ApiResponse
     */
    @GetMapping("/api-response-success")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testApiResponseSuccess(Locale locale) {
        Map<String, Object> testData = new HashMap<>();
        testData.put("test", "data");
        testData.put("timestamp", System.currentTimeMillis());
        
        // 메시지 키를 사용한 ApiResponse 생성
        ApiResponse<Map<String, Object>> response = ApiResponse.successWithKey("api.success.general", testData);
        
        // 다국어 메시지 해결
        ApiResponse<Map<String, Object>> resolvedResponse = response.resolveMessage(locale);
        
        return ResponseEntity.ok(resolvedResponse);
    }

    /**
     * ApiResponse i18n 기능 테스트 - 에러 응답
     * 
     * @param locale 현재 요청의 로케일
     * @return 다국어 메시지가 적용된 ApiResponse
     */
    @GetMapping("/api-response-error")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Void>> testApiResponseError(Locale locale) {
        // 메시지 키를 사용한 ApiResponse 생성
        ApiResponse<Void> response = ApiResponse.errorWithKey("api.error.general");
        
        // 다국어 메시지 해결
        ApiResponse<Void> resolvedResponse = response.resolveMessage(locale);
        
        return ResponseEntity.ok(resolvedResponse);
    }

    /**
     * ApiResponse i18n 기능 테스트 - 인증 에러
     * 
     * @param locale 현재 요청의 로케일
     * @return 다국어 메시지가 적용된 ApiResponse
     */
    @GetMapping("/api-response-auth-error")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Void>> testApiResponseAuthError(Locale locale) {
        // 메시지 키를 사용한 ApiResponse 생성
        ApiResponse<Void> response = ApiResponse.errorWithKey("api.auth.unauthorized");
        
        // 다국어 메시지 해결
        ApiResponse<Void> resolvedResponse = response.resolveMessage(locale);
        
        return ResponseEntity.ok(resolvedResponse);
    }

    /**
     * ApiResponse i18n 기능 테스트 - 검증 에러
     * 
     * @param locale 현재 요청의 로케일
     * @return 다국어 메시지가 적용된 ApiResponse
     */
    @GetMapping("/api-response-validation-error")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Void>> testApiResponseValidationError(Locale locale) {
        // 메시지 키를 사용한 ApiResponse 생성
        ApiResponse<Void> response = ApiResponse.errorWithKey("api.validation.failed");
        
        // 다국어 메시지 해결
        ApiResponse<Void> resolvedResponse = response.resolveMessage(locale);
        
        return ResponseEntity.ok(resolvedResponse);
    }

    /**
     * ApiResponse i18n 기능 테스트 - 기존 API 호환성
     * 
     * @return 기존 방식의 ApiResponse (하드코딩된 메시지)
     */
    @GetMapping("/api-response-legacy")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testApiResponseLegacy() {
        Map<String, Object> testData = new HashMap<>();
        testData.put("test", "legacy data");
        testData.put("timestamp", System.currentTimeMillis());
        
        // 기존 방식의 ApiResponse (하드코딩된 메시지)
        ApiResponse<Map<String, Object>> response = ApiResponse.success("기존 방식 테스트", testData);
        
        return ResponseEntity.ok(response);
    }

    /**
     * ApiResponse i18n 기능 테스트 - 정적 메서드 사용
     * 
     * @param locale 현재 요청의 로케일
     * @return 정적 메서드를 사용한 다국어 메시지 해결
     */
    @GetMapping("/api-response-static")
    @PreAuthorize("permitAll()")
    public ResponseEntity<ApiResponse<Map<String, Object>>> testApiResponseStatic(Locale locale) {
        Map<String, Object> testData = new HashMap<>();
        testData.put("test", "static method test");
        testData.put("timestamp", System.currentTimeMillis());
        
        // 메시지 키를 사용한 ApiResponse 생성
        ApiResponse<Map<String, Object>> response = ApiResponse.successWithKey("api.success.test", testData);
        
        // 정적 메서드를 사용한 다국어 메시지 해결
        ApiResponse<Map<String, Object>> resolvedResponse = ApiResponse.resolveMessage(response, locale);
        
        return ResponseEntity.ok(resolvedResponse);
    }
}
