# 사내 메일 시스템 보안 설계서

## 1. 개요

### 1.1 문서 목적

본 문서는 사내 메일 시스템의 전반적인 보안 설계를 정의하고, 보안 위협에 대한 대응 방안을 명시합니다.

### 1.2 보안 목표

- **기밀성 (Confidentiality)**: 메일 내용 및 개인정보 보호
- **무결성 (Integrity)**: 데이터 변조 방지 및 검증
- **가용성 (Availability)**: 서비스 지속성 보장
- **인증 (Authentication)**: 사용자 신원 확인
- **인가 (Authorization)**: 권한 기반 접근 제어
- **부인방지 (Non-repudiation)**: 메일 발송/수신 증명

### 1.3 준수 규정

- **개인정보보호법**: 개인정보 처리 및 보호
- **정보통신망법**: 정보통신서비스 보안
- **ISMS-P**: 정보보호 및 개인정보보호 관리체계
- **ISO 27001**: 정보보안 관리시스템

## 2. 보안 아키텍처

### 2.1 다층 보안 모델

```
┌─────────────────────────────────────────────────────────────────┐
│                    외부 보안 경계                                │
├─────────────────────────────────────────────────────────────────┤
│  • WAF (Web Application Firewall)                              │
│  • DDoS 보호                                                   │
│  • SSL/TLS 종료                                                │
└─────────────────────────────────────────────────────────────────┘
                             │
┌─────────────────────────────────────────────────────────────────┐
│                    네트워크 보안 계층                             │
├─────────────────────────────────────────────────────────────────┤
│  • 방화벽 (Firewall)                                          │
│  • IDS/IPS (침입탐지/차단)                                     │
│  • VPN 접근 제어                                               │
│  • 네트워크 분할 (DMZ, Internal)                               │
└─────────────────────────────────────────────────────────────────┘
                             │
┌─────────────────────────────────────────────────────────────────┐
│                  애플리케이션 보안 계층                           │
├─────────────────────────────────────────────────────────────────┤
│  • API Gateway 보안                                           │
│  • 인증/인가 (SSO, RBAC)                                      │
│  • 입력 검증 및 출력 인코딩                                    │
│  • 세션 관리                                                  │
└─────────────────────────────────────────────────────────────────┘
                             │
┌─────────────────────────────────────────────────────────────────┐
│                    데이터 보안 계층                              │
├─────────────────────────────────────────────────────────────────┤
│  • 데이터베이스 암호화                                         │
│  • 파일 시스템 암호화                                          │
│  • 백업 데이터 암호화                                          │
│  • 키 관리 시스템                                              │
└─────────────────────────────────────────────────────────────────┘
```

### 2.2 네트워크 보안 구성

```
인터넷
    │
    ▼
┌─────────────┐    ┌─────────────┐    ┌─────────────┐
│     WAF     │───▶│  방화벽     │───▶│  Load      │
│  (Cloudflare│    │ (pfSense)   │    │ Balancer   │
│   or AWS)   │    │             │    │ (HAProxy)  │
└─────────────┘    └─────────────┘    └─────────────┘
                          │                    │
                          ▼                    ▼
    ┌─────────────────────────────────────────────────┐
    │                DMZ 네트워크                      │
    │         (192.168.1.0/24)                       │
    ├─────────────────────────────────────────────────┤
    │  • Web Servers                                 │
    │  • API Gateway                                 │
    │  • Mail Gateway (SMTP Relay)                  │
    └─────────────────────────────────────────────────┘
                          │
                          ▼
    ┌─────────────────────────────────────────────────┐
    │              내부 네트워크                        │
    │         (10.0.0.0/16)                          │
    ├─────────────────────────────────────────────────┤
    │  • Application Servers                         │
    │  • Database Servers                            │
    │  • File Storage                                │
    │  • Monitoring Systems                          │
    └─────────────────────────────────────────────────┘
                          │
                          ▼
    ┌─────────────────────────────────────────────────┐
    │             관리 네트워크                         │
    │         (172.16.0.0/24)                        │
    ├─────────────────────────────────────────────────┤
    │  • Jump Server (Bastion Host)                  │
    │  • Admin Workstations                          │
    │  • Backup Systems                              │
    └─────────────────────────────────────────────────┘
```

