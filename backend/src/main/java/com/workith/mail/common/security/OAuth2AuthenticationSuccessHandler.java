package com.workith.mail.common.security;

import com.workith.mail.service.UserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserService userService;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {

        OAuth2User oauth2User = (OAuth2User) authentication.getPrincipal();
        Map<String, Object> attributes = oauth2User.getAttributes();

        try {
            // OAuth2 사용자 정보 추출
            String email = (String) attributes.get("email");
            String name = (String) attributes.get("name");
            String picture = (String) attributes.get("picture");

            // 데이터베이스에 사용자 저장/업데이트
            var user = userService.findOrCreateUserFromOAuth(email, name, picture);

            // JWT 토큰 생성
            String accessToken = jwtTokenProvider.generateTokenFromOAuth2(oauth2User);
            String refreshToken = jwtTokenProvider.generateRefreshToken(email);

            // 프론트엔드로 리다이렉트 (토큰을 쿼리 파라미터로 전달)
            String targetUrl = determineTargetUrl(accessToken, refreshToken);
            
            log.info("OAuth2 authentication successful for user: {} ({})", name, email);

            getRedirectStrategy().sendRedirect(request, response, targetUrl);

        } catch (Exception ex) {
            log.error("OAuth2 authentication success handling failed", ex);
            
            // 오류 발생 시 프론트엔드 에러 페이지로 리다이렉트
            String errorUrl = getFrontendUrl() + "/auth/error?message=" + ex.getMessage();
            getRedirectStrategy().sendRedirect(request, response, errorUrl);
        }
    }

    private String determineTargetUrl(String accessToken, String refreshToken) {
        return UriComponentsBuilder.fromUriString(getFrontendUrl() + "/auth/callback")
                .queryParam("token", accessToken)
                .queryParam("refreshToken", refreshToken)
                .build().toUriString();
    }

    private String getFrontendUrl() {
        // 허용된 도메인 중에서 적절한 프론트엔드 URL 선택
        String[] origins = allowedOrigins.split(",");
        
        // dev.workith.com이 포함되어 있으면 우선 사용
        for (String origin : origins) {
            if (origin.contains("dev.workith.com")) {
                return origin.trim();
            }
        }
        
        // 그 외에는 첫 번째 허용된 도메인 사용
        return origins.length > 0 ? origins[0].trim() : "http://localhost:3001";
    }
}