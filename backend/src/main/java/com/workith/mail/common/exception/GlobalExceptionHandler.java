package com.workith.mail.common.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @Autowired
    private MessageSource messageSource;

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e) {
        log.error("Business exception occurred: {}", e.getMessage());
        
        Locale locale = getCurrentLocale();
        String localizedMessage = getLocalizedMessage("api.error.business", new Object[]{e.getMessage()}, e.getMessage(), locale);
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(e.getStatus().value())
                .error(e.getStatus().getReasonPhrase())
                .message(localizedMessage)
                .path(getCurrentPath())
                .build();

        return ResponseEntity.status(e.getStatus()).body(errorResponse);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException e) {
        log.error("Validation exception occurred: {}", e.getMessage());
        
        Locale locale = getCurrentLocale();
        Map<String, String> errors = localizeFieldErrors(e.getBindingResult().getFieldErrors(), locale);
        
        String localizedMessage = getLocalizedMessage("api.validation.failed", null, "입력값 검증에 실패했습니다.", locale);

        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Validation Failed")
                .message(localizedMessage)
                .details(errors)
                .path(getCurrentPath())
                .build();

        return ResponseEntity.badRequest().body(errorResponse);
    }

    @ExceptionHandler(BindException.class)
    public ResponseEntity<ErrorResponse> handleBindException(BindException e) {
        log.error("Bind exception occurred: {}", e.getMessage());
        
        Locale locale = getCurrentLocale();
        Map<String, String> errors = localizeFieldErrors(e.getBindingResult().getFieldErrors(), locale);
        
        String localizedMessage = getLocalizedMessage("api.error.business", new Object[]{"데이터 바인딩 오류"}, "데이터 바인딩에 실패했습니다.", locale);

        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(HttpStatus.BAD_REQUEST.value())
                .error("Bind Failed")
                .message(localizedMessage)
                .details(errors)
                .path(getCurrentPath())
                .build();

        return ResponseEntity.badRequest().body(errorResponse);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception e) {
        log.error("Unexpected exception occurred: ", e);
        
        Locale locale = getCurrentLocale();
        String localizedMessage = getLocalizedMessage("api.server.error", null, "서버 내부 오류가 발생했습니다.", locale);
        
        ErrorResponse errorResponse = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                .error("Internal Server Error")
                .message(localizedMessage)
                .path(getCurrentPath())
                .build();

        return ResponseEntity.internalServerError().body(errorResponse);
    }

    /**
     * 현재 로케일을 가져옵니다.
     */
    private Locale getCurrentLocale() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null && attributes.getRequest() != null) {
                return attributes.getRequest().getLocale();
            }
        } catch (Exception e) {
            log.warn("Failed to get current locale, using default", e);
        }
        return Locale.getDefault();
    }

    /**
     * 다국어 메시지를 해결합니다.
     */
    private String getLocalizedMessage(String messageKey, Object[] args, String defaultMessage, Locale locale) {
        try {
            return messageSource.getMessage(messageKey, args, defaultMessage, locale);
        } catch (NoSuchMessageException e) {
            log.warn("Message key not found: {}, using default message", messageKey);
            return defaultMessage;
        } catch (Exception e) {
            log.warn("Failed to resolve message for key: {}, using default message", messageKey, e);
            return defaultMessage;
        }
    }

    /**
     * 필드별 검증 에러 메시지를 다국어화합니다.
     */
    private Map<String, String> localizeFieldErrors(java.util.List<FieldError> fieldErrors, Locale locale) {
        Map<String, String> errors = new HashMap<>();
        
        for (FieldError error : fieldErrors) {
            String fieldName = error.getField();
            String messageKey = "api.validation.field." + fieldName;
            String localizedMessage = getLocalizedMessage(messageKey, null, error.getDefaultMessage(), locale);
            errors.put(fieldName, localizedMessage);
        }
        
        return errors;
    }

    private String getCurrentPath() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null && attributes.getRequest() != null) {
                return attributes.getRequest().getRequestURI();
            }
        } catch (Exception e) {
            log.warn("Failed to get current path", e);
        }
        return "/api/v1/unknown";
    }
}