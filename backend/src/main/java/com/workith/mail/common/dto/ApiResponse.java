package com.workith.mail.common.dto;

import com.workith.mail.common.util.ApplicationContextProvider;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;

import java.util.Locale;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    
    private boolean success;
    private String message;
    private String messageKey;  // 추가: 메시지 키
    private T data;

    // 기존 생성자 호환성을 위한 생성자
    public ApiResponse(boolean success, String message, T data) {
        this.success = success;
        this.message = message; // 실제로 사용자에게 보여질 해결된 다국어 메시지
        this.messageKey = null;
        this.data = data;
    }

    // 기존 메서드들 유지 (하드코딩된 메시지)
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, "성공", data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(true, "성공", null);
    }

    public static ApiResponse<Void> success(String message) {
        return new ApiResponse<>(true, message, null);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null);
    }

    // 새로운 i18n 지원 메서드들
    public static <T> ApiResponse<T> successWithKey(String messageKey, T data) {
        return new ApiResponse<>(true, null, messageKey, data);
    }

    public static <T> ApiResponse<T> successWithKey(String messageKey) {
        return new ApiResponse<>(true, null, messageKey, null);
    }

    public static <T> ApiResponse<T> errorWithKey(String messageKey) {
        return new ApiResponse<>(false, null, messageKey, null);
    }

    public static <T> ApiResponse<T> errorWithKey(String messageKey, T data) {
        return new ApiResponse<>(false, null, messageKey, data);
    }

    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다.
     * 
     * @param locale 로케일
     * @return 메시지가 해결된 ApiResponse
     */
    public ApiResponse<T> resolveMessage(Locale locale) {
        if (this.messageKey != null && ApplicationContextProvider.isInitialized()) { // 클래스 인스턴스스
            try {
                MessageSource messageSource = ApplicationContextProvider.getBean(MessageSource.class);
                String resolvedMessage = messageSource.getMessage(
                    this.messageKey, 
                    null, 
                    this.messageKey, 
                    locale
                );
                return new ApiResponse<>(this.success, resolvedMessage, this.messageKey, this.data);
            } catch (NoSuchMessageException e) {
                // 메시지 키가 없으면 원본 메시지 키를 그대로 사용
                return new ApiResponse<>(this.success, this.messageKey, this.messageKey, this.data);
            } catch (Exception e) {
                // 기타 예외 발생 시 원본 응답 반환
                return this;
            }
        }
        return this;
    }

    /**
     * 메시지 키를 사용하여 다국어 메시지를 해결합니다 (기본 로케일 사용).
     * 
     * @return 메시지가 해결된 ApiResponse
     */
    public ApiResponse<T> resolveMessage() {
        return resolveMessage(Locale.getDefault());
    }

    /**
     * 정적 메서드로 메시지 해결을 제공합니다.
     * 
     * @param response 원본 ApiResponse
     * @param locale 로케일
     * @return 메시지가 해결된 ApiResponse
     */
    public static <T> ApiResponse<T> resolveMessage(ApiResponse<T> response, Locale locale) {
        if (response != null) {
            return response.resolveMessage(locale);
        }
        return response;
    }

    /**
     * 정적 메서드로 메시지 해결을 제공합니다 (기본 로케일 사용).
     * 
     * @param response 원본 ApiResponse
     * @return 메시지가 해결된 ApiResponse
     */
    public static <T> ApiResponse<T> resolveMessage(ApiResponse<T> response) {
        return resolveMessage(response, Locale.getDefault());
    }
}