package com.workith.mail.mail.dto;

import com.workith.mail.common.util.I18nUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 이메일 발송 응답 DTO
 * 
 * 이메일 발송 결과와 관련 정보를 담는 데이터 전송 객체입니다.
 * 성공/실패 상태와 상세 정보를 제공합니다.
 * 
 * @author Workith Mail Team
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailResponse {

    /**
     * 발송 성공 여부
     */
    private Boolean success;

    /**
     * 메시지 ID
     */
    private String messageId;

    /**
     * AWS SES 메시지 ID (SES 사용 시)
     */
    private String sesMessageId;

    /**
     * 발송 시간
     */
    private LocalDateTime sentAt;

    /**
     * 응답 메시지
     */
    private String message;

    /**
     * 오류 코드 (실패 시)
     */
    private String errorCode;

    /**
     * 오류 상세 내용 (실패 시)
     */
    private String errorDetails;

    /**
     * 재시도 가능 여부
     */
    @Builder.Default
    private Boolean retryable = false;

    /**
     * 발송된 수신자 목록
     */
    private List<String> deliveredTo;

    /**
     * 실패한 수신자 목록
     */
    private List<String> failedTo;

    /**
     * 반송된 수신자 목록
     */
    private List<String> bouncedTo;

    /**
     * 처리 시간 (밀리초)
     */
    private Long processingTimeMs;

    /**
     * 사용된 서비스 유형 (SES, SMTP 등)
     */
    private String serviceType;

    /**
     * 추가 메타데이터
     */
    private java.util.Map<String, Object> metadata;

    /**
     * 편의 메서드: isSuccess() - 성공 여부 반환
     */
    public boolean isSuccess() {
        return success != null && success;
    }

    /**
     * 빌더에 timestamp 메서드 추가를 위한 정적 내부 클래스 확장
     */
    public static class EmailResponseBuilder {
        
        /**
         * timestamp 메서드 - sentAt 설정을 위한 편의 메서드
         */
        public EmailResponseBuilder timestamp(LocalDateTime timestamp) {
            this.sentAt = timestamp;
            return this;
        }
    }

    /**
     * 정적 팩토리 메서드들
     */
    public static EmailResponse success(String messageId) {
        return EmailResponse.builder()
                .success(true)
                .messageId(messageId)
                .sentAt(LocalDateTime.now())
                .message(I18nUtils.getMessage("email.response.sendSuccess"))
                .build();
    }

    public static EmailResponse success(String messageId, String sesMessageId, String serviceType) {
        return EmailResponse.builder()
                .success(true)
                .messageId(messageId)
                .sesMessageId(sesMessageId)
                .sentAt(LocalDateTime.now())
                .serviceType(serviceType)
                .message(I18nUtils.getMessage("email.response.sendSuccess"))
                .build();
    }

    public static EmailResponse failure(String messageId, String errorCode, String errorDetails) {
        return EmailResponse.builder()
                .success(false)
                .messageId(messageId)
                .errorCode(errorCode)
                .errorDetails(errorDetails)
                .sentAt(LocalDateTime.now())
                .message(I18nUtils.getMessage("email.response.sendFailed"))
                .retryable(isRetryableError(errorCode))
                .build();
    }

    public static EmailResponse failure(String messageId, String errorCode, String errorDetails, String serviceType) {
        return EmailResponse.builder()
                .success(false)
                .messageId(messageId)
                .errorCode(errorCode)
                .errorDetails(errorDetails)
                .serviceType(serviceType)
                .sentAt(LocalDateTime.now())
                .message(I18nUtils.getMessage("email.response.sendFailed"))
                .retryable(isRetryableError(errorCode))
                .build();
    }

    /**
     * 재시도 가능한 오류인지 판단
     * 
     * @param errorCode 오류 코드
     * @return 재시도 가능 여부
     */
    private static boolean isRetryableError(String errorCode) {
        if (errorCode == null) return false;
        
        // AWS SES 재시도 가능한 오류들
        return errorCode.equals("Throttling") ||
               errorCode.equals("ServiceUnavailable") ||
               errorCode.equals("InternalServerError") ||
               errorCode.equals("TooManyRequests") ||
               // SMTP 재시도 가능한 오류들
               errorCode.equals("SMTP_CONNECTION_FAILED") ||
               errorCode.equals("SMTP_TIMEOUT") ||
               errorCode.equals("SMTP_TEMPORARY_FAILURE");
    }

    /**
     * 이메일 발송 통계 내부 클래스
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Statistics {
        
        /**
         * 총 발송 시도 수
         */
        private Long totalSent;

        /**
         * 성공한 발송 수
         */
        private Long successfulSent;

        /**
         * 실패한 발송 수
         */
        private Long failedSent;

        /**
         * 발송된 메일 수 (sentCount 호환)
         */
        private Integer sentCount;

        /**
         * 실패한 메일 수 (failedCount 호환)
         */
        private Integer failedCount;

        /**
         * 대기 중인 메일 수
         */
        private Integer queuedCount;

        /**
         * 타임스탬프
         */
        private LocalDateTime timestamp;

        /**
         * 반송된 메일 수
         */
        private Long bounced;

        /**
         * 스팸으로 분류된 메일 수
         */
        private Long spam;

        /**
         * 수신 거부된 메일 수
         */
        private Long rejected;

        /**
         * 평균 처리 시간 (밀리초)
         */
        private Double averageProcessingTimeMs;

        /**
         * 통계 수집 기간 시작
         */
        private LocalDateTime periodStart;

        /**
         * 통계 수집 기간 종료
         */
        private LocalDateTime periodEnd;

        /**
         * 서비스 유형
         */
        private String serviceType;

        /**
         * 성공률 계산
         * 
         * @return 성공률 (0.0 ~ 1.0)
         */
        public Double getSuccessRate() {
            if (totalSent == null || totalSent == 0) return 0.0;
            return (double) successfulSent / totalSent;
        }

        /**
         * 실패율 계산
         * 
         * @return 실패율 (0.0 ~ 1.0)
         */
        public Double getFailureRate() {
            if (totalSent == null || totalSent == 0) return 0.0;
            return (double) failedSent / totalSent;
        }

        /**
         * 반송률 계산
         * 
         * @return 반송률 (0.0 ~ 1.0)
         */
        public Double getBounceRate() {
            if (totalSent == null || totalSent == 0) return 0.0;
            return (double) bounced / totalSent;
        }
    }

    /**
     * 발송 제한 정보 내부 클래스
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendingQuota {
        
        /**
         * 24시간 발송 제한량
         */
        private Long maxSend24Hour;

        /**
         * 초당 발송 제한량
         */
        private Double maxSendRate;

        /**
         * 24시간 최대 발송량 (호환성)
         */
        private Double max24HourSend;

        /**
         * 지난 24시간 발송량 (호환성)
         */
        private Long sentLast24Hours;

        /**
         * 남은 발송 가능량
         */
        private Long remainingQuota;

        /**
         * 제한량 초기화 시간
         */
        private LocalDateTime quotaResetTime;

        /**
         * 서비스 유형
         */
        private String serviceType;

        /**
         * 발송 가능 여부 확인
         * 
         * @return 발송 가능 여부
         */
        public Boolean canSend() {
            return remainingQuota != null && remainingQuota > 0;
        }

        /**
         * 사용률 계산
         * 
         * @return 할당량 사용률 (0.0 ~ 1.0)
         */
        public Double getUsageRate() {
            if (maxSend24Hour == null || maxSend24Hour == 0) return 0.0;
            return (double) sentLast24Hours / maxSend24Hour;
        }
    }
}