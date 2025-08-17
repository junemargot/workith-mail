package com.workith.mail.mail.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 이메일 서비스 설정 속성 클래스
 * 
 * application.yml의 mail 속성을 바인딩하는 설정 클래스입니다.
 * AWS SES와 SMTP 모든 설정을 포함합니다.
 * 
 * @author Workith Mail Team
 */
@Data
@Validated
@ConfigurationProperties(prefix = "mail")
public class EmailProperties {

    /**
     * 이메일 서비스 제공자 (ses, smtp)
     */
    @NotBlank(message = "이메일 서비스 제공자는 필수입니다")
    private String provider = "smtp";

    /**
     * 기본 발신자 이메일
     */
    @Email(message = "올바른 이메일 형식이 아닙니다")
    private String defaultFromEmail = "noreply@workith.com";

    /**
     * 기본 발신자 이름
     */
    private String defaultFromName = "Workith Mail";

    /**
     * 비동기 발송 활성화 여부
     */
    private boolean asyncEnabled = true;

    /**
     * AWS SES 설정
     */
    @Valid
    private SesProperties ses = new SesProperties();

    /**
     * SMTP 설정
     */
    @Valid
    private SmtpProperties smtp = new SmtpProperties();

    /**
     * 재시도 설정
     */
    @Valid
    private RetryProperties retry = new RetryProperties();

    /**
     * 템플릿 설정
     */
    @Valid
    private TemplateProperties template = new TemplateProperties();

    /**
     * 모니터링 설정
     */
    @Valid
    private MonitoringProperties monitoring = new MonitoringProperties();

    /**
     * AWS SES 관련 설정
     */
    @Data
    public static class SesProperties {

        /**
         * AWS 리전
         */
        @NotBlank(message = "AWS 리전은 필수입니다")
        private String region = "ap-northeast-2";

        /**
         * AWS 액세스 키 ID (환경변수 사용 권장)
         */
        private String accessKeyId;

        /**
         * AWS 시크릿 액세스 키 (환경변수 사용 권장)
         */
        private String secretAccessKey;

        /**
         * AWS 프로파일 이름
         */
        private String profileName;

        /**
         * 발신자 이메일 (SES에서 검증된 이메일)
         */
        @Email(message = "올바른 이메일 형식이 아닙니다")
        private String fromEmail;

        /**
         * 발신자 이름
         */
        private String fromName;

        /**
         * Configuration Set (선택사항)
         */
        private String configurationSet;

        /**
         * 최대 재시도 횟수
         */
        @Min(value = 0, message = "재시도 횟수는 0 이상이어야 합니다")
        private int maxRetries = 3;

        /**
         * 요청 타임아웃 (초)
         */
        @Min(value = 1, message = "타임아웃은 1초 이상이어야 합니다")
        private int requestTimeout = 30;

        /**
         * 연결 타임아웃 (초)
         */
        @Min(value = 1, message = "연결 타임아웃은 1초 이상이어야 합니다")
        private int connectionTimeout = 10;

        /**
         * 소켓 타임아웃 (초)
         */
        @Min(value = 1, message = "소켓 타임아웃은 1초 이상이어야 합니다")
        private int socketTimeout = 30;

        /**
         * 발송 통계 수집 활성화
         */
        private boolean statisticsEnabled = true;

        /**
         * 반송/불만 이벤트 처리 활성화
         */
        private boolean eventHandlingEnabled = true;
    }

    /**
     * SMTP 관련 설정
     */
    @Data
    public static class SmtpProperties {

        /**
         * SMTP 서버 호스트
         */
        @NotBlank(message = "SMTP 호스트는 필수입니다")
        private String host = "localhost";

        /**
         * SMTP 서버 포트
         */
        @Min(value = 1, message = "포트는 1 이상이어야 합니다")
        private int port = 1025;

        /**
         * 사용자명
         */
        private String username;

        /**
         * 비밀번호
         */
        private String password;

        /**
         * 인증 사용 여부
         */
        private boolean auth = false;

        /**
         * STARTTLS 활성화 여부
         */
        private boolean startTlsEnable = false;

        /**
         * STARTTLS 필수 여부
         */
        private boolean startTlsRequired = false;

        /**
         * SSL 활성화 여부
         */
        private boolean sslEnable = false;

        /**
         * 디버그 모드 활성화
         */
        private boolean debug = false;

        /**
         * 모든 호스트 신뢰 (개발환경용)
         */
        private boolean trustAll = false;

        /**
         * 연결 타임아웃 (밀리초)
         */
        @Min(value = 1000, message = "연결 타임아웃은 1000ms 이상이어야 합니다")
        private int connectionTimeout = 10000;