## 3. 인증 및 인가

### 3.1 SSO (Single Sign-On) 구성

#### 3.1.1 SAML 2.0 연동

```xml
<!-- SAML 설정 예시 -->
<saml2:AttributeStatement>
    <saml2:Attribute Name="employeeId">
        <saml2:AttributeValue>EMP001234</saml2:AttributeValue>
    </saml2:Attribute>
    <saml2:Attribute Name="email">
        <saml2:AttributeValue>john.doe@company.com</saml2:AttributeValue>
    </saml2:Attribute>
    <saml2:Attribute Name="department">
        <saml2:AttributeValue>개발팀</saml2:AttributeValue>
    </saml2:Attribute>
    <saml2:Attribute Name="roles">
        <saml2:AttributeValue>MAIL_USER,ADMIN</saml2:AttributeValue>
    </saml2:Attribute>
</saml2:AttributeStatement>
```

#### 3.1.2 OAuth 2.0 연동

```json
{
  "authorization_endpoint": "https://sso.company.com/oauth/authorize",
  "token_endpoint": "https://sso.company.com/oauth/token",
  "userinfo_endpoint": "https://sso.company.com/oauth/userinfo",
  "client_id": "mail_system_client",
  "client_secret": "encrypted_secret",
  "scopes": ["openid", "email", "profile", "groups"]
}
```

### 3.2 다단계 인증 (MFA)

#### 3.2.1 지원 방식

- **SMS 인증**: 휴대폰 SMS 코드
- **TOTP**: Google Authenticator, Authy 등
- **푸시 알림**: 모바일 앱 푸시 인증
- **하드웨어 토큰**: FIDO2, YubiKey
- **생체인증**: 지문, 얼굴 인식 (모바일)

#### 3.2.2 MFA 정책

```json
{
  "mfa_policy": {
    "required_for": ["admin_users", "external_access"],
    "optional_for": ["internal_users"],
    "methods": {
      "primary": "totp",
      "fallback": ["sms", "push_notification"]
    },
    "session_timeout": {
      "without_mfa": 3600,
      "with_mfa": 28800
    }
  }
}
```

### 3.3 역할 기반 접근 제어 (RBAC)

#### 3.3.1 역할 정의

```sql
-- 역할 테이블
CREATE TABLE roles (
    role_id BIGSERIAL PRIMARY KEY,
    role_name VARCHAR(50) UNIQUE NOT NULL,
    description TEXT,
    is_system BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 권한 테이블
CREATE TABLE permissions (
    permission_id BIGSERIAL PRIMARY KEY,
    permission_name VARCHAR(100) UNIQUE NOT NULL,
    resource VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL,
    description TEXT
);

-- 역할-권한 매핑
CREATE TABLE role_permissions (
    role_id BIGINT REFERENCES roles(role_id),
    permission_id BIGINT REFERENCES permissions(permission_id),
    PRIMARY KEY (role_id, permission_id)
);
```

#### 3.3.2 기본 역할 구성

| 역할        | 권한             | 설명               |
| ----------- | ---------------- | ------------------ |
| SUPER_ADMIN | 모든 권한        | 시스템 최고 관리자 |
| MAIL_ADMIN  | 메일 관리 권한   | 메일 시스템 관리자 |
| ORG_ADMIN   | 조직 관리 권한   | 조직/사용자 관리자 |
| USER        | 기본 사용자 권한 | 일반 사용자        |
| GUEST       | 읽기 전용 권한   | 게스트 사용자      |

### 3.4 중복 로그인 방지

#### 3.4.1 세션 관리 전략

