package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.common.security.JwtTokenProvider;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import com.workith.mail.dto.AuthDto;
import com.workith.mail.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(
    name = "Authentication", 
    description = """
            **사용자 인증 관리 API**
            
            이 API는 Workith Mail 시스템의 사용자 인증과 관련된 모든 기능을 제공합니다.
            
            ### 주요 기능
            - 🔐 **JWT 토큰 기반 인증**
            - 🔄 **토큰 갱신 (Refresh Token)**
            - 👤 **사용자 정보 조회**
            - 🚪 **로그아웃 처리**
            - 🧪 **개발용 모의 로그인**
            
            ### 인증 흐름
            1. Google OAuth2를 통한 초기 로그인
            2. JWT Access Token + Refresh Token 발급
            3. API 요청 시 Authorization 헤더에 Bearer 토큰 포함
            4. 토큰 만료 시 Refresh Token으로 갱신
            """
)
public class AuthController {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserService userService;

    @GetMapping("/me")
    @Operation(
        summary = "현재 사용자 정보 조회",
        description = """
                JWT 토큰으로 인증된 현재 사용자의 정보를 조회합니다.
                
                **인증 필수**: Bearer Token이 Authorization 헤더에 포함되어야 합니다.
                """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "사용자 정보 조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = AuthDto.UserResponse.class),
                examples = @ExampleObject(
                    name = "사용자 정보 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("api.success.general"),
                              "data": {
                                "id": "550e8400-e29b-41d4-a716-446655440000",
                                "email": "user@workith.com",
                                "name": "홍길동",
                                "profileImageUrl": "https://lh3.googleusercontent.com/...",
                                "role": "USER",
                                "status": "ACTIVE",
                                "lastLoginAt": null
                              }
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "인증 실패 - 유효하지 않은 토큰",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.auth.unauthorized"),
                              "data": null
                            }
                            """
                )
            )
        )
    })
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AuthDto.UserResponse>> getCurrentUser(
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        AuthDto.UserResponse userResponse = AuthDto.UserResponse.builder()
                .id(principal.getUserId())
                .email(principal.getEmail())
                .name(principal.getDisplayName())
                .profileImageUrl(principal.getPicture())
                .role(principal.getRole())
                .status(principal.getStatus())
                .lastLoginAt(null) // TODO: 필요시 lastLoginAt 추가
                .build();

        return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(userResponse));
    }

    @PostMapping("/refresh")
    @Operation(summary = "토큰 갱신", description = "리프레시 토큰을 사용하여 새로운 액세스 토큰을 발급받습니다")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AuthDto.TokenResponse>> refreshToken(
            @RequestBody AuthDto.RefreshTokenRequest request) {
        
        try {
            String refreshToken = request.getRefreshToken();
            
            if (!StringUtils.hasText(refreshToken) || !jwtTokenProvider.validateToken(refreshToken)) {
                return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.invalidRefreshToken")));
            }

            String tokenType = jwtTokenProvider.getTokenType(refreshToken);
            if (!"refresh".equals(tokenType)) {
                return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.notRefreshToken")));
            }

            String email = jwtTokenProvider.getEmailFromToken(refreshToken);
            var user = userService.findByEmail(email);
            
            if (user.isEmpty()) {
                return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.userNotFound")));
            }

            // 새로운 액세스 토큰 생성
            String newAccessToken = jwtTokenProvider.generateToken(
                user.get().getEmail(), 
                user.get().getName(), 
                user.get().getProfileImageUrl(),
                86400000L // 24시간
            );

            AuthDto.TokenResponse tokenResponse = AuthDto.TokenResponse.builder()
                    .accessToken(newAccessToken)
                    .refreshToken(refreshToken) // 기존 리프레시 토큰 유지
                    .expiresIn(86400) // 24시간 (초)
                    .build();

            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(tokenResponse));

        } catch (Exception ex) {
            log.error(I18nUtils.getMessage("log.auth.tokenRefreshFailed"), ex);
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.tokenRefreshFailed")));
        }
    }

    @PostMapping("/logout")
    @Operation(summary = "로그아웃", description = "현재 사용자를 로그아웃 처리합니다")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> logout(
            HttpServletRequest request, 
            HttpServletResponse response,
            Authentication authentication) {
        
        if (authentication != null) {
            new SecurityContextLogoutHandler().logout(request, response, authentication);
            log.info(I18nUtils.getMessage("log.auth.userLoggedOut"));
        }

        return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(null));
    }

    @GetMapping("/success")
    @Operation(summary = "OAuth2 인증 성공", description = "OAuth2 인증 성공 후 호출되는 엔드포인트")
    public ResponseEntity<String> authSuccess() {
        return ResponseEntity.ok("Authentication successful! Please close this window.");
    }

    @GetMapping("/failure")
    @Operation(summary = "OAuth2 인증 실패", description = "OAuth2 인증 실패 시 호출되는 엔드포인트")
    public ResponseEntity<String> authFailure(@RequestParam(required = false) String error) {
        return ResponseEntity.ok("Authentication failed: " + (error != null ? error : "Unknown error"));
    }

    @PostMapping("/mock-login")
    @Operation(
        summary = "개발용 모의 로그인",
        description = """
                **개발 환경 전용** - Google OAuth2 없이 JWT 토큰을 발급받을 수 있는 모의 로그인 기능입니다.
                
                ### 사용 목적
                - 프론트엔드 개발 시 빠른 테스트
                - API 테스트 시 간편한 인증
                - Google OAuth2 설정 없이 개발 가능
                
                ### 주의사항
                - **운영 환경에서는 비활성화됩니다**
                - 실제 Google 계정 검증 없이 토큰 발급
                - 테스트 목적으로만 사용해주세요
                """,
        security = {} // 인증 불필요
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "모의 로그인 성공 - JWT 토큰 발급",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = AuthDto.TokenResponse.class),
                examples = @ExampleObject(
                    name = "토큰 발급 성공 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("api.success.general"),
                              "data": {
                                "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                                "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
                                "expiresIn": 86400
                              }
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 - 필수 정보 누락",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.auth.mockLoginFailed", new Object[]{"이메일은 필수입니다"}, null),
                              "data": null
                            }
                            """
                )
            )
        )
    })
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AuthDto.TokenResponse>> mockLogin(
            @Parameter(
                description = "모의 로그인 정보",
                required = true,
                schema = @Schema(implementation = AuthDto.MockLoginRequest.class),
                examples = @ExampleObject(
                    name = "모의 로그인 요청 예시",
                    value = """
                            {
                              "email": "test@workith.com",
                              "name": "테스트 사용자"
                            }
                            """
                )
            ) @RequestBody AuthDto.MockLoginRequest request) {
        
        try {
            // 모의 사용자 생성 또는 조회
            var user = userService.findOrCreateUserFromOAuth(
                request.getEmail(), 
                request.getName(), 
                "https://via.placeholder.com/150"
            );

            // JWT 토큰 생성
            String accessToken = jwtTokenProvider.generateMockToken(request.getEmail(), request.getName());
            String refreshToken = jwtTokenProvider.generateRefreshToken(request.getEmail());

            AuthDto.TokenResponse tokenResponse = AuthDto.TokenResponse.builder()
                    .accessToken(accessToken)
                    .refreshToken(refreshToken)
                    .expiresIn(86400) // 24시간
                    .build();

            log.info(I18nUtils.getMessage("log.auth.mockLoginSuccess", new Object[]{request.getName(), request.getEmail()}, null));
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(tokenResponse));

        } catch (Exception ex) {
            log.error(I18nUtils.getMessage("log.auth.mockLoginFailed"), ex);
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.mockLoginFailed", new Object[]{ex.getMessage()}, null)));
        }
    }
}