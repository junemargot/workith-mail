package com.workith.mail.mailserver.filter.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Content Filter 요청 DTO
 * 
 * Postfix에서 메일 필터링을 요청할 때 사용되는 데이터 구조입니다.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Content Filter 요청")
public class FilterRequest {

    @Schema(description = "Postfix 큐 ID", example = "3D2F320001")
    @NotBlank(message = "큐 ID는 필수입니다")
    private String queueId;

    @Schema(description = "발신자 이메일 주소", example = "sender@example.com")
    @NotBlank(message = "발신자 주소는 필수입니다")
    private String sender;

    @Schema(description = "수신자 이메일 주소 목록")
    @NotNull(message = "수신자 목록은 필수입니다")
    private List<String> recipients;

    @Schema(description = "메일 원문 (RFC 2822 형식)", example = "Return-Path: <sender@example.com>\n...")
    @NotBlank(message = "메일 원문은 필수입니다")
    private String rawMessage;

    @Schema(description = "메일 크기 (바이트)", example = "2048")
    @NotNull(message = "메일 크기는 필수입니다")
    private Long messageSize;

    @Schema(description = "수신 시간")
    @Builder.Default
    private LocalDateTime receivedAt = LocalDateTime.now();

    @Schema(description = "클라이언트 IP 주소", example = "192.168.1.100")
    private String clientIp;

    @Schema(description = "클라이언트 호스트명", example = "mail.example.com")
    private String clientHost;

    @Schema(description = "SASL 사용자명 (인증된 경우)")
    private String saslUsername;

    @Schema(description = "HELO/EHLO 호스트명", example = "smtp.example.com")
    private String heloHost;

    @Schema(description = "Postfix 환경 변수 (추가 정보)")
    private Map<String, String> postfixEnvironment;

    @Schema(description = "암호화 정보 (TLS/SSL)")
    private EncryptionInfo encryptionInfo;

    /**
     * 암호화 연결 정보
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EncryptionInfo {
        
        @Schema(description = "TLS/SSL 사용 여부")
        private boolean tlsEnabled;

        @Schema(description = "TLS 버전", example = "TLSv1.3")
        private String tlsVersion;

        @Schema(description = "사용된 암호화 알고리즘", example = "AES256-GCM-SHA384")
        private String cipher;

        @Schema(description = "인증서 검증 여부")
        private boolean certificateVerified;
    }

    /**
     * 메일 우선순위 반환
     */
    public int getPriority() {
        // SASL 인증된 메일은 우선순위 높음
        if (saslUsername != null && !saslUsername.isEmpty()) {
            return 1;
        }
        // 일반 메일
        return 2;
    }

    /**
     * 인증된 메일인지 확인
     */
    public boolean isAuthenticated() {
        return saslUsername != null && !saslUsername.isEmpty();
    }

    /**
     * 암호화된 연결인지 확인
     */
    public boolean isEncrypted() {
        return encryptionInfo != null && encryptionInfo.isTlsEnabled();
    }
}