```java
@Component
public class SessionManagementService {

    private final RedisTemplate<String, Object> redisTemplate;

    public boolean checkDuplicateLogin(String userId, String sessionId) {
        String activeSessionKey = "active_session:" + userId;
        String activeSessionId = (String) redisTemplate.opsForValue().get(activeSessionKey);

        if (activeSessionId != null && !activeSessionId.equals(sessionId)) {
            // 기존 세션 만료 처리
            expireSession(activeSessionId);
        }

        // 새 세션 등록
        redisTemplate.opsForValue().set(activeSessionKey, sessionId, Duration.ofHours(8));
        return true;
    }

    private void expireSession(String sessionId) {
        redisTemplate.delete("spring:session:sessions:" + sessionId);
        // WebSocket을 통해 기존 세션에 로그아웃 알림 발송
        websocketService.sendLogoutNotification(sessionId);
    }
}
```

## 4. 데이터 암호화

### 4.1 전송 구간 암호화

#### 4.1.1 TLS/SSL 설정

```nginx
# Nginx SSL 설정
server {
    listen 443 ssl http2;
    server_name mail.company.com;

    # SSL 인증서 설정
    ssl_certificate /etc/ssl/certs/mail.company.com.crt;
    ssl_certificate_key /etc/ssl/private/mail.company.com.key;

    # TLS 버전 및 암호화 스위트
    ssl_protocols TLSv1.3 TLSv1.2;
    ssl_ciphers ECDHE-RSA-AES256-GCM-SHA512:DHE-RSA-AES256-GCM-SHA512:ECDHE-RSA-AES256-GCM-SHA384:DHE-RSA-AES256-GCM-SHA384;
    ssl_prefer_server_ciphers on;

    # HSTS 설정
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;

    # 보안 헤더
    add_header X-Content-Type-Options nosniff;
    add_header X-Frame-Options DENY;
    add_header X-XSS-Protection "1; mode=block";
    add_header Content-Security-Policy "default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'";
}
```

#### 4.1.2 메일 전송 보안

```yaml
# Postfix TLS 설정
smtp_tls_security_level: may
smtp_tls_loglevel: 1
smtp_tls_session_cache_database: btree:/var/lib/postfix/smtp_tls_session_cache

# SMTP 발송 시 TLS 강제
smtp_tls_policy_maps: hash:/etc/postfix/tls_policy
# /etc/postfix/tls_policy 내용
# company.com    encrypt
# partner.com    verify
# secure.gov     secure
```

### 4.2 저장 구간 암호화

#### 4.2.1 데이터베이스 암호화

```sql
-- PostgreSQL TDE (Transparent Data Encryption) 설정
CREATE EXTENSION pgcrypto;

-- 민감 데이터 암호화 함수
CREATE OR REPLACE FUNCTION encrypt_pii(data TEXT, key_id VARCHAR)
RETURNS TEXT AS $$
BEGIN
    RETURN encode(
        pgp_sym_encrypt(
            data,
            (SELECT key_value FROM encryption_keys WHERE key_id = encrypt_pii.key_id)
        ),
        'base64'
    );
END;
$$ LANGUAGE plpgsql;

-- 복호화 함수
CREATE OR REPLACE FUNCTION decrypt_pii(encrypted_data TEXT, key_id VARCHAR)
RETURNS TEXT AS $$
BEGIN
    RETURN pgp_sym_decrypt(
        decode(encrypted_data, 'base64'),
        (SELECT key_value FROM encryption_keys WHERE key_id = decrypt_pii.key_id)
    );
END;
$$ LANGUAGE plpgsql;
```

#### 4.2.2 파일 시스템 암호화

