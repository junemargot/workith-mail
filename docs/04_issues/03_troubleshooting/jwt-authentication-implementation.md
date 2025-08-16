# JWT 인증 시스템 트러블슈팅 가이드

## 개요

Workith Mail 시스템의 JWT 기반 인증 시스템 구현 중 발생한 문제들과 해결 과정을 상세히 문서화합니다.

**마지막 업데이트**: 2025-08-15  
**작성자**: Workith Mail 개발팀

## 1. 시스템 아키텍처

### 1.1 인증 흐름

```
1. 사용자 로그인 (Mock Login 또는 Google OAuth2)
   ↓
2. 백엔드에서 JWT 토큰 생성
   ↓
3. 프론트엔드에 토큰 전달
   ↓
4. 프론트엔드에서 localStorage에 토큰 저장
   ↓
5. 이후 모든 API 요청시 Authorization 헤더에 토큰 포함
   ↓
6. 백엔드 JWT 필터에서 토큰 검증 및 인증 처리
```

### 1.2 주요 컴포넌트

#### 백엔드 (Spring Boot)

- **JwtTokenProvider**: JWT 토큰 생성 및 검증
- **JwtAuthenticationFilter**: 요청마다 JWT 토큰 검증
- **OAuth2UserPrincipal**: 인증된 사용자 정보 캡슐화
- **SecurityConfig**: Spring Security 설정
- **AuthController**: 인증 관련 API 엔드포인트

#### 프론트엔드 (React)

- **authStore**: Zustand 기반 인증 상태 관리
- **api.ts**: Axios 인터셉터로 토큰 자동 첨부
- **LoginPage**: 로그인 UI 및 로직

## 2. 발생한 문제들과 해결 방법

### 2.1 문제: 401 Unauthorized 에러 (모든 보호된 엔드포인트)

#### 증상

- `/api/v1/auth/*` 엔드포인트만 정상 작동
- 다른 모든 API 엔드포인트에서 401 에러 발생
- JWT 토큰은 정상적으로 전송되고 있음 (hasToken: true)
- JWT 검증은 성공하지만 컨트롤러에서 인증 정보를 받지 못함

#### 원인 분석

1. **JWT 필터 경로 제외 문제**: shouldNotFilter 메서드가 `/api/v1/auth/` 경로를 제외하지 않음
2. **토큰 만료**: 기존 토큰이 2024년 12월에 생성되어 만료됨
3. **Principal 설정 오류**: OAuth2UserPrincipal이 제대로 설정되지 않음
4. **컨트롤러 인증 방식 불일치**: @AuthenticationPrincipal 사용 시 타입 불일치

#### 해결 방법

**1. JwtAuthenticationFilter 수정**

```java
// /api/v1/auth/* 경로를 JWT 필터 제외 목록에 추가
@Override
protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();

    return path.startsWith("/actuator/") ||
           path.startsWith("/swagger-ui/") ||
           path.startsWith("/v3/api-docs/") ||
           path.startsWith("/api/v1/auth/") ||  // 추가
           path.startsWith("/auth/") ||
           path.startsWith("/oauth2/") ||
           path.equals("/health") ||
           path.equals("/");
}
```

**2. OAuth2UserPrincipal을 Principal로 직접 설정**

```java
// JwtAuthenticationFilter.java
UserDetails userPrincipal = new OAuth2UserPrincipal(user, claims);
UsernamePasswordAuthenticationToken authentication =
    new UsernamePasswordAuthenticationToken(
        userPrincipal,  // principal로 OAuth2UserPrincipal 설정
        null,
        userPrincipal.getAuthorities()
    );
authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
SecurityContextHolder.getContext().setAuthentication(authentication);

// 상세한 로깅 추가
log.info("JWT authentication successful for user: {}. Authentication in context: {}. Principal type: {}", 
    email, 
    SecurityContextHolder.getContext().getAuthentication() != null,
    userPrincipal.getClass().getSimpleName());
```

**3. 컨트롤러에서 @AuthenticationPrincipal 사용 통일**

```java
// 기존 (수동으로 SecurityContext 확인)
Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
if (authentication == null || !authentication.isAuthenticated()) {
    return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
}

// 개선 (Spring의 @AuthenticationPrincipal 활용)
@GetMapping
public ResponseEntity<ApiResponse<List<TemplateDto>>> getTemplates(
    @AuthenticationPrincipal OAuth2UserPrincipal principal) {
    // principal을 직접 사용
    String userId = principal.getId();
    // ...
}
```

