package com.workith.mail.mailserver.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.*;

/**
 * SMTP 서버 연결 설정 프로퍼티
 * application.yml에서 mail.smtp 설정을 바인딩
 * 
 * @author Workith Mail Team
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "mail.smtp")
public class SmtpProperties {

    /**
     * SMTP 서버 호스트
     */
    @NotBlank(message = "SMTP 서버 호스트는 필수입니다")
    private String host = "localhost";

    /**
     * SMTP 서버 포트
     */
    @Min(value = 1, message = "SMTP 포트는 1 이상이어야 합니다")
    @Max(value = 65535, message = "SMTP 포트는 65535 이하여야 합니다")
    private int port = 25;

    /**
     * SMTP Submission 포트
     */
    @Min(value = 1, message = "Submission 포트는 1 이상이어야 합니다")
    @Max(value = 65535, message = "Submission 포트는 65535 이하여야 합니다")
    private int submissionPort = 587;

    /**
     * SMTPS 포트 (SSL)
     */
    @Min(value = 1, message = "SMTPS 포트는 1 이상이어야 합니다")
    @Max(value = 65535, message = "SMTPS 포트는 65535 이하여야 합니다")
    private int sslPort = 465;

    /**
     * 인증 사용 여부
     */
    private boolean auth = true;

    /**
     * SSL 사용 여부
     */
    private boolean ssl = false;

    /**
     * STARTTLS 사용 여부
     */
    private boolean starttls = true;

    /**
     * 연결 타임아웃 (밀리초)
     */
    @Min(value = 1000, message = "연결 타임아웃은 최소 1초 이상이어야 합니다")
    private int connectionTimeout = 30000;

    /**
     * 읽기 타임아웃 (밀리초)
     */
    @Min(value = 1000, message = "읽기 타임아웃은 최소 1초 이상이어야 합니다")
    private int readTimeout = 60000;

    /**
     * 쓰기 타임아웃 (밀리초)
     */
    @Min(value = 1000, message = "쓰기 타임아웃은 최소 1초 이상이어야 합니다")
    private int writeTimeout = 60000;

    /**
     * 기본 인증 사용자명
     */
    private String username;

    /**
     * 기본 인증 비밀번호
     */
    private String password;

    /**
     * 기본 발송자 이메일
     */
    @Email(message = "유효한 이메일 주소를 입력해주세요")
    private String from;

    /**
     * 기본 발송자 이름
     */
    private String fromName = "Workith Mail Server";

    /**
     * 회신 주소
     */
    @Email(message = "유효한 이메일 주소를 입력해주세요")
    private String replyTo;

    /**
     * 기본 도메인
     */
    @NotBlank(message = "기본 도메인은 필수입니다")
    private String defaultDomain = "wrkth.in";

    /**
     * 시스템 관리자 이메일
     */
    @Email(message = "유효한 이메일 주소를 입력해주세요")
    private String systemAdminEmail;

    /**
     * 반송 처리 이메일
     */
    @Email(message = "유효한 이메일 주소를 입력해주세요")
    private String bounceEmail;

    /**
     * 최대 메시지 크기 (바이트)
     */
    @Min(value = 1024, message = "최대 메시지 크기는 최소 1KB 이상이어야 합니다")
    private long maxMessageSize = 26214400L; // 25MB

    /**
     * 최대 첨부파일 크기 (바이트)
     */
    @Min(value = 1024, message = "최대 첨부파일 크기는 최소 1KB 이상이어야 합니다")
    private long maxAttachmentSize = 10485760L; // 10MB

    /**
     * 최대 수신자 수
     */
    @Min(value = 1, message = "최대 수신자 수는 1 이상이어야 합니다")
    private int maxRecipients = 100;

    /**
     * IP당 최대 연결 수
     */
    @Min(value = 1, message = "최대 연결 수는 1 이상이어야 합니다")
    private int maxConnectionsPerIp = 10;

    /**
     * 시간당 최대 이메일 수
     */
    @Min(value = 1, message = "시간당 최대 이메일 수는 1 이상이어야 합니다")
    private int maxEmailsPerHour = 100;

    /**
     * 일일 최대 이메일 수
     */
    @Min(value = 1, message = "일일 최대 이메일 수는 1 이상이어야 합니다")
    private int maxEmailsPerDay = 1000;

    /**
     * 큐 설정
     */
    private Queue queue = new Queue();

    /**
     * 재시도 설정
     */
    private Retry retry = new Retry();

    /**
     * 보안 설정
     */
    private Security security = new Security();

    /**
     * 디버그 모드
     */
    private boolean debug = false;

    /**
     * 신뢰할 수 없는 인증서 허용
     */
    private boolean trustAllCertificates = false;

    /**
     * 신뢰할 호스트 목록
     */
    private String[] trustedHosts = {};

    /**
     * 신뢰할 IP 범위
     */
    private String[] trustedIpRanges = {"127.0.0.0/8", "10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"};

    /**
     * 차단할 IP 범위
     */
    private String[] blockedIpRanges = {};

    /**
     * 지원하는 인증 메커니즘
     */
    private String[] authMechanisms = {"LOGIN", "PLAIN", "CRAM-MD5"};

    /**
     * 지원하는 SMTP 확장
     */
    private String[] extensions = {"8BITMIME", "SIZE", "DSN", "ENHANCEDSTATUSCODES", "PIPELINING"};

    /**
     * 큐 설정
     */
    @Data
    public static class Queue {
        /**
         * 최대 큐 크기
         */
        @Min(value = 1, message = "최대 큐 크기는 1 이상이어야 합니다")
        private int maxSize = 1000;

        /**
         * 큐 처리 스레드 수
         */
        @Min(value = 1, message = "처리 스레드 수는 1 이상이어야 합니다")
        private int workerThreads = 5;

        /**
         * 배치 처리 크기
         */
        @Min(value = 1, message = "배치 크기는 1 이상이어야 합니다")
        private int batchSize = 10;

        /**
         * 큐 체크 간격 (밀리초)
         */
        @Min(value = 1000, message = "체크 간격은 최소 1초 이상이어야 합니다")
        private long checkInterval = 5000L;

        /**
         * 큐 정리 간격 (밀리초)
         */
        @Min(value = 60000, message = "정리 간격은 최소 1분 이상이어야 합니다")
        private long cleanupInterval = 300000L; // 5분
    }

    /**
     * 재시도 설정
     */
    @Data
    public static class Retry {
        /**
         * 최대 재시도 횟수
         */
        @Min(value = 0, message = "최대 재시도 횟수는 0 이상이어야 합니다")
        private int maxAttempts = 3;

        /**
         * 초기 재시도 간격 (밀리초)
         */
        @Min(value = 1000, message = "재시도 간격은 최소 1초 이상이어야 합니다")
        private long initialDelay = 5000L;

        /**
         * 최대 재시도 간격 (밀리초)
         */
        @Min(value = 1000, message = "최대 재시도 간격은 최소 1초 이상이어야 합니다")
        private long maxDelay = 3600000L; // 1시간

        /**
         * 재시도 간격 배수
         */
        @DecimalMin(value = "1.0", message = "재시도 간격 배수는 1.0 이상이어야 합니다")
        private double backoffMultiplier = 2.0;

        /**
         * 임시 실패 재시도 여부
         */
        private boolean retryTemporaryFailures = true;

        /**
         * 영구 실패 재시도 여부
         */
        private boolean retryPermanentFailures = false;
    }

    /**
     * 보안 설정
     */
    @Data
    public static class Security {
        /**
         * DKIM 서명 활성화
         */
        private boolean enableDkim = true;

        /**
         * SPF 검증 활성화
         */
        private boolean enableSpf = true;

        /**
         * DMARC 검증 활성화
         */
        private boolean enableDmarc = true;

        /**
         * 스팸 필터링 활성화
         */
        private boolean enableSpamFilter = true;

        /**
         * 바이러스 스캔 활성화
         */
        private boolean enableVirusScanning = true;

        /**
         * 속도 제한 활성화
         */
        private boolean enableRateLimit = true;

        /**
         * IP 기반 접근 제어 활성화
         */
        private boolean enableIpFilter = true;

        /**
         * 수신자 검증 활성화
         */
        private boolean enableRecipientValidation = true;

        /**
         * 발송자 검증 활성화
         */
        private boolean enableSenderValidation = true;
    }

    /**
     * 유효한 포트인지 확인
     */
    public boolean isValidPort(int port) {
        return port > 0 && port <= 65535;
    }

    /**
     * SSL 사용 시 포트 반환
     */
    public int getEffectivePort() {
        if (ssl) {
            return sslPort;
        } else if (auth && starttls) {
            return submissionPort;
        } else {
            return port;
        }
    }

    /**
     * JavaMail Properties 생성
     */
    public java.util.Properties toJavaMailProperties() {
        java.util.Properties props = new java.util.Properties();
        
        // 기본 설정
        props.setProperty("mail.smtp.host", host);
        props.setProperty("mail.smtp.port", String.valueOf(getEffectivePort()));
        props.setProperty("mail.smtp.auth", String.valueOf(auth));
        
        // SSL/TLS 설정
        if (ssl) {
            props.setProperty("mail.smtp.ssl.enable", "true");
            props.setProperty("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.setProperty("mail.smtp.socketFactory.fallback", "false");
            props.setProperty("mail.smtp.socketFactory.port", String.valueOf(sslPort));
        }
        
        if (starttls) {
            props.setProperty("mail.smtp.starttls.enable", "true");
            props.setProperty("mail.smtp.starttls.required", "true");
        }
        
        // 타임아웃 설정
        props.setProperty("mail.smtp.connectiontimeout", String.valueOf(connectionTimeout));
        props.setProperty("mail.smtp.timeout", String.valueOf(readTimeout));
        props.setProperty("mail.smtp.writetimeout", String.valueOf(writeTimeout));
        
        // 인증 설정
        if (authMechanisms != null && authMechanisms.length > 0) {
            props.setProperty("mail.smtp.auth.mechanisms", String.join(" ", authMechanisms));
        }
        
        // 신뢰 설정
        if (trustAllCertificates) {
            props.setProperty("mail.smtp.ssl.trust", "*");
        } else if (trustedHosts != null && trustedHosts.length > 0) {
            props.setProperty("mail.smtp.ssl.trust", String.join(" ", trustedHosts));
        }
        
        // 디버그 설정
        props.setProperty("mail.debug", String.valueOf(debug));
        
        // SMTP 확장 설정
        props.setProperty("mail.smtp.ehlo", "true");
        props.setProperty("mail.smtp.8bitmime", "true");
        props.setProperty("mail.smtp.dsn.notify", "FAILURE,DELAY");
        props.setProperty("mail.smtp.dsn.ret", "HDRS");
        
        // 메시지 크기 제한
        props.setProperty("mail.smtp.mailextension", "SIZE " + maxMessageSize);
        
        // 연결 풀 설정
        props.setProperty("mail.smtp.connectionpool.size", "10");
        props.setProperty("mail.smtp.connectionpool.timeout", "300000");
        
        return props;
    }

    /**
     * 연결 문자열 생성
     */
    public String getConnectionString() {
        StringBuilder sb = new StringBuilder();
        
        if (ssl) {
            sb.append("smtps://");
        } else {
            sb.append("smtp://");
        }
        
        if (username != null && !username.isEmpty()) {
            sb.append(username);
            if (password != null && !password.isEmpty()) {
                sb.append(":").append("***");
            }
            sb.append("@");
        }
        
        sb.append(host);
        sb.append(":").append(getEffectivePort());
        
        return sb.toString();
    }

    /**
     * 설정 유효성 검사
     */
    public boolean isValid() {
        return host != null && !host.trim().isEmpty() &&
               isValidPort(port) &&
               isValidPort(submissionPort) &&
               isValidPort(sslPort) &&
               connectionTimeout > 0 &&
               readTimeout > 0 &&
               writeTimeout > 0 &&
               defaultDomain != null && !defaultDomain.trim().isEmpty() &&
               maxMessageSize > 0 &&
               maxAttachmentSize > 0 &&
               maxRecipients > 0 &&
               maxConnectionsPerIp > 0 &&
               maxEmailsPerHour > 0 &&
               maxEmailsPerDay > 0 &&
               queue.maxSize > 0 &&
               queue.workerThreads > 0 &&
               retry.maxAttempts >= 0;
    }

    /**
     * 설정 요약 정보 반환
     */
    public String getSummary() {
        return String.format("SMTP[%s:%d, SSL:%s, STARTTLS:%s, AUTH:%s, Domain:%s]", 
                           host, getEffectivePort(), ssl, starttls, auth, defaultDomain);
    }

    /**
     * 완전한 발송자 주소 반환
     */
    public String getCompleteFromAddress() {
        if (from == null || from.trim().isEmpty()) {
            return "noreply@" + defaultDomain;
        }
        return from;
    }

    /**
     * 완전한 시스템 관리자 주소 반환
     */
    public String getCompleteSystemAdminEmail() {
        if (systemAdminEmail == null || systemAdminEmail.trim().isEmpty()) {
            return "admin@" + defaultDomain;
        }
        return systemAdminEmail;
    }

    /**
     * 완전한 반송 처리 주소 반환
     */
    public String getCompleteBounceEmail() {
        if (bounceEmail == null || bounceEmail.trim().isEmpty()) {
            return "bounce@" + defaultDomain;
        }
        return bounceEmail;
    }
}