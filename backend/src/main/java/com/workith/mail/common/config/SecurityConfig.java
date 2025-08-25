package com.workith.mail.common.config;

import com.workith.mail.common.security.JwtAuthenticationFilter;
import com.workith.mail.common.security.OAuth2AuthenticationFailureHandler;
import com.workith.mail.common.security.OAuth2AuthenticationSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
//import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextPersistenceFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
//@EnableMethodSecurity // 메서드 보안 활성화 (특정 메서드에 대한 보안 설정 가능)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final OAuth2AuthenticationSuccessHandler oAuth2AuthenticationSuccessHandler;
    private final OAuth2AuthenticationFailureHandler oAuth2AuthenticationFailureHandler;

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${app.cors.allowed-methods}")
    private String allowedMethods;

    @Value("${app.cors.allowed-headers}")
    private String allowedHeaders;

    @Value("${app.cors.allow-credentials}")
    private boolean allowCredentials;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authorize -> authorize
                // 기본 공개 엔드포인트 (헬스체크, 액추에이터)
                .requestMatchers("/", "/health", "/actuator/**").permitAll()
                // 인증 관련 엔드포인트 (OAuth2, JWT 인증)
                .requestMatchers("/auth/**", "/oauth2/**").permitAll()
                .requestMatchers("/api/v1/auth/**").permitAll() 
                .requestMatchers("/api/v1/oauth2/**").permitAll()  // API 경로의 OAuth2 추가
                // Swagger UI 및 OpenAPI 문서 접근 허용
                .requestMatchers("/swagger-ui.html").permitAll()           // Swagger UI 메인 페이지
                .requestMatchers("/swagger-ui/**").permitAll()             // Swagger UI 정적 리소스
                .requestMatchers("/api-docs").permitAll()                  // OpenAPI 문서 루트
                .requestMatchers("/api-docs/**").permitAll()               // OpenAPI 문서 하위 경로
                .requestMatchers("/v3/api-docs/**").permitAll()            // OpenAPI 3.0 문서
                .requestMatchers("/swagger-resources/**").permitAll()      // Swagger 리소스
                .requestMatchers("/webjars/**").permitAll()                // WebJars 정적 리소스
                // 개발 및 테스트용 엔드포인트
                .requestMatchers("/test/**", "/api/v1/test/**").permitAll() 
                .requestMatchers("/dev/**", "/api/v1/dev/**").permitAll()   
                // i18n 테스트 엔드포인트
                .requestMatchers("/api/v1/i18n-test/**").permitAll()
                // 웹소켓 엔드포인트
                .requestMatchers("/ws/**").permitAll()                     
                // 나머지 모든 엔드포인트는 인증 필요
                .anyRequest().authenticated()
            )
            // OAuth2 로그인 설정 추가 (Spring Security 기본값 사용)
            .oauth2Login(oauth2 -> oauth2
                .successHandler(oAuth2AuthenticationSuccessHandler)
                .failureHandler(oAuth2AuthenticationFailureHandler)
            )
            // JWT 필터를 먼저 추가하여 JWT 인증을 우선 처리
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
            // 인증 실패 시 401 반환 (리다이렉트 방지)
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}");
                })
            );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        configuration.setAllowedOrigins(Arrays.asList(allowedOrigins.split(",")));
        configuration.setAllowedMethods(Arrays.asList(allowedMethods.split(",")));
        configuration.setAllowedHeaders(List.of(allowedHeaders));
        configuration.setAllowCredentials(allowCredentials);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        
        return source;
    }
}