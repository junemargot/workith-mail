package com.workith.mail.mailserver.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.*;

/**
 * IMAP 서버 연결 설정 프로퍼티
 * application.yml에서 mail.imap 설정을 바인딩
 * 
 * @author Workith Mail Team
 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "mail.imap")
public class ImapProperties {

    /**
     * IMAP 서버 호스트
     */
    @NotBlank(message = "IMAP 서버 호스트는 필수입니다")
    private String host = "localhost";

    /**
     * IMAP 서버 포트
     */
    @Min(value = 1, message = "IMAP 포트는 1 이상이어야 합니다")
    @Max(value = 65535, message = "IMAP 포트는 65535 이하여야 합니다")
    private int port = 143;

    /**
     * IMAPS 서버 포트 (SSL)
     */
    @Min(value = 1, message = "IMAPS 포트는 1 이상이어야 합니다")
    @Max(value = 65535, message = "IMAPS 포트는 65535 이하여야 합니다")
    private int sslPort = 993;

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
     * 연결 풀 설정
     */
    private Pool pool = new Pool();

    /**
     * IDLE 설정
     */
    private Idle idle = new Idle();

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
     * 지원하는 인증 메커니즘
     */
    private String[] authMechanisms = {"LOGIN", "PLAIN", "CRAM-MD5"};

    /**
     * 기본 메일박스 (폴더)
     */
    private String defaultMailbox = "INBOX";

    /**
     * 메일 페치 시 배치 크기
     */
    @Min(value = 1, message = "배치 크기는 1 이상이어야 합니다")
    @Max(value = 1000, message = "배치 크기는 1000 이하여야 합니다")
    private int fetchBatchSize = 50;

    /**
     * 메일 미리 보기 크기 (바이트)
     */
    @Min(value = 0, message = "미리 보기 크기는 0 이상이어야 합니다")
    private int previewSize = 1024;

    /**
     * 최대 메일 크기 제한 (바이트)
     */
    @Min(value = 1024, message = "최대 메일 크기는 최소 1KB 이상이어야 합니다")
    private long maxMessageSize = 26214400L; // 25MB

    /**
     * 최대 첨부파일 크기 (바이트)
     */
    @Min(value = 1024, message = "최대 첨부파일 크기는 최소 1KB 이상이어야 합니다")
    private long maxAttachmentSize = 10485760L; // 10MB

    /**
     * 자동 확장 가능한 첨부파일 확장자
     */
    private String[] autoExpandableAttachments = {".txt", ".html", ".xml", ".json"};

    /**
     * 위험한 첨부파일 확장자
     */
    private String[] dangerousAttachments = {".exe", ".bat", ".cmd", ".scr", ".pif", ".com", ".vbs", ".js"};

    /**
     * 연결 풀 설정
     */
    @Data
    public static class Pool {
        /**
         * 최대 연결 수
         */
        @Min(value = 1, message = "최대 연결 수는 1 이상이어야 합니다")
        private int maxConnections = 10;

        /**
         * 최소 유지 연결 수
         */
        @Min(value = 0, message = "최소 연결 수는 0 이상이어야 합니다")
        private int minConnections = 2;

        /**
         * 연결 유지 시간 (밀리초)
         */
        @Min(value = 1000, message = "연결 유지 시간은 최소 1초 이상이어야 합니다")
        private long keepAliveTime = 300000L; // 5분

        /**
         * 유휴 연결 정리 간격 (밀리초)
         */
        @Min(value = 1000, message = "정리 간격은 최소 1초 이상이어야 합니다")
        private long cleanupInterval = 60000L; // 1분

        /**
         * 연결 검증 주기 (밀리초)
         */
        @Min(value = 1000, message = "검증 주기는 최소 1초 이상이어야 합니다")
        private long validateInterval = 120000L; // 2분
    }

    /**
     * IDLE 설정
     */
    @Data
    public static class Idle {
        /**
         * IDLE 기능 사용 여부
         */
        private boolean enabled = true;

        /**
         * IDLE 타임아웃 (밀리초)
         */
        @Min(value = 30000, message = "IDLE 타임아웃은 최소 30초 이상이어야 합니다")
        private long timeout = 1740000L; // 29분

        /**
         * IDLE 재시도 간격 (밀리초)
         */
        @Min(value = 1000, message = "재시도 간격은 최소 1초 이상이어야 합니다")
        private long retryInterval = 5000L;

        /**
         * 최대 재시도 횟수
         */
        @Min(value = 0, message = "최대 재시도 횟수는 0 이상이어야 합니다")
        private int maxRetries = 3;

        /**
         * 하트비트 간격 (밀리초)
         */
        @Min(value = 30000, message = "하트비트 간격은 최소 30초 이상이어야 합니다")
        private long heartbeatInterval = 600000L; // 10분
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
        return ssl ? sslPort : port;
    }

    /**
     * 연결 프로퍼티 맵 생성
     */
    public java.util.Properties toJavaMailProperties() {
        java.util.Properties props = new java.util.Properties();
        
        // 기본 설정
        props.setProperty("mail.imap.host", host);
        props.setProperty("mail.imap.port", String.valueOf(getEffectivePort()));
        
        // SSL/TLS 설정
        if (ssl) {
            props.setProperty("mail.imap.ssl.enable", "true");
            props.setProperty("mail.imap.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            props.setProperty("mail.imap.socketFactory.fallback", "false");
            props.setProperty("mail.imap.socketFactory.port", String.valueOf(sslPort));
        }
        
        if (starttls) {
            props.setProperty("mail.imap.starttls.enable", "true");
            props.setProperty("mail.imap.starttls.required", "true");
        }
        
        // 타임아웃 설정
        props.setProperty("mail.imap.connectiontimeout", String.valueOf(connectionTimeout));
        props.setProperty("mail.imap.timeout", String.valueOf(readTimeout));
        props.setProperty("mail.imap.writetimeout", String.valueOf(writeTimeout));
        
        // 인증 설정
        if (authMechanisms != null && authMechanisms.length > 0) {
            props.setProperty("mail.imap.auth.mechanisms", String.join(" ", authMechanisms));
        }
        
        // 신뢰 설정
        if (trustAllCertificates) {
            props.setProperty("mail.imap.ssl.trust", "*");
        } else if (trustedHosts != null && trustedHosts.length > 0) {
            props.setProperty("mail.imap.ssl.trust", String.join(" ", trustedHosts));
        }
        
        // 디버그 설정
        props.setProperty("mail.debug", String.valueOf(debug));
        
        // 연결 풀 설정
        props.setProperty("mail.imap.connectionpoolsize", String.valueOf(pool.maxConnections));
        props.setProperty("mail.imap.connectionpooltimeout", String.valueOf(pool.keepAliveTime));
        
        // 기타 최적화 설정
        props.setProperty("mail.imap.fetchsize", String.valueOf(fetchBatchSize * 1024));
        props.setProperty("mail.imap.partialfetch", "false");
        props.setProperty("mail.imap.peek", "true");
        
        return props;
    }

    /**
     * 연결 문자열 생성
     */
    public String getConnectionString() {
        StringBuilder sb = new StringBuilder();
        
        if (ssl) {
            sb.append("imaps://");
        } else {
            sb.append("imap://");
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
               isValidPort(sslPort) &&
               connectionTimeout > 0 &&
               readTimeout > 0 &&
               writeTimeout > 0 &&
               pool.maxConnections > 0 &&
               pool.minConnections >= 0 &&
               pool.minConnections <= pool.maxConnections;
    }

    /**
     * 설정 요약 정보 반환
     */
    public String getSummary() {
        return String.format("IMAP[%s:%d, SSL:%s, STARTTLS:%s, Pool:%d-%d]", 
                           host, getEffectivePort(), ssl, starttls, 
                           pool.minConnections, pool.maxConnections);
    }
}