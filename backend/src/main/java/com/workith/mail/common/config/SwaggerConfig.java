package com.workith.mail.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger/OpenAPI 3.0 설정 클래스
 * 
 * 제공 기능:
 * - JWT Bearer 토큰 인증 설정
 * - OAuth2 Google 인증 설정
 * - API 문서 메타데이터 설정
 * - 서버 환경별 URL 설정
 * - 보안 스키마 설정
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
@Configuration
public class SwaggerConfig {

    @Value("${server.port:8082}")
    private String serverPort;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    /**
     * OpenAPI 3.0 설정 빈
     * JWT 인증 및 OAuth2 인증을 지원하는 API 문서를 생성합니다.
     * 
     * @return OpenAPI 설정 객체
     */
    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(createApiInfo())
                .servers(createServers())
                .components(createComponents())
                .security(createSecurityRequirements())
                .externalDocs(createExternalDocumentation());
    }

    /**
     * API 정보 생성
     * 
     * @return API 메타데이터 정보
     */
    private Info createApiInfo() {
        return new Info()
                .title("Workith Mail API")
                .description("""
                        # Workith Mail API 문서
                        
                        **Workith Mail**은 10,000명 사용자를 지원하는 기업용 메일 시스템입니다.
                        
                        ## 주요 기능
                        - 🔐 **Google OAuth2 인증**: 안전한 사용자 인증
                        - 📧 **메일 송수신**: 완전한 이메일 기능
                        - 📁 **메일함 관리**: 사용자 정의 폴더 지원
                        - 📎 **첨부파일**: MinIO 기반 파일 업로드/다운로드
                        - 🔍 **검색**: 빠른 메일 검색
                        - 🔔 **실시간 알림**: WebSocket 기반 알림
                        
                        ## 인증 방법
                        1. **JWT Bearer Token**: 대부분의 API 엔드포인트
                        2. **OAuth2 Google**: 초기 로그인 및 토큰 발급
                        
                        ## 버전 정보
                        - **Phase 1 MVP**: 기본 메일 기능
                        - **Java 17 + Spring Boot 3.1**
                        - **PostgreSQL + Redis + MinIO**
                        """)
                .version("v1.0.0-alpha")
                .contact(new Contact()
                        .name("Workith Mail Development Team")
                        .email("dev@workith.com")
                        .url("https://workith.com"))
                .license(new License()
                        .name("MIT License")
                        .url("https://opensource.org/licenses/MIT"));
    }

    /**
     * 서버 환경 설정
     * 개발/운영 환경에 따른 서버 URL 설정
     * 
     * @return 서버 목록
     */
    private List<Server> createServers() {
        Server localServer = new Server()
                .url("http://localhost:" + serverPort)
                .description("로컬 개발 서버 (개발용)");

        Server devServer = new Server()
                .url("https://dev-api.workith.com")
                .description("개발 환경 서버");

        Server prodServer = new Server()
                .url("https://api.workith.com")
                .description("운영 환경 서버");

        // 활성 프로필에 따라 서버 목록 반환
        if ("prod".equals(activeProfile)) {
            return List.of(prodServer, devServer);
        } else {
            return List.of(localServer, devServer);
        }
    }

    /**
     * 보안 컴포넌트 설정
     * JWT Bearer Token과 OAuth2 인증 스키마를 정의합니다.
     * 
     * @return Components 객체
     */
    private Components createComponents() {
        return new Components()
                // JWT Bearer Token 인증 스키마
                .addSecuritySchemes("bearerAuth", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("JWT Bearer Token을 Authorization 헤더에 포함하세요.\n" +
                                "형식: `Bearer <your-jwt-token>`\n\n" +
                                "토큰은 `/auth/mock-login` 또는 Google OAuth2 인증을 통해 획득할 수 있습니다."))
                
                // OAuth2 Google 인증 스키마 (참고용)
                .addSecuritySchemes("oauth2", new SecurityScheme()
                        .type(SecurityScheme.Type.OAUTH2)
                        .description("Google OAuth2 인증을 통한 로그인")
                        .flows(new OAuthFlows()
                                .authorizationCode(new OAuthFlow()
                                        .authorizationUrl("/oauth2/authorization/google")
                                        .tokenUrl("https://oauth2.googleapis.com/token")
                                        .scopes(new io.swagger.v3.oas.models.security.Scopes()
                                                .addString("email", "이메일 주소 읽기")
                                                .addString("profile", "기본 프로필 정보 읽기")))));
    }

    /**
     * 보안 요구사항 설정
     * 기본적으로 JWT Bearer Token 인증을 요구합니다.
     * 
     * @return 보안 요구사항 목록
     */
    private List<SecurityRequirement> createSecurityRequirements() {
        return List.of(
                new SecurityRequirement().addList("bearerAuth")
        );
    }

    /**
     * 외부 문서 링크 설정
     * 
     * @return 외부 문서 정보
     */
    private ExternalDocumentation createExternalDocumentation() {
        return new ExternalDocumentation()
                .description("Workith Mail 프로젝트 문서")
                .url("https://github.com/workith/workith-mail/docs");
    }
}