package com.workith.mail.common.security;

import com.workith.mail.service.UserService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final UserService userService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        try {
            String jwt = getJwtFromRequest(request);
            log.info("Processing request to {} with JWT present: {}", request.getRequestURI(), jwt != null);

            if (StringUtils.hasText(jwt)) {
                log.info("JWT token found, validating...");
                log.debug("JWT token (first 20 chars): {}", jwt.length() > 20 ? jwt.substring(0, 20) + "..." : jwt);
                if (jwtTokenProvider.validateToken(jwt)) {
                    String email = jwtTokenProvider.getEmailFromToken(jwt);
                    Claims claims = jwtTokenProvider.getAllClaimsFromToken(jwt);
                    
                    // JWT에서 사용자 정보 추출
                    String name = (String) claims.get("name");
                    String picture = (String) claims.get("picture");
                    log.info("JWT validated for user: {}", email);

                    // 데이터베이스에서 사용자 조회 또는 생성
                    var user = userService.findOrCreateUserFromOAuth(email, name, picture);

                    // OAuth2UserPrincipal 생성
                    OAuth2UserPrincipal userPrincipal = new OAuth2UserPrincipal(user, claims);
                    
                    // JWT 기반 인증 토큰 생성 - OAuth2UserPrincipal을 직접 principal로 설정
                    UsernamePasswordAuthenticationToken authentication = 
                        new UsernamePasswordAuthenticationToken(userPrincipal, null, userPrincipal.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                    
                    // 인증 설정 확인을 위한 상세 로깅
                    Authentication contextAuth = SecurityContextHolder.getContext().getAuthentication();
                    log.info("JWT authentication successful for user: {}. Authentication in context: {}. Principal type: {}", 
                        email, contextAuth != null, contextAuth != null ? contextAuth.getPrincipal().getClass().getSimpleName() : "null");
                    
                    if (contextAuth != null && contextAuth.getPrincipal() instanceof OAuth2UserPrincipal) {
                        OAuth2UserPrincipal principal = (OAuth2UserPrincipal) contextAuth.getPrincipal();
                        log.info("Principal details: email={}, userId={}, authorities={}", 
                            principal.getEmail(), principal.getUserId(), principal.getAuthorities());
                    }
                    
                    log.info("Request URI: {} will proceed to controller", request.getRequestURI());
                } else {
                    log.warn("JWT validation failed");
                }
            } else {
                log.debug("No JWT token found in request");
            }
        } catch (Exception ex) {
            log.error("Could not set user authentication in security context", ex);
        }

        filterChain.doFilter(request, response);
    }

    /**
     * HTTP 요청에서 JWT 토큰 추출
     * Bearer 토큰 형식: "Authorization: Bearer <token>"
     */
    private String getJwtFromRequest(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        
        return null;
    }

    /**
     * 정적 리소스나 공개 엔드포인트는 JWT 검증 생략
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        String path = request.getRequestURI();
        
        // /auth/me는 JWT 인증이 필요하므로 필터 적용
        if (path.equals("/api/v1/auth/me")) {
            return false;
        }
        
        return path.startsWith("/actuator/") ||
               path.startsWith("/swagger-ui/") ||
               path.startsWith("/v3/api-docs/") ||
               path.startsWith("/api/v1/auth/") ||  // /api/v1/auth/* 경로 (단, /auth/me 제외)
               path.startsWith("/api/v1/dev/") ||   // /api/v1/dev/* 경로 추가 (개발용)
               path.startsWith("/auth/") ||
               path.startsWith("/oauth2/") ||
               path.equals("/health") ||
               path.equals("/");
    }
}