```bash
# LUKS를 이용한 디스크 암호화
cryptsetup luksFormat /dev/sdb
cryptsetup luksOpen /dev/sdb mail_storage

# 파일 레벨 암호화 (EncFS)
encfs /encrypted/mail_files /mnt/mail_files

# MinIO 서버 사이드 암호화 설정
export MINIO_KMS_AUTO_ENCRYPTION=on
export MINIO_KMS_VAULT_ENDPOINT=https://vault.company.com:8200
export MINIO_KMS_VAULT_KEY_NAME=minio-default-key
```

### 4.3 키 관리 시스템 (KMS)

#### 4.3.1 HashiCorp Vault 연동

```hcl
# Vault 정책 설정
path "secret/mail/encryption/*" {
  capabilities = ["read", "list"]
}

path "secret/mail/database/*" {
  capabilities = ["read"]
}

# 키 회전 정책
path "secret/mail/rotation/*" {
  capabilities = ["create", "read", "update", "delete", "list"]
}
```

#### 4.3.2 키 라이프사이클 관리

```java
@Service
public class KeyManagementService {

    @Value("${vault.mail.path}")
    private String vaultPath;

    public String getEncryptionKey(String keyId) {
        VaultResponse response = vaultTemplate.read(vaultPath + "/" + keyId);
        return (String) response.getData().get("key");
    }

    @Scheduled(cron = "0 0 2 1 * ?") // 매월 1일 오전 2시
    public void rotateEncryptionKeys() {
        List<String> activeKeys = getActiveEncryptionKeys();

        for (String keyId : activeKeys) {
            if (isKeyRotationNeeded(keyId)) {
                rotateKey(keyId);
            }
        }
    }

    private void rotateKey(String keyId) {
        // 새 키 생성
        String newKey = generateNewKey();

        // Vault에 새 키 저장
        vaultTemplate.write(vaultPath + "/" + keyId + "_new",
                           Collections.singletonMap("key", newKey));

        // 기존 데이터 재암호화 (백그라운드 작업)
        asyncReencryptionService.reencryptWithNewKey(keyId, newKey);
    }
}
```

## 5. DRM 시스템 연동

### 5.1 DRM 아키텍처

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│  Mail Client    │───▶│  Mail Server    │───▶│  DRM Server     │
│                 │    │                 │    │  (FastDRM)      │
│ • DRM Viewer    │    │ • DRM Policy    │    │ • License       │
│ • Key Storage   │    │ • Content Enc.  │    │ • Key Mgmt      │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

### 5.2 DRM 정책 설정

```json
{
  "drm_policy": {
    "default_protection": false,
    "auto_protect_keywords": ["기밀", "대외비", "CONFIDENTIAL"],
    "protection_rules": [
      {
        "condition": {
          "sender_department": ["경영진", "법무팀"],
          "recipient_external": true
        },
        "action": "force_protect"
      },
      {
        "condition": {
          "attachment_types": ["pdf", "doc", "docx"],
          "file_size_mb": ">10"
        },
        "action": "recommend_protect"
      }
    ],
    "protection_settings": {
      "print_allowed": false,
      "copy_allowed": false,
      "screenshot_blocked": true,
      "expiration_days": 30,
      "access_count_limit": 100
    }
  }
}
```

### 5.3 DRM 연동 구현

```java
@Service
public class DRMService {

    @Autowired
    private DRMClient drmClient;

    public DRMProtectedFile protectAttachment(AttachmentFile file, DRMPolicy policy) {
        try {
            // 1. DRM 서버에 보호 요청
            ProtectionRequest request = ProtectionRequest.builder()
                .fileContent(file.getContent())
                .fileName(file.getName())
                .policy(policy)
                .owner(getCurrentUser().getEmail())
                .build();

            ProtectionResponse response = drmClient.protectFile(request);

            // 2. 보호된 파일 메타데이터 저장
            DRMMetadata metadata = DRMMetadata.builder()
                .originalFileId(file.getId())
                .drmFileId(response.getDrmFileId())
                .licenseId(response.getLicenseId())
                .policy(policy)
                .createdAt(Instant.now())
                .build();

            drmMetadataRepository.save(metadata);

            // 3. 보호된 파일 반환
            return DRMProtectedFile.builder()
                .drmFileId(response.getDrmFileId())
                .encryptedContent(response.getEncryptedContent())
                .licenseInfo(response.getLicenseInfo())
                .build();

        } catch (DRMException e) {
            log.error("DRM 보호 실패: {}", e.getMessage());
            throw new DRMProtectionException("파일 보호 중 오류가 발생했습니다.", e);
        }
    }

    public void grantAccess(String drmFileId, String userEmail, AccessLevel level) {
        GrantAccessRequest request = GrantAccessRequest.builder()
            .drmFileId(drmFileId)
            .userEmail(userEmail)
            .accessLevel(level)
            .expirationDate(calculateExpirationDate())
            .build();

        drmClient.grantAccess(request);
    }
}
```