        /**
         * 읽기 타임아웃 (밀리초)
         */
        @Min(value = 1000, message = "읽기 타임아웃은 1000ms 이상이어야 합니다")
        private int timeout = 10000;

        /**
         * 쓰기 타임아웃 (밀리초)
         */
        @Min(value = 1000, message = "쓰기 타임아웃은 1000ms 이상이어야 합니다")
        private int writeTimeout = 10000;

        /**
         * 발신자 이메일
         */
        @Email(message = "올바른 이메일 형식이 아닙니다")
        private String fromEmail;

        /**
         * 발신자 이름
         */
        private String fromName;
    }

    /**
     * 재시도 관련 설정
     */
    @Data
    public static class RetryProperties {

        /**
         * 재시도 활성화 여부
         */
        private boolean enabled = true;

        /**
         * 최대 재시도 횟수
         */
        @Min(value = 0, message = "최대 재시도 횟수는 0 이상이어야 합니다")
        private int maxAttempts = 3;

        /**
         * 재시도 간격 (밀리초)
         */
        @Min(value = 100, message = "재시도 간격은 100ms 이상이어야 합니다")
        private long delay = 1000;

        /**
         * 지수 백오프 배율
         */
        @Min(value = 1, message = "백오프 배율은 1 이상이어야 합니다")
        private double multiplier = 2.0;

        /**
         * 최대 재시도 간격 (밀리초)
         */
        @Min(value = 1000, message = "최대 재시도 간격은 1000ms 이상이어야 합니다")
        private long maxDelay = 30000;

        /**
         * 재시도 가능한 오류 패턴
         */
        private String[] retryableErrors = {
            "Throttling", "ServiceUnavailable", "InternalServerError",
            "TooManyRequests", "SMTP_CONNECTION_FAILED", "SMTP_TIMEOUT"
        };
    }

    /**
     * 템플릿 관련 설정
     */
    @Data
    public static class TemplateProperties {

        /**
         * 템플릿 엔진 사용 여부
         */
        private boolean enabled = true;

        /**
         * 템플릿 엔진 유형 (thymeleaf, freemarker, velocity)
         */
        private String engine = "thymeleaf";

        /**
         * 템플릿 경로
         */
        private String path = "classpath:templates/mail/";

        /**
         * 템플릿 파일 확장자
         */
        private String suffix = ".html";

        /**
         * 템플릿 캐시 활성화
         */
        private boolean cacheEnabled = true;

        /**
         * 템플릿 캐시 TTL (초)
         */
        @Min(value = 60, message = "캐시 TTL은 60초 이상이어야 합니다")
        private long cacheTtl = 3600;
    }

    /**
     * 모니터링 관련 설정
     */
    @Data
    public static class MonitoringProperties {

        /**
         * 메트릭 수집 활성화
         */
        private boolean metricsEnabled = true;

        /**
         * 통계 수집 활성화
         */
        private boolean statisticsEnabled = true;

        /**
         * 성능 로깅 활성화
         */
        private boolean performanceLoggingEnabled = true;

        /**
         * 느린 이메일 발송 임계값 (밀리초)
         */
        @Min(value = 100, message = "느린 이메일 임계값은 100ms 이상이어야 합니다")
        private long slowEmailThreshold = 5000;

        /**
         * 에러 알림 활성화
         */
        private boolean errorNotificationEnabled = false;

        /**
         * 에러 알림 받을 이메일
         */
        @Email(message = "올바른 이메일 형식이 아닙니다")
        private String errorNotificationEmail;

        /**
         * 대시보드 활성화
         */
        private boolean dashboardEnabled = false;

        /**
         * 헬스체크 엔드포인트 활성화
         */
        private boolean healthCheckEnabled = true;
    }

    /**
     * 현재 설정된 서비스 제공자 확인
     */
    public boolean isSesProvider() {
        return "ses".equalsIgnoreCase(provider);
    }

    /**
     * 현재 설정된 서비스 제공자 확인
     */
    public boolean isSmtpProvider() {
        return "smtp".equalsIgnoreCase(provider);
    }

    /**
     * 유효한 발신자 이메일 반환
     */
    public String getEffectiveFromEmail() {
        if (isSesProvider() && ses.getFromEmail() != null) {
            return ses.getFromEmail();
        } else if (isSmtpProvider() && smtp.getFromEmail() != null) {
            return smtp.getFromEmail();
        }
        return defaultFromEmail;
    }

    /**
     * 유효한 발신자 이름 반환
     */
    public String getEffectiveFromName() {
        if (isSesProvider() && ses.getFromName() != null) {
            return ses.getFromName();
        } else if (isSmtpProvider() && smtp.getFromName() != null) {
            return smtp.getFromName();
        }
        return defaultFromName;
    }
}