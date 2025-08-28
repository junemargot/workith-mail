package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 개발 환경용 테스트 컨트롤러
 * 프로덕션에서는 로드되지 않음 (@Profile("dev")로 제한)
 * JWT 토큰 생성 및 검증 테스트용
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/dev")
@RequiredArgsConstructor
@Profile({"dev", "smtp"})
public class DevTestController {

    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/generate-token")
    public ResponseEntity<ApiResponse<String>> generateToken(
            @RequestParam(defaultValue = "test@example.com") String email,
            @RequestParam(defaultValue = "Test User") String name) {
        
        log.info("Generating test JWT token for email: {}, name: {}", email, name);
        
        try {
            String token = jwtTokenProvider.generateMockToken(email, name);
            log.info("Successfully generated token (first 20 chars): {}", 
                token.length() > 20 ? token.substring(0, 20) + "..." : token);
            
            return ResponseEntity.ok(ApiResponse.success("Token generated successfully", token));
        } catch (Exception e) {
            log.error("Failed to generate token", e);
            return ResponseEntity.internalServerError()
                .body(ApiResponse.error("Failed to generate token: " + e.getMessage()));
        }
    }

    @GetMapping("/validate-token")
    public ResponseEntity<ApiResponse<Boolean>> validateToken(@RequestParam String token) {
        log.info("Validating token (first 20 chars): {}", 
            token.length() > 20 ? token.substring(0, 20) + "..." : token);
        
        try {
            boolean isValid = jwtTokenProvider.validateToken(token);
            if (isValid) {
                String email = jwtTokenProvider.getEmailFromToken(token);
                String name = jwtTokenProvider.getNameFromToken(token);
                log.info("Token is valid for email: {}, name: {}", email, name);
            } else {
                log.warn("Token validation failed");
            }
            
            return ResponseEntity.ok(ApiResponse.success("Token validation result", isValid));
        } catch (Exception e) {
            log.error("Token validation error", e);
            return ResponseEntity.ok(ApiResponse.success("Token validation failed", false));
        }
    }
}