### 2.2 문제: Mock Login 시 상태 동기화 문제

#### 증상

- Mock 로그인 후 이메일/이름이 새로고침해야만 반영됨
- 로그아웃 후에도 새로고침하면 다시 로그인 상태로 복구됨

#### 해결 방법

**1. authStore 로그아웃 로직 개선**

```typescript
logout: async () => {
  // 1. 먼저 상태 초기화 (API 호출 전)
  set({
    user: null,
    token: null,
    refreshToken: null,
    isAuthenticated: false,
    error: null,
  })

  // 2. localStorage에서 인증 정보 제거
  localStorage.removeItem("auth-storage")

  try {
    // 3. 서버 로그아웃 API 호출
    await authApi.logout()
  } catch (error) {
    console.error("로그아웃 API 호출 실패:", error)
  } finally {
    // 4. 페이지 완전 새로고침
    window.location.href = "/login"
  }
}
```

**2. API 클라이언트 토큰 처리 개선**

```typescript
// api.ts - localStorage에서 직접 토큰 읽기
client.interceptors.request.use((config) => {
  const storedAuth = localStorage.getItem("auth-storage")
  let token = null

  if (storedAuth) {
    try {
      const parsedAuth = JSON.parse(storedAuth)
      token = parsedAuth?.state?.token
    } catch (e) {
      console.error("Failed to parse auth storage:", e)
    }
  }

  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }

  return config
})
```

### 2.3 문제: 404 Not Found 에러 (컨트롤러 매핑 실패)

#### 증상

- JWT 인증은 성공하지만 모든 API가 404 반환
- 로그: "Resource not found", "Mapped to ResourceHttpRequestHandler"
- 컨트롤러가 제대로 매핑되지 않음

#### 원인

**application.yml의 context-path 중복 설정**
```yaml
# 문제가 된 설정
server:
  servlet:
    context-path: /api/v1  # 이 설정으로 인해 URL이 /api/v1/api/v1/...가 됨
```

컨트롤러의 @RequestMapping("/api/v1/...")과 중복되어 실제 경로가 `/api/v1/api/v1/...`가 되는 문제 발생

#### 해결 방법

**application.yml 수정**
```yaml
server:
  port: 8082
  # context-path 설정 제거
  # servlet:
  #   context-path: /api/v1
```

이제 컨트롤러의 @RequestMapping 경로가 그대로 사용됨:
- `/api/v1/mailboxes`
- `/api/v1/notifications`
- `/api/v1/messages`

### 2.4 문제: Mock Login API 오류

#### 증상

- Mock login 시 "name" 필드가 null이어서 DB constraint violation 발생

#### 원인

- 프론트엔드에서 password 필드를 보내지만, 백엔드는 name 필드를 기대함

#### 해결 방법

**백엔드 MockLoginRequest DTO**
```java
@Data
@Schema(description = "개발용 모의 로그인 요청")
public static class MockLoginRequest {
    @Schema(description = "이메일 주소", example = "test@workith.com", required = true)
    private String email;
    
    @Schema(description = "사용자 이름", example = "테스트 사용자", required = true)
    private String name;  // password가 아닌 name 필드
}
```

**프론트엔드 요청 수정**
```typescript
authApi.mockLogin({
    email: loginData.email,
    name: loginData.name || "테스트 사용자"  // password 대신 name 전송
})
```

## 3. 최종 해결 상태

### 3.1 테스트 결과
```bash
# Mock login으로 토큰 생성
curl -X POST "http://localhost:8082/api/v1/auth/mock-login" \
  -H "Content-Type: application/json" \
  -d '{"email":"test@workith.com","name":"테스트 사용자"}'

# 토큰으로 보호된 엔드포인트 접근
TOKEN="생성된_JWT_토큰"

# 메일박스 목록 조회 - 200 OK ✅
curl -X GET "http://localhost:8082/api/v1/mailboxes" \
  -H "Authorization: Bearer $TOKEN"

# 알림 개수 조회 - 200 OK ✅
curl -X GET "http://localhost:8082/api/v1/notifications/unread-count" \
  -H "Authorization: Bearer $TOKEN"

# 사용자 정보 조회 - 200 OK ✅
curl -X GET "http://localhost:8082/api/v1/auth/me" \
  -H "Authorization: Bearer $TOKEN"
```

