package com.workith.mail.common.dto;

import com.workith.mail.common.util.I18nUtils;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Locale;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    
    private boolean success;
    private String message;
    private String messageKey;  // 메시지 키
    private T data;

    // 기존 생성자 호환성을 위한 생성자
    public ApiResponse(boolean success, String message, T data) {
        this.success = success;
        this.message = message; // 실제로 사용자에게 보여질 해결된 다국어 메시지
        this.messageKey = null;
        this.data = data;
    }

    // 기본 성공/실패 메서드들
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(true, null, data);
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(true, null, null);
    }

    public static ApiResponse<Void> success(String message) {
        return new ApiResponse<>(true, message, null);
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null);
    }

    // i18n 지원 메서드들
    public static <T> ApiResponse<T> successWithKey(String messageKey, T data) {
        return new ApiResponse<>(true, null, messageKey, data);
    }

    public static <T> ApiResponse<T> errorWithKey(String messageKey) {
        return new ApiResponse<>(false, null, messageKey, null);
    }

    public static <T> ApiResponse<T> errorWithKey(String messageKey, T data) {
        return new ApiResponse<>(false, null, messageKey, data);
    }
}