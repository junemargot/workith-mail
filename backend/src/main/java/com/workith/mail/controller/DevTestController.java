package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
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
        
        log.info(I18nUtils.getMessage("log.dev.generateToken", new Object[]{email, name}, null));
        
        try {
            String token = jwtTokenProvider.generateMockToken(email, name);
            log.info(I18nUtils.getMessage("log.dev.tokenGenerated", new Object[]{token.length() > 20 ? token.substring(0, 20) + "..." : token}, null));
            
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.test.tokenGenerated"), token));
        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.dev.generateTokenFailed"), e);
            return ResponseEntity.internalServerError()
                .body(ApiResponse.error(I18nUtils.getMessage("controller.test.tokenGenerationFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @GetMapping("/validate-token")
    public ResponseEntity<ApiResponse<Boolean>> validateToken(@RequestParam String token) {
        log.info(I18nUtils.getMessage("log.dev.validateToken", new Object[]{token.length() > 20 ? token.substring(0, 20) + "..." : token}, null));
        
        try {
            boolean isValid = jwtTokenProvider.validateToken(token);
            if (isValid) {
                String email = jwtTokenProvider.getEmailFromToken(token);
                String name = jwtTokenProvider.getNameFromToken(token);
                log.info(I18nUtils.getMessage("log.dev.tokenValid", new Object[]{email, name}, null));
            } else {
                log.warn(I18nUtils.getMessage("log.dev.tokenValidationFailed"));
            }
            
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.test.tokenValidationResult"), isValid));
        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.dev.tokenValidationError"), e);
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.test.tokenValidationFailed"), false));
        }
    }
}