### 3.2 현재 시스템 상태
- ✅ JWT 토큰 생성 및 검증 정상 작동
- ✅ 모든 보호된 엔드포인트 인증 성공
- ✅ 컨트롤러 매핑 정상
- ✅ @AuthenticationPrincipal OAuth2UserPrincipal 정상 작동
- ✅ 프론트엔드 상태 동기화 정상

## 4. 개발용 도구

### 4.1 DevTestController (개발 환경 전용)

```java
@RestController
@RequestMapping("/dev")
@Profile("dev")  // dev 프로파일에서만 활성화
public class DevTestController {

    @GetMapping("/generate-token")
    public ResponseEntity<ApiResponse<String>> generateToken(
            @RequestParam String email,
            @RequestParam String name) {
        // 새로운 JWT 토큰 생성
        String token = jwtTokenProvider.generateMockToken(email, name);
        return ResponseEntity.ok(ApiResponse.success(token));
    }

    @GetMapping("/validate-token")
    public ResponseEntity<ApiResponse<Boolean>> validateToken(
            @RequestParam String token) {
        // 토큰 유효성 검증
        boolean isValid = jwtTokenProvider.validateToken(token);
        return ResponseEntity.ok(ApiResponse.success(isValid));
    }
}
```

## 5. 보안 설정