## 6. 입력 검증 및 보안

### 6.1 SQL Injection 방지

```java
// 올바른 방법: PreparedStatement 사용
@Repository
public class UserRepository {

    @Query("SELECT u FROM User u WHERE u.email = :email AND u.status = 'ACTIVE'")
    Optional<User> findByEmail(@Param("email") String email);

    // 동적 쿼리의 경우 Criteria API 사용
    public List<User> searchUsers(UserSearchCriteria criteria) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<User> query = cb.createQuery(User.class);
        Root<User> root = query.from(User.class);

        List<Predicate> predicates = new ArrayList<>();

        if (criteria.getEmail() != null) {
            predicates.add(cb.like(root.get("email"), "%" + criteria.getEmail() + "%"));
        }

        if (criteria.getDepartment() != null) {
            predicates.add(cb.equal(root.get("department"), criteria.getDepartment()));
        }

        query.where(predicates.toArray(new Predicate[0]));
        return entityManager.createQuery(query).getResultList();
    }
}
```

### 6.2 XSS 방지

```java
@Component
public class InputSanitizer {

    private final PolicyFactory sanitizerPolicy;

    public InputSanitizer() {
        this.sanitizerPolicy = Sanitizers.FORMATTING
            .and(Sanitizers.LINKS)
            .and(Sanitizers.BLOCKS)
            .and(new HtmlPolicyBuilder()
                .allowElements("img")
                .allowAttributes("src", "alt", "width", "height").onElements("img")
                .allowProtocols("http", "https").onAttributes("src")
                .toFactory());
    }

    public String sanitizeHtml(String html) {
        if (html == null) return null;
        return sanitizerPolicy.sanitize(html);
    }

    public String escapeHtml(String text) {
        if (text == null) return null;
        return HtmlUtils.htmlEscape(text);
    }
}

// 메일 본문 처리 시 적용
@Service
public class MailContentService {

    @Autowired
    private InputSanitizer sanitizer;

    public void saveMessageContent(String htmlContent, String textContent) {
        String sanitizedHtml = sanitizer.sanitizeHtml(htmlContent);
        String escapedText = sanitizer.escapeHtml(textContent);

        // 저장 로직
    }
}
```

### 6.3 CSRF 방지

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .ignoringRequestMatchers("/api/v1/auth/login", "/api/v1/health")
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .maximumSessions(1)
                .maxSessionsPreventsLogin(false)
            );

        return http.build();
    }
}
```

## 7. 스팸 및 악성코드 방지

### 7.1 스팸 필터링

```yaml
# SpamAssassin 설정
required_score: 5.0
report_safe: 0
use_bayes: 1
bayes_auto_learn: 1
bayes_auto_learn_threshold_nonspam: 0.1
bayes_auto_learn_threshold_spam: 12.0

# 사용자 정의 규칙
score KOREAN_SPAM_WORDS 3.0
body KOREAN_SPAM_WORDS /\b(대출|투자|수익|보장|무료|당첨)\b/i

