package com.workith.mail.dto;

import com.workith.mail.domain.enums.UserRole;
import com.workith.mail.domain.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

public class AuthDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "사용자 정보 응답")
    public static class UserResponse {
        
        @Schema(description = "사용자 ID")
        private UUID id;
        
        @Schema(description = "이메일 주소")
        private String email;
        
        @Schema(description = "사용자 이름")
        private String name;
        
        @Schema(description = "프로필 이미지 URL")
        private String profileImageUrl;
        
        @Schema(description = "사용자 권한")
        private UserRole role;
        
        @Schema(description = "사용자 상태")
        private UserStatus status;
        
        @Schema(description = "마지막 로그인 시간")
        private LocalDateTime lastLoginAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "JWT 토큰 응답")
    public static class TokenResponse {
        
        @Schema(description = "액세스 토큰")
        private String accessToken;
        
        @Schema(description = "리프레시 토큰")
        private String refreshToken;
        
        @Schema(description = "토큰 만료 시간 (초)")
        private long expiresIn;
        
        @Schema(description = "토큰 타입", example = "Bearer")
        @Builder.Default
        private String tokenType = "Bearer";
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "토큰 갱신 요청")
    public static class RefreshTokenRequest {
        
        @Schema(description = "리프레시 토큰", required = true)
        private String refreshToken;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "개발용 모의 로그인 요청")
    public static class MockLoginRequest {
        
        @Schema(description = "이메일 주소", example = "test@workith.com", required = true)
        private String email;
        
        @Schema(description = "사용자 이름", example = "테스트 사용자", required = true)
        private String name;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "로그인 상태 정보")
    public static class AuthStatus {
        
        @Schema(description = "인증 여부")
        private boolean authenticated;
        
        @Schema(description = "사용자 정보")
        private UserResponse user;
        
        @Schema(description = "토큰 만료까지 남은 시간 (초)")
        private long expiresIn;
    }
}