### 5.1 SecurityConfig 주요 설정

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authorize -> authorize
                // 공개 엔드포인트
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/dev/**", "/api/v1/dev/**").permitAll()
                // 나머지는 인증 필요
                .anyRequest().authenticated()
            )
            // JWT 필터 추가
            .addFilterBefore(jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class)
            // 인증 실패시 401 반환
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write(
                        "{\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}"
                    );
                })
            );

        return http.build();
    }
}
```

## 6. 주요 파일 위치

### 백엔드

- `/backend/src/main/java/com/workith/mail/common/security/`
  - `JwtTokenProvider.java` - JWT 토큰 생성/검증
  - `JwtAuthenticationFilter.java` - JWT 필터
  - `OAuth2UserPrincipal.java` - 사용자 Principal
- `/backend/src/main/java/com/workith/mail/common/config/`
  - `SecurityConfig.java` - Spring Security 설정
- `/backend/src/main/java/com/workith/mail/controller/`
  - `AuthController.java` - 인증 API
  - `DevTestController.java` - 개발용 테스트 API

### 프론트엔드

- `/frontend/src/stores/authStore.ts` - 인증 상태 관리
- `/frontend/src/services/api.ts` - API 클라이언트 및 인터셉터
- `/frontend/src/pages/LoginPage.tsx` - 로그인 페이지

## 7. 테스트 방법

### 7.1 Mock Login 테스트

```bash
# Mock login API 호출
curl -X POST "http://localhost:8082/api/v1/auth/mock-login" \
  -H "Content-Type: application/json" \
  -d '{"email":"test@workith.com","name":"테스트 사용자"}'
```

### 7.2 JWT 토큰 검증

```bash
# 토큰 생성 (dev 프로파일에서만 가능)
curl "http://localhost:8082/dev/generate-token?email=test@workith.com&name=Test"

# 토큰 검증
curl "http://localhost:8082/dev/validate-token?token=YOUR_JWT_TOKEN"
```

### 7.3 보호된 엔드포인트 접근

```bash
# 토큰과 함께 요청
curl "http://localhost:8082/api/v1/mailboxes" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

## 8. 향후 개선 사항

1. **Refresh Token 구현**: 현재 refresh token이 생성되지만 갱신 로직 미구현
2. **토큰 만료 처리**: 토큰 만료 시 자동 갱신 또는 재로그인 유도
3. **Role 기반 권한 관리**: 현재 USER 역할만 존재, ADMIN 등 추가 필요
4. **토큰 블랙리스트**: 로그아웃한 토큰 무효화 처리
5. **보안 강화**:
   - JWT secret key 외부 설정 관리
   - HTTPS 전환
   - Rate limiting 추가

## 9. 트러블슈팅 체크리스트

JWT 인증 문제 발생 시 확인 사항:

1. ✅ **JWT 토큰 확인**
   - 토큰이 요청 헤더에 포함되는가?
   - 토큰이 만료되지 않았는가?
   - Bearer 프리픽스가 포함되어 있는가?

2. ✅ **백엔드 설정 확인**
   - JWT secret key가 일치하는가?
   - SecurityConfig에서 해당 경로가 허용되어 있는가?
   - application.yml의 context-path 설정 확인

3. ✅ **컨트롤러 매핑 확인**
   - @RestController 어노테이션이 있는가?
   - @RequestMapping 경로가 올바른가?
   - 404 에러 시 context-path 중복 확인

4. ✅ **인증 객체 확인**
   - JwtAuthenticationFilter가 정상 작동하는가?
   - OAuth2UserPrincipal이 올바르게 설정되는가?
   - 컨트롤러에서 @AuthenticationPrincipal을 사용하는가?

## 10. 로깅 및 디버깅

### 10.1 JWT 필터 로깅
```java
// JwtAuthenticationFilter
log.info("Processing request to {} with JWT present: {}", 
    request.getRequestURI(), jwt != null);
log.info("JWT validated for user: {}", email);
log.info("JWT authentication successful for user: {}. Authentication in context: {}. Principal type: {}", 
    email, 
    SecurityContextHolder.getContext().getAuthentication() != null,
    userPrincipal.getClass().getSimpleName());
log.info("Principal details: email={}, userId={}, authorities={}", 
    principal.getEmail(), 
    principal.getUserId(), 
    principal.getAuthorities());
```

### 10.2 프론트엔드 로깅
```typescript
console.log('[API Request]', {
    method: config.method,
    url: config.url,
    hasToken: !!token,
    tokenPreview: token ? `${token.substring(0, 20)}...` : null
});
```

## 11. 추가 해결된 문제들

### 11.1 FilterController 401 에러

#### 증상
- `/api/v1/filters/*` 엔드포인트들이 모두 401 반환
- JWT 토큰은 정상적으로 전송되지만 인증 실패

#### 원인
- FilterController가 `@AuthenticationPrincipal UserDetails`를 사용
- 실제로는 `OAuth2UserPrincipal`이 전달되어 타입 불일치 발생

#### 해결
```java
// 기존 (UserDetails 사용)
@GetMapping
public ResponseEntity<ApiResponse<List<FilterDto.SummaryResponse>>> getUserFilters(
        @AuthenticationPrincipal UserDetails userDetails) {
    UUID userId = UUID.fromString(userDetails.getUsername());
    // ...
}

// 수정 (OAuth2UserPrincipal 사용)
@GetMapping
public ResponseEntity<ApiResponse<List<FilterDto.SummaryResponse>>> getUserFilters(
        @AuthenticationPrincipal OAuth2UserPrincipal principal) {
    if (principal == null) {
        return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
    }
    UUID userId = principal.getId(); // getId()가 이미 UUID 반환
    // ...
}
```

### 11.2 React Router v7 Future Flags 경고

#### 증상
- 콘솔에 React Router future flags 관련 경고 표시

#### 해결
```tsx
// main.tsx
<BrowserRouter future={{ 
    v7_startTransition: true, 
    v7_relativeSplatPath: true 
}}>
```

### 11.3 Context Path 제거를 통한 URL 경로 문제 해결

#### 증상
- Filter API와 다른 엔드포인트들이 401 에러 반환
- WebSocket 연결 시 404 에러 발생 (`/ws/info` 접근 불가)
- URL 경로 중복 문제 발생

#### 원인
- `application.yml`의 `server.servlet.context-path: /api/v1` 설정이 모든 경로에 `/api/v1` 접두사 추가
- 컨트롤러 매핑과 충돌 발생
- WebSocket 엔드포인트도 `/api/v1/ws`로 변경되어 프론트엔드와 불일치

#### 해결
1. **context-path 제거**:
```yaml
# application.yml
server:
  port: 8082
  # context-path 제거 (기존: servlet.context-path: /api/v1)
```

2. **모든 컨트롤러에 `/api/v1` 경로 명시**:
```java
// 예시: FilterController
@RestController
@RequestMapping("/api/v1/filters")  // 전체 경로 명시
public class FilterController {
    // ...
}
```

3. **WebSocket은 `/ws` 경로 유지**:
```java
@Override
public void registerStompEndpoints(StompEndpointRegistry registry) {
    registry.addEndpoint("/ws")  // /api/v1 없이 /ws로 유지
            .setAllowedOriginPatterns("*")
            .withSockJS();
}
```

## 12. 참고 사항

### 11.1 개발 환경 테스트
개발 환경에서는 Mock Login을 사용하여 Google OAuth2 없이 테스트 가능:
- Email: test@workith.com
- Name: 테스트 사용자

### 11.2 토큰 유효 기간
- Access Token: 24시간 (86400초)
- Refresh Token: 7일 (604800초)

### 11.3 CORS 설정
프론트엔드 개발 서버(localhost:3000)에서 백엔드 API(localhost:8082) 호출을 위한 CORS 설정 필요