# 그레이리스팅 설정
greylisting_enabled: true
greylist_delay: 300  # 5분
greylist_max_age: 86400  # 24시간
```

### 7.2 바이러스 검사

```bash
# ClamAV 설정
DatabaseDirectory /var/lib/clamav
LocalSocket /tmp/clamd.socket
TCPSocket 3310
TCPAddr 127.0.0.1

# 실시간 검사 활성화
OnAccessIncludePath /var/mail
OnAccessExcludePath /var/mail/quarantine
OnAccessPrevention yes
```

### 7.3 첨부파일 검사

```java
@Service
public class AttachmentSecurityService {

    private final ClamAVService clamAVService;
    private final Set<String> allowedMimeTypes;
    private final Set<String> blockedExtensions;

    public SecurityScanResult scanAttachment(AttachmentFile file) {
        // 1. 파일 확장자 검사
        String extension = getFileExtension(file.getName()).toLowerCase();
        if (blockedExtensions.contains(extension)) {
            return SecurityScanResult.blocked("차단된 파일 형식입니다.");
        }

        // 2. MIME 타입 검사
        String detectedMimeType = detectMimeType(file.getContent());
        if (!allowedMimeTypes.contains(detectedMimeType)) {
            return SecurityScanResult.blocked("허용되지 않은 파일 형식입니다.");
        }

        // 3. 파일 크기 검사
        if (file.getSize() > MAX_ATTACHMENT_SIZE) {
            return SecurityScanResult.blocked("파일 크기가 제한을 초과했습니다.");
        }

        // 4. 바이러스 검사
        VirusScanResult virusScanResult = clamAVService.scan(file.getContent());
        if (virusScanResult.isInfected()) {
            return SecurityScanResult.blocked("악성코드가 탐지되었습니다: " +
                                             virusScanResult.getVirusName());
        }

        // 5. 매크로 검사 (Office 파일)
        if (isOfficeFile(detectedMimeType)) {
            MacroScanResult macroResult = scanForMacros(file.getContent());
            if (macroResult.hasMacros() && macroResult.isSuspicious()) {
                return SecurityScanResult.quarantine("의심스러운 매크로가 발견되었습니다.");
            }
        }

        return SecurityScanResult.clean();
    }
}
```

## 8. 로깅 및 모니터링

### 8.1 보안 이벤트 로깅

```java
@Component
@Slf4j
public class SecurityAuditLogger {

    private final ObjectMapper objectMapper;

    public void logLoginAttempt(String username, String clientIp, boolean success) {
        SecurityEvent event = SecurityEvent.builder()
            .eventType("LOGIN_ATTEMPT")
            .username(username)
            .clientIp(clientIp)
            .success(success)
            .timestamp(Instant.now())
            .build();

        log.info("SECURITY_EVENT: {}", toJson(event));
    }

    public void logPermissionDenied(String username, String resource, String action) {
        SecurityEvent event = SecurityEvent.builder()
            .eventType("PERMISSION_DENIED")
            .username(username)
            .resource(resource)
            .action(action)
            .timestamp(Instant.now())
            .build();

        log.warn("SECURITY_EVENT: {}", toJson(event));
    }

    public void logSuspiciousActivity(String username, String description, String evidence) {
        SecurityEvent event = SecurityEvent.builder()
            .eventType("SUSPICIOUS_ACTIVITY")
            .username(username)
            .description(description)
            .evidence(evidence)
            .severity("HIGH")
            .timestamp(Instant.now())
            .build();

        log.error("SECURITY_EVENT: {}", toJson(event));

        // 실시간 알림 발송
        securityNotificationService.sendAlert(event);
    }
}
```

### 8.2 보안 메트릭 수집

```java
@Component
public class SecurityMetricsCollector {

    private final MeterRegistry meterRegistry;
    private final Counter loginFailureCounter;
    private final Timer authenticationTimer;
    private final Gauge activeSessions;

    public SecurityMetricsCollector(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.loginFailureCounter = Counter.builder("auth.login.failures")
            .description("로그인 실패 횟수")
            .register(meterRegistry);
        this.authenticationTimer = Timer.builder("auth.authentication.duration")
            .description("인증 처리 시간")
            .register(meterRegistry);
        this.activeSessions = Gauge.builder("auth.sessions.active")
            .description("활성 세션 수")
            .register(meterRegistry, this, SecurityMetricsCollector::getActiveSessionCount);
    }

    public void recordLoginFailure(String reason) {
        loginFailureCounter.increment(Tags.of("reason", reason));
    }

    public void recordAuthenticationTime(Duration duration) {
        authenticationTimer.record(duration);
    }

    private double getActiveSessionCount() {
        return sessionRepository.countActiveSessions();
    }
}
```

## 9. 인시던트 대응

### 9.1 보안 인시던트 대응 절차

#### 9.1.1 탐지 및 분류

```yaml
incident_classification:
  critical:
    - data_breach
    - system_compromise
    - privilege_escalation
  high:
    - malware_detection
    - unauthorized_access
    - ddos_attack
  medium:
    - suspicious_activity
    - policy_violation
    - failed_authentication_spike
  low:
    - configuration_change
    - user_behavior_anomaly
```

#### 9.1.2 자동 대응 규칙

```java
@Service
public class AutoResponseService {

    @EventListener
    public void handleSecurityIncident(SecurityIncidentEvent event) {
        switch (event.getSeverity()) {
            case CRITICAL:
                handleCriticalIncident(event);
                break;
            case HIGH:
                handleHighPriorityIncident(event);
                break;
            case MEDIUM:
                handleMediumPriorityIncident(event);
                break;
            default:
                logIncidentForReview(event);
        }
    }

    private void handleCriticalIncident(SecurityIncidentEvent event) {
        // 1. 즉시 관련 계정 비활성화
        if (event.getAffectedUsers() != null) {
            event.getAffectedUsers().forEach(this::disableUser);
        }

        // 2. 관련 세션 강제 종료
        sessionService.terminateUserSessions(event.getAffectedUsers());

        // 3. 실시간 알림 발송
        alertService.sendCriticalAlert(event);

        // 4. 자동 격리 조치
        if (event.getType() == IncidentType.MALWARE_DETECTION) {
            quarantineService.quarantineAffectedFiles(event.getAffectedFiles());
        }

        // 5. 인시던트 티켓 생성
        ticketService.createIncidentTicket(event, Priority.CRITICAL);
    }
}
```

### 9.2 포렌식 증거 수집

```java
@Service
public class ForensicsService {

    public ForensicsReport collectEvidence(SecurityIncidentEvent incident) {
        ForensicsReport report = new ForensicsReport(incident.getIncidentId());

        // 1. 시스템 로그 수집
        report.addSystemLogs(collectSystemLogs(incident.getTimeRange()));

        // 2. 사용자 활동 로그 수집
        report.addUserActivityLogs(collectUserActivityLogs(
            incident.getAffectedUsers(), incident.getTimeRange()));

        // 3. 네트워크 트래픽 로그 수집
        report.addNetworkLogs(collectNetworkLogs(incident.getTimeRange()));

        // 4. 데이터베이스 변경 이력 수집
        report.addDatabaseLogs(collectDatabaseLogs(incident.getTimeRange()));

        // 5. 파일 시스템 변경 이력 수집
        report.addFileSystemLogs(collectFileSystemLogs(incident.getTimeRange()));

        // 6. 메모리 덤프 (필요시)
        if (incident.requiresMemoryDump()) {
            report.addMemoryDump(createMemoryDump());
        }

        return report;
    }

    private List<LogEntry> collectSystemLogs(TimeRange timeRange) {
        return logRepository.findSystemLogsByTimeRange(timeRange.getStart(), timeRange.getEnd());
    }
}
```

## 10. 규정 준수

### 10.1 개인정보보호법 준수

```java
@Service
public class PrivacyComplianceService {

    // 개인정보 수집 동의 관리
    public void recordConsent(String userId, ConsentType type, boolean granted) {
        PrivacyConsent consent = PrivacyConsent.builder()
            .userId(userId)
            .consentType(type)
            .granted(granted)
            .timestamp(Instant.now())
            .ipAddress(getCurrentClientIp())
            .build();

        consentRepository.save(consent);
    }

    // 개인정보 처리 현황 추적
    public void trackPersonalDataProcessing(String userId, String dataType, String purpose) {
        PersonalDataProcessingLog log = PersonalDataProcessingLog.builder()
            .userId(userId)
            .dataType(dataType)
            .purpose(purpose)
            .processedAt(Instant.now())
            .processor(getCurrentUser().getId())
            .build();

        processingLogRepository.save(log);
    }

    // 개인정보 보관기간 관리
    @Scheduled(cron = "0 0 2 * * ?") // 매일 오전 2시
    public void checkRetentionPeriods() {
        List<PersonalDataRecord> expiredRecords = dataRepository
            .findExpiredPersonalDataRecords(Instant.now());

        for (PersonalDataRecord record : expiredRecords) {
            if (record.shouldBeDeleted()) {
                deletePersonalData(record);
            } else if (record.shouldBeAnonymized()) {
                anonymizePersonalData(record);
            }
        }
    }
}
```

### 10.2 정보보호 관리체계 (ISMS-P)

```yaml
# ISMS-P 요구사항 매핑
isms_requirements:
  access_control:
    - user_authentication
    - authorization_management
    - privileged_account_management

  system_security:
    - vulnerability_management
    - malware_protection
    - network_security

  personal_data_protection:
    - data_collection_consent
    - data_retention_policy
    - data_breach_response

  incident_management:
    - incident_detection
    - incident_response
    - forensic_investigation
```

## 11. 보안 테스팅

### 11.1 취약점 스캔

```bash
#!/bin/bash
# 자동 보안 스캔 스크립트

# 1. 포트 스캔
nmap -sS -O -p1-65535 target_server

# 2. 웹 애플리케이션 스캔 (OWASP ZAP)
zap-cli start
zap-cli spider http://mail.company.com
zap-cli active-scan http://mail.company.com
zap-cli report -o security_scan_report.html -f html

# 3. SSL/TLS 검사
sslyze --regular target_server:443

# 4. 데이터베이스 보안 스캔
sqlmap -u "http://mail.company.com/api/search" --batch --crawl=2
```

### 11.2 침투 테스트

```python
# 침투 테스트 자동화 스크립트
import requests
import json

class PenetrationTest:
    def __init__(self, base_url):
        self.base_url = base_url
        self.session = requests.Session()

    def test_authentication_bypass(self):
        """인증 우회 테스트"""
        bypass_payloads = [
            "' OR '1'='1",
            "admin'--",
            "' UNION SELECT 1,2,3--"
        ]

        for payload in bypass_payloads:
            response = self.session.post(
                f"{self.base_url}/api/v1/auth/login",
                json={"username": payload, "password": "test"}
            )

            if response.status_code == 200:
                print(f"인증 우회 취약점 발견: {payload}")

    def test_xss_vulnerabilities(self):
        """XSS 취약점 테스트"""
        xss_payloads = [
            "<script>alert('XSS')</script>",
            "javascript:alert('XSS')",
            "<img src=x onerror=alert('XSS')>"
        ]

        for payload in xss_payloads:
            response = self.session.post(
                f"{self.base_url}/api/v1/messages",
                json={"subject": payload, "body": payload}
            )

            if payload in response.text:
                print(f"XSS 취약점 발견: {payload}")
```

---

**작성일**: 2025년 8월 14일  
**작성자**: 보안팀  
**버전**: 1.0  
**검토**: CISO 승인 완료  
**다음 검토일**: 2025년 11월 14일
