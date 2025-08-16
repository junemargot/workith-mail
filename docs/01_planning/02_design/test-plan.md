# 종합 테스트 계획

## 개요

본 문서는 기업용 메일 시스템의 품질 보증을 위한 종합적인 테스트 계획을 제시합니다. 10,000명 규모의 사용자를 지원하는 대규모 시스템의 신뢰성, 성능, 보안성을 검증하기 위한 체계적인 테스트 전략과 실행 방법을 다룹니다.

## 1. 테스트 전략 및 접근 방법

### 1.1 테스트 목표

#### 품질 목표

- **기능 정확성**: RFP 요구사항 100% 충족
- **시스템 안정성**: 99.9% 가용성 보장
- **성능 목표**: 10,000 동시 사용자 지원
- **보안 수준**: 기업급 보안 요구사항 충족

#### 검증 범위

- 메일 송수신 핵심 기능
- 사용자 및 조직 관리 시스템
- SSO 인증 및 권한 관리
- ECM/DRM 시스템 연동
- 웹/모바일 클라이언트 호환성

### 1.2 테스트 레벨별 전략

#### V-Model 기반 테스트 접근

```
[요구사항 분석] ↔ [사용자 수용 테스트]
[시스템 설계]   ↔ [시스템 테스트]
[상세 설계]     ↔ [통합 테스트]
[코드 구현]     ↔ [단위 테스트]
```

#### 테스트 피라미드

```
     [Manual E2E] - 5%
    [Automated E2E] - 10%
   [Integration Tests] - 25%
  [Unit Tests] - 60%
```

### 1.3 테스트 원칙

#### Shift-Left Testing

- 개발 초기 단계부터 테스트 설계
- TDD(Test-Driven Development) 적용
- CI/CD 파이프라인 내 자동화 테스트

#### Risk-Based Testing

- 핵심 비즈니스 기능 우선 테스트
- 장애 영향도에 따른 테스트 우선순위
- 사용자 시나리오 기반 테스트 케이스

#### Continuous Testing

- 지속적 통합/배포와 연계된 테스트
- 실시간 모니터링 및 알림
- 프로덕션 환경에서의 모니터링

## 2. 단위 테스트 가이드라인

### 2.1 단위 테스트 전략

#### 테스트 범위

- **비즈니스 로직**: 도메인 서비스, 엔티티 메서드
- **데이터 접근**: Repository 인터페이스
- **유틸리티**: 공통 함수, 변환 로직
- **API 계층**: Controller 메서드

#### 커버리지 목표

```
전체 코드 커버리지: 85% 이상
├── Service 계층: 95% 이상
├── Domain 계층: 90% 이상
├── Repository 계층: 80% 이상
└── Controller 계층: 85% 이상
```

### 2.2 단위 테스트 작성 기준

#### AAA 패턴 적용

```java
@Test
@DisplayName("메일 발송 시 수신자가 200명을 초과하면 예외가 발생해야 한다")
void sendMail_WhenRecipientsExceedLimit_ShouldThrowException() {
    // Arrange (준비)
    MailRequest request = MailRequest.builder()
        .subject("대량 발송 테스트")
        .content("테스트 내용")
        .recipients(generateRecipients(201)) // 201명 수신자 생성
        .build();

    String senderEmail = "sender@company.com";

    // Act & Assert (실행 및 검증)
    assertThatThrownBy(() -> mailService.sendMail(request, senderEmail))
        .isInstanceOf(RecipientLimitExceededException.class)
        .hasMessageContaining("수신자 수가 제한을 초과했습니다")
        .satisfies(ex -> {
            RecipientLimitExceededException exception = (RecipientLimitExceededException) ex;
            assertThat(exception.getActualCount()).isEqualTo(201);
            assertThat(exception.getMaxAllowed()).isEqualTo(200);
        });
}
```

#### 테스트 더블 활용

```java
@ExtendWith(MockitoExtension.class)
class MailServiceTest {

    @Mock
    private MailRepository mailRepository;

    @Mock
    private ECMIntegrationService ecmService;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private MailService mailService;

    @Captor
    private ArgumentCaptor<Mail> mailCaptor;

    @Test
    void sendMailWithAttachment_ShouldUploadToECMAndLinkInMail() {
        // Given
        MultipartFile attachment = createMockFile("test.pdf", "application/pdf");
        ECMDocument ecmDoc = new ECMDocument("doc123", "https://ecm.company.com/doc123");

        when(ecmService.uploadDocument(any(MultipartFile.class), anyString()))
            .thenReturn(ecmDoc);
        when(mailRepository.save(any(Mail.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // When
        MailResponse response = mailService.sendMailWithAttachment(
            createMailRequest(), "sender@company.com", List.of(attachment));

        // Then
        verify(mailRepository).save(mailCaptor.capture());
        Mail savedMail = mailCaptor.getValue();

        assertThat(savedMail.getAttachments()).hasSize(1);
        assertThat(savedMail.getAttachments().get(0).getEcmDocumentId()).isEqualTo("doc123");
        assertThat(savedMail.getAttachments().get(0).getDownloadUrl())
            .isEqualTo("https://ecm.company.com/doc123");
    }
}
```

### 2.3 테스트 데이터 관리

#### Test Fixture 패턴

```java
@Component
public class MailTestFixture {

    public static Mail createMail() {
        return Mail.builder()
            .id(1L)
            .subject("테스트 메일")
            .content("테스트 내용")
            .senderEmail("sender@company.com")
            .recipientEmails(List.of("recipient@company.com"))
            .status(MailStatus.SENT)
            .createdAt(LocalDateTime.now())
            .build();
    }

    public static MailRequest createMailRequest() {
        return MailRequest.builder()
            .subject("테스트 메일")
            .content("테스트 내용")
            .recipients(List.of("recipient@company.com"))
            .priority(MailPriority.NORMAL)
            .build();
    }

    public static User createUser(String email) {
        return User.builder()
            .email(email)
            .name("테스트 사용자")
            .department("개발팀")
            .employeeId("EMP001")
            .status(UserStatus.ACTIVE)
            .build();
    }
}
```

## 3. 통합 테스트 접근 방법

### 3.1 통합 테스트 전략

#### 계층별 통합 테스트

- **데이터 계층**: Repository와 데이터베이스 연동
- **서비스 계층**: 비즈니스 로직과 외부 서비스 연동
- **웹 계층**: Controller와 서비스 계층 연동
- **시스템 간 통합**: ECM, DRM, SSO 시스템 연동

#### 통합 테스트 범위

```
Application Integration Tests
├── Mail Service Integration
│   ├── Database Operations
│   ├── ECM Integration
│   ├── DRM Integration
│   └── Notification Service
├── User Management Integration
├── SSO Integration
└── API Gateway Integration
```

### 3.2 Spring Boot 통합 테스트

#### @SpringBootTest 활용

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@Transactional
@AutoConfigurationPackage
class MailIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:14")
            .withDatabaseName("testdb")
            .withUsername("test")
            .withPassword("test");

    @Container
    static RedisContainer redis = new RedisContainer("redis:7-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private MailService mailService;

    @Autowired
    private MailRepository mailRepository;

    @MockBean
    private ECMIntegrationService ecmService;

    @Test
    @WithMockUser(username = "test@company.com", roles = "MAIL_USER")
    void sendMail_EndToEndFlow_ShouldPersistAndNotify() {
        // Given
        MailRequest request = MailTestFixture.createMailRequest();
        when(ecmService.uploadDocument(any(), anyString()))
            .thenReturn(new ECMDocument("doc123", "https://ecm.example.com/doc123"));

        // When
        ResponseEntity<ApiResponse<MailResponse>> response = restTemplate.postForEntity(
            "/api/v1/mails", request, new ParameterizedTypeReference<>() {});

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody().isSuccess()).isTrue();

        // 데이터베이스 검증
        Optional<Mail> savedMail = mailRepository.findById(response.getBody().getData().getId());
        assertThat(savedMail).isPresent();
        assertThat(savedMail.get().getStatus()).isEqualTo(MailStatus.SENT);

        // 외부 서비스 호출 검증
        verify(ecmService, times(1)).uploadDocument(any(), anyString());
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.redis.host", redis::getHost);
        registry.add("spring.redis.port", redis::getFirstMappedPort);
    }
}
```

### 3.3 외부 시스템 통합 테스트

#### WireMock을 이용한 외부 API 모킹

```java
@SpringBootTest
@TestMethodOrder(OrderAnnotation.class)
class ECMIntegrationTest {

    @RegisterExtension
    static WireMockExtension ecmWireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().port(8089))
        .build();

    @Autowired
    private ECMIntegrationService ecmService;

    @Test
    @Order(1)
    void uploadDocument_WhenECMAvailable_ShouldReturnDocumentInfo() {
        // Given
        ecmWireMock.stubFor(post(urlEqualTo("/api/v1/documents/upload"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("""
                    {
                        "documentId": "doc_12345",
                        "downloadUrl": "https://ecm.company.com/download/doc_12345",
                        "viewUrl": "https://ecm.company.com/view/doc_12345"
                    }
                    """)));

        MultipartFile file = createMockFile("test.pdf", "application/pdf");

        // When
        ECMDocument result = ecmService.uploadDocument(file, "test@company.com");

        // Then
        assertThat(result.getDocumentId()).isEqualTo("doc_12345");
        assertThat(result.getDownloadUrl()).isEqualTo("https://ecm.company.com/download/doc_12345");

        ecmWireMock.verify(postRequestedFor(urlEqualTo("/api/v1/documents/upload"))
            .withHeader("Authorization", matching("Bearer .*")));
    }

    @Test
    @Order(2)
    void uploadDocument_WhenECMUnavailable_ShouldThrowException() {
        // Given
        ecmWireMock.stubFor(post(urlEqualTo("/api/v1/documents/upload"))
            .willReturn(aResponse()
                .withStatus(503)
                .withBody("Service Unavailable")));

        MultipartFile file = createMockFile("test.pdf", "application/pdf");

        // When & Then
        assertThatThrownBy(() -> ecmService.uploadDocument(file, "test@company.com"))
            .isInstanceOf(ECMIntegrationException.class)
            .hasMessageContaining("ECM 서비스에 연결할 수 없습니다");
    }
}
```

## 4. 성능 테스트 요구사항

### 4.1 성능 테스트 목표

#### 비기능적 요구사항

- **동시 사용자**: 10,000명
- **응답시간**: 평균 2초 이내, 95% 5초 이내
- **처리량**: 초당 1,000건 메일 처리
- **가용성**: 99.9% (월 43분 이내 다운타임)

#### 성능 테스트 유형

```
성능 테스트 분류
├── Load Testing (부하 테스트)
│   └── 예상 부하에서의 시스템 동작 검증
├── Stress Testing (스트레스 테스트)
│   └── 한계점까지 부하를 증가시켜 장애점 발견
├── Spike Testing (스파이크 테스트)
│   └── 급격한 부하 증가에 대한 시스템 반응 측정
├── Volume Testing (볼륨 테스트)
│   └── 대용량 데이터 처리 성능 검증
└── Endurance Testing (내구성 테스트)
    └── 장시간 운영시 시스템 안정성 검증
```

### 4.2 JMeter를 이용한 성능 테스트

#### 테스트 시나리오 설계

```xml
<?xml version="1.0" encoding="UTF-8"?>
<jmeterTestPlan version="1.2">
  <hashTree>
    <TestPlan guiclass="TestPlanGui" testclass="TestPlan" testname="Mail System Performance Test">
      <!-- 메일 발송 시나리오 -->
      <ThreadGroup guiclass="ThreadGroupGui" testclass="ThreadGroup" testname="메일 발송 부하 테스트">
        <stringProp name="ThreadGroup.num_threads">1000</stringProp>
        <stringProp name="ThreadGroup.ramp_time">300</stringProp>
        <stringProp name="ThreadGroup.duration">1800</stringProp>

        <!-- HTTP 요청 설정 -->
        <HTTPSamplerProxy guiclass="HttpTestSampleGui" testclass="HTTPSamplerProxy" testname="Send Mail API">
          <stringProp name="HTTPSampler.domain">${__P(target.host,localhost)}</stringProp>
          <stringProp name="HTTPSampler.port">${__P(target.port,8080)}</stringProp>
          <stringProp name="HTTPSampler.path">/api/v1/mails</stringProp>
          <stringProp name="HTTPSampler.method">POST</stringProp>
          <stringProp name="HTTPSampler.postBodyRaw">
            {
              "subject": "성능 테스트 메일 ${__threadNum}",
              "content": "성능 테스트를 위한 메일입니다.",
              "recipients": ["test${__Random(1,1000)}@company.com"],
              "priority": "NORMAL"
            }
          </stringProp>
        </HTTPSamplerProxy>

        <!-- 성능 임계값 설정 -->
        <ResponseAssertion guiclass="AssertionGui" testclass="ResponseAssertion" testname="Response Time Assertion">
          <stringProp name="Assertion.test_field">Assertion.duration</stringProp>
          <stringProp name="Assertion.duration">5000</stringProp>
        </ResponseAssertion>
      </ThreadGroup>
    </TestPlan>
  </hashTree>
</jmeterTestPlan>
```

#### Gatling을 이용한 고급 성능 테스트

```scala
class MailSystemSimulation extends Simulation {

  val httpProtocol = http
    .baseUrl("https://mail.company.com")
    .acceptHeader("application/json")
    .contentTypeHeader("application/json")
    .authorizationHeader("Bearer ${jwt_token}")

  val sendMailScenario = scenario("메일 발송 시나리오")
    .exec(
      http("로그인")
        .post("/api/v1/auth/login")
        .body(StringBody("""{"email": "test@company.com", "password": "password"}"""))
        .check(jsonPath("$.token").saveAs("jwt_token"))
    )
    .pause(1)
    .exec(
      http("메일 발송")
        .post("/api/v1/mails")
        .body(ElFileBody("mail-request.json"))
        .check(status.is(201))
        .check(responseTimeInMillis.lte(2000))
    )
    .pause(2)
    .exec(
      http("메일함 조회")
        .get("/api/v1/mails/inbox")
        .check(status.is(200))
        .check(responseTimeInMillis.lte(1000))
    )

  setUp(
    sendMailScenario.inject(
      rampUsersPerSec(10) to 100 during (5.minutes),
      constantUsersPerSec(100) during (10.minutes),
      rampUsersPerSec(100) to 10 during (5.minutes)
    )
  ).protocols(httpProtocol)
   .assertions(
     global.responseTime.percentile3.lt(5000),
     global.responseTime.mean.lt(2000),
     global.successfulRequests.percent.gt(99)
   )
}
```

### 4.3 데이터베이스 성능 테스트

#### 대용량 데이터 성능 검증

```sql
-- 테스트 데이터 생성
INSERT INTO mail (subject, content, sender_email, recipient_emails, status, created_at)
SELECT
    'Performance Test Mail ' || seq,
    'This is a performance test mail content. ' || repeat('x', 1000),
    'sender' || (seq % 100) || '@company.com',
    ARRAY['recipient' || (seq % 10000) || '@company.com'],
    'SENT',
    NOW() - INTERVAL '1 day' * (seq % 365)
FROM generate_series(1, 10000000) AS seq;

-- 인덱스 성능 검증
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM mail
WHERE sender_email = 'test@company.com'
  AND created_at >= NOW() - INTERVAL '30 days'
ORDER BY created_at DESC
LIMIT 20;

-- 풀텍스트 검색 성능
EXPLAIN (ANALYZE, BUFFERS)
SELECT * FROM mail
WHERE to_tsvector('korean', subject || ' ' || content) @@ to_tsquery('korean', '중요 & 공지')
LIMIT 100;
```

## 5. 보안 테스트 절차

### 5.1 보안 테스트 영역

#### OWASP Top 10 기반 검증

1. **Injection (인젝션)**

   - SQL Injection
   - NoSQL Injection
   - LDAP Injection

2. **Broken Authentication (인증 실패)**

   - 세션 관리 취약점
   - 패스워드 정책
   - 다중 인증 우회

3. **Sensitive Data Exposure (민감 데이터 노출)**

   - 데이터 암호화
   - 전송 구간 보안
   - 로그 내 민감정보

4. **XML External Entities (XXE)**

   - XML 파서 보안
   - 외부 엔티티 참조

5. **Broken Access Control (접근 통제 실패)**
   - 권한 상승
   - 직접 객체 참조
   - CORS 정책

### 5.2 자동화된 보안 테스트

#### SAST (Static Application Security Testing)

```yaml
# .github/workflows/security-scan.yml
name: Security Scan
on:
  push:
    branches: [develop, main]
  pull_request:
    branches: [develop, main]

jobs:
  sast-scan:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v3

      - name: SonarQube Scan
        uses: sonarqube-quality-gate-action@master
        with:
          scanMetadataReportFile: target/sonar/report-task.txt
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}

      - name: SpotBugs Analysis
        run: ./gradlew spotbugsMain spotbugsTest

      - name: OWASP Dependency Check
        run: ./gradlew dependencyCheckAnalyze

      - name: Upload Security Reports
        uses: actions/upload-artifact@v3
        with:
          name: security-reports
          path: |
            build/reports/spotbugs/
            build/reports/dependency-check-report.html
```

#### DAST (Dynamic Application Security Testing)

```bash
#!/bin/bash
# security-test.sh

echo "Starting OWASP ZAP security scan..."

# ZAP Docker 컨테이너 실행
docker run -d --name zap \
  -u zap \
  -p 8080:8080 \
  -v $(pwd)/reports:/zap/wrk/:rw \
  owasp/zap2docker-stable \
  zap.sh -daemon -host 0.0.0.0 -port 8080

sleep 30

# 스파이더링 실행
docker exec zap \
  zap-cli -p 8080 spider http://mail.company.com

# Active Scan 실행
docker exec zap \
  zap-cli -p 8080 active-scan http://mail.company.com

# 리포트 생성
docker exec zap \
  zap-cli -p 8080 report -o /zap/wrk/security-report.html -f html

echo "Security scan completed. Report saved to reports/security-report.html"

# 컨테이너 정리
docker stop zap && docker rm zap
```

### 5.3 수동 보안 테스트

#### 인증 및 권한 테스트

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SecurityIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("인증되지 않은 사용자는 메일 API에 접근할 수 없어야 한다")
    void unauthorizedAccess_ShouldReturn401() {
        // Given
        MailRequest request = MailTestFixture.createMailRequest();

        // When
        ResponseEntity<String> response = restTemplate.postForEntity(
            "/api/v1/mails", request, String.class);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("다른 사용자의 메일에 접근할 수 없어야 한다")
    void unauthorizedMailAccess_ShouldReturn403() {
        // Given
        String userAToken = authenticateUser("userA@company.com");
        String userBToken = authenticateUser("userB@company.com");

        // userA가 메일 생성
        Long mailId = createMailAsUser(userAToken);

        // When - userB가 userA의 메일에 접근 시도
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(userBToken);
        HttpEntity<?> entity = new HttpEntity<>(headers);

        ResponseEntity<String> response = restTemplate.exchange(
            "/api/v1/mails/" + mailId,
            HttpMethod.GET,
            entity,
            String.class);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("SQL 인젝션 공격이 차단되어야 한다")
    void sqlInjectionAttempt_ShouldBeBlocked() {
        // Given
        String maliciousQuery = "test'; DROP TABLE mail; --";
        String token = authenticateUser("test@company.com");

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);

        // When
        ResponseEntity<String> response = restTemplate.exchange(
            "/api/v1/mails/search?keyword=" + maliciousQuery,
            HttpMethod.GET,
            new HttpEntity<>(headers),
            String.class);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        // 데이터베이스 테이블이 여전히 존재하는지 확인
        assertThat(mailRepository.count()).isGreaterThan(0);
    }
}
```

## 6. UAT (사용자 수용 테스트) 계획

### 6.1 UAT 전략

#### 사용자 그룹 분류

```
UAT 참여자 구성
├── Alpha Testing (내부 테스터) - 20명
│   ├── 개발팀 - 5명
│   ├── QA팀 - 5명
│   ├── IT운영팀 - 5명
│   └── 업무 사용자 - 5명
├── Beta Testing (실제 사용자) - 200명
│   ├── 각 부서 대표 사용자 - 100명
│   ├── 자회사 대표 사용자 - 50명
│   ├── 파워 유저 - 30명
│   └── 일반 사용자 - 20명
└── Production Pilot (제한적 배포) - 1000명
    └── 단계적 사용자 확대
```

#### UAT 단계별 목표

1. **Alpha Testing**: 기능 완성도 검증
2. **Beta Testing**: 사용성 및 안정성 검증
3. **Production Pilot**: 실운영 환경 검증

### 6.2 사용자 시나리오 기반 테스트

#### 핵심 사용자 여정 (User Journey)

```
일반 사용자 시나리오
1. 시스템 로그인 (SSO)
   └── 조직도에서 사용자 검색
   └── 메일 작성
   └── 파일 첨부 (ECM 연동)
   └── 메일 발송
   └── 발송 확인

2. 메일 수신 및 처리
   └── 새 메일 알림 수신
   └── 메일 읽기
   └── 회신/전달
   └── 메일 분류/태그 지정
   └── 첨부파일 다운로드

3. 메일 관리
   └── 메일 검색
   └── 메일함 정리
   └── 임시저장 메일 관리
   └── 예약 메일 설정
```

#### 관리자 시나리오

```
관리자 사용자 시나리오
1. 사용자 관리
   └── 조직도 관리
   └── 사용자 권한 설정
   └── 대량 발송 권한 부여

2. 시스템 관리
   └── 통계 데이터 조회
   └── 사용자 활동 모니터링
   └── 시스템 설정 변경

3. 보안 관리
   └── DRM 정책 설정
   └── 메일 보안 등급 관리
   └── 접근 로그 확인
```

### 6.3 UAT 실행 계획

#### 테스트 환경 구성

```yaml
# UAT 환경 설정
environment:
  name: uat
  database:
    type: postgresql
    size: production-like
    data: anonymized-production-data

  infrastructure:
    servers: 3-tier-architecture
    load-balancer: enabled
    ssl: enabled
    monitoring: full-monitoring-stack

  integrations:
    sso: staging-ad-server
    ecm: uat-ecm-system
    drm: staging-drm-system

  users:
    alpha-testers: 20
    beta-testers: 200
    test-accounts: auto-generated
```

#### UAT 실행 절차

1. **환경 준비** (1주)

   - UAT 환경 구축
   - 테스트 데이터 준비
   - 사용자 계정 생성

2. **Alpha Testing** (2주)

   - 내부 테스터 교육
   - 기능별 세부 테스트
   - 버그 수정 및 재테스트

3. **Beta Testing** (4주)

   - 실제 사용자 온보딩
   - 일상 업무 시나리오 실행
   - 사용성 피드백 수집

4. **Production Pilot** (4주)
   - 제한적 프로덕션 배포
   - 점진적 사용자 확대
   - 성능 및 안정성 모니터링

## 7. 테스트 환경 구성

### 7.1 환경별 구성 전략

#### 환경 분리 전략

```
환경 구성 체계
├── Development (DEV)
│   ├── 개발자 로컬 환경
│   ├── 개발 서버 (CI/CD 연동)
│   └── 단위/통합 테스트 실행
├── Testing (TEST)
│   ├── QA 전용 테스트 환경
│   ├── 자동화 테스트 실행
│   └── 성능 테스트 환경
├── Staging (STG)
│   ├── 프로덕션 유사 환경
│   ├── UAT 실행 환경
│   └── 최종 통합 테스트
└── Production (PROD)
    ├── 실제 운영 환경
    ├── Blue-Green 배포
    └── 카나리 배포 지원
```

#### 테스트 데이터베이스 전략

```sql
-- 테스트 데이터베이스 구성
CREATE DATABASE workith_mail_test;
CREATE DATABASE workith_mail_integration_test;
CREATE DATABASE workith_mail_performance_test;

-- 테스트 데이터 자동 생성
CREATE OR REPLACE FUNCTION generate_test_users(user_count INTEGER)
RETURNS VOID AS $$
BEGIN
    INSERT INTO users (email, name, department, employee_id, status)
    SELECT
        'test_user_' || seq || '@company.com',
        'Test User ' || seq,
        'Department ' || ((seq % 10) + 1),
        'EMP' || LPAD(seq::TEXT, 6, '0'),
        'ACTIVE'
    FROM generate_series(1, user_count) AS seq;
END;
$$ LANGUAGE plpgsql;

-- 테스트 메일 데이터 생성
CREATE OR REPLACE FUNCTION generate_test_mails(mail_count INTEGER)
RETURNS VOID AS $$
BEGIN
    INSERT INTO mail (subject, content, sender_email, recipient_emails, status, created_at)
    SELECT
        'Test Mail ' || seq,
        'This is test mail content ' || seq,
        (SELECT email FROM users ORDER BY RANDOM() LIMIT 1),
        ARRAY[(SELECT email FROM users ORDER BY RANDOM() LIMIT 1)],
        (ARRAY['SENT', 'READ', 'UNREAD'])[floor(random() * 3) + 1]::mail_status,
        NOW() - INTERVAL '1 day' * floor(random() * 365)
    FROM generate_series(1, mail_count) AS seq;
END;
$$ LANGUAGE plpgsql;
```

### 7.2 테스트 자동화 인프라

#### Docker 기반 테스트 환경

```dockerfile
# Dockerfile.test
FROM openjdk:17-jdk-slim

WORKDIR /app

# 테스트 의존성 복사
COPY build.gradle settings.gradle ./
COPY gradle/ gradle/
COPY gradlew ./

# 의존성 다운로드
RUN ./gradlew dependencies --no-daemon

# 소스 코드 복사
COPY src/ src/

# 테스트 실행
CMD ["./gradlew", "test", "integrationTest", "--no-daemon"]
```

```yaml
# docker-compose.test.yml
version: "3.8"

services:
  app-test:
    build:
      context: .
      dockerfile: Dockerfile.test
    depends_on:
      - postgres-test
      - redis-test
    environment:
      - SPRING_PROFILES_ACTIVE=test
      - DATABASE_URL=jdbc:postgresql://postgres-test:5432/testdb
      - REDIS_URL=redis://redis-test:6379
    volumes:
      - ./build/reports:/app/build/reports

  postgres-test:
    image: postgres:14
    environment:
      POSTGRES_DB: testdb
      POSTGRES_USER: test
      POSTGRES_PASSWORD: test
    ports:
      - "5433:5432"
    volumes:
      - ./src/test/resources/schema.sql:/docker-entrypoint-initdb.d/01-schema.sql
      - ./src/test/resources/test-data.sql:/docker-entrypoint-initdb.d/02-test-data.sql

  redis-test:
    image: redis:7-alpine
    ports:
      - "6380:6379"

  wiremock:
    image: wiremock/wiremock:latest
    ports:
      - "8089:8080"
    volumes:
      - ./src/test/resources/wiremock:/home/wiremock
```

### 7.3 CI/CD 파이프라인 통합

#### GitHub Actions 워크플로우

```yaml
# .github/workflows/ci.yml
name: CI/CD Pipeline

on:
  push:
    branches: [develop, main]
  pull_request:
    branches: [develop, main]

env:
  JAVA_VERSION: "17"
  NODE_VERSION: "18"

jobs:
  unit-tests:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v3

      - name: Setup JDK
        uses: actions/setup-java@v3
        with:
          java-version: ${{ env.JAVA_VERSION }}
          distribution: "temurin"

      - name: Cache Gradle dependencies
        uses: actions/cache@v3
        with:
          path: |
            ~/.gradle/caches
            ~/.gradle/wrapper
          key: ${{ runner.os }}-gradle-${{ hashFiles('**/*.gradle*', '**/gradle-wrapper.properties') }}

      - name: Run unit tests
        run: ./gradlew test jacocoTestReport

      - name: Upload test results
        uses: actions/upload-artifact@v3
        if: always()
        with:
          name: test-results
          path: |
            build/reports/tests/
            build/reports/jacoco/

  integration-tests:
    runs-on: ubuntu-latest
    needs: unit-tests
    services:
      postgres:
        image: postgres:14
        env:
          POSTGRES_PASSWORD: test
          POSTGRES_DB: testdb
        options: >-
          --health-cmd pg_isready
          --health-interval 10s
          --health-timeout 5s
          --health-retries 5

      redis:
        image: redis:7
        options: >-
          --health-cmd "redis-cli ping"
          --health-interval 10s
          --health-timeout 5s
          --health-retries 5

    steps:
      - name: Checkout code
        uses: actions/checkout@v3

      - name: Setup JDK
        uses: actions/setup-java@v3
        with:
          java-version: ${{ env.JAVA_VERSION }}
          distribution: "temurin"

      - name: Run integration tests
        run: ./gradlew integrationTest
        env:
          SPRING_PROFILES_ACTIVE: test
          DATABASE_URL: jdbc:postgresql://postgres:5432/testdb

  security-scan:
    runs-on: ubuntu-latest
    needs: unit-tests
    steps:
      - name: Checkout code
        uses: actions/checkout@v3

      - name: OWASP Dependency Check
        uses: dependency-check/Dependency-Check_Action@main
        with:
          project: "workith-mail"
          path: "."
          format: "HTML"

      - name: Upload security report
        uses: actions/upload-artifact@v3
        with:
          name: security-report
          path: reports/

  performance-tests:
    runs-on: ubuntu-latest
    if: github.ref == 'refs/heads/develop'
    needs: [unit-tests, integration-tests]
    steps:
      - name: Checkout code
        uses: actions/checkout@v3

      - name: Setup JMeter
        run: |
          wget https://downloads.apache.org//jmeter/binaries/apache-jmeter-5.5.tgz
          tar -xzf apache-jmeter-5.5.tgz

      - name: Run performance tests
        run: |
          ./apache-jmeter-5.5/bin/jmeter -n -t src/test/jmeter/mail-performance-test.jmx \
            -l results/performance-results.jtl \
            -e -o results/performance-report

      - name: Upload performance results
        uses: actions/upload-artifact@v3
        with:
          name: performance-results
          path: results/
```

## 8. 테스트 데이터 관리

### 8.1 테스트 데이터 전략

#### 데이터 분류 및 관리

```
테스트 데이터 분류
├── Static Test Data (정적 테스트 데이터)
│   ├── 기준 데이터 (부서, 직급 코드)
│   ├── 설정 데이터 (시스템 설정값)
│   └── 마스터 데이터 (사용자, 조직)
├── Dynamic Test Data (동적 테스트 데이터)
│   ├── 트랜잭션 데이터 (메일, 첨부파일)
│   ├── 로그 데이터 (접근 로그, 감사 로그)
│   └── 임시 데이터 (세션, 캐시)
└── Synthetic Test Data (합성 테스트 데이터)
    ├── 대용량 성능 테스트 데이터
    ├── 경계값 테스트 데이터
    └── 예외 상황 테스트 데이터
```

#### 개인정보 보호 전략

```java
@Component
public class TestDataAnonymizer {

    private final Faker faker = new Faker(new Locale("ko"));

    public User anonymizeUser(User originalUser) {
        return User.builder()
            .id(originalUser.getId())
            .email(generateFakeEmail())
            .name(faker.name().fullName())
            .department(faker.company().name())
            .employeeId(generateFakeEmployeeId())
            .phoneNumber(faker.phoneNumber().phoneNumber())
            .status(originalUser.getStatus())
            .createdAt(originalUser.getCreatedAt())
            .build();
    }

    public Mail anonymizeMail(Mail originalMail) {
        return Mail.builder()
            .id(originalMail.getId())
            .subject(anonymizeSubject(originalMail.getSubject()))
            .content(faker.lorem().paragraph())
            .senderEmail(generateFakeEmail())
            .recipientEmails(generateFakeEmailList())
            .status(originalMail.getStatus())
            .createdAt(originalMail.getCreatedAt())
            .build();
    }

    private String generateFakeEmail() {
        return faker.internet().emailAddress().replaceAll("\\.", "_") + "@testcompany.com";
    }

    private String anonymizeSubject(String originalSubject) {
        // 말머리는 유지하고 내용만 익명화
        if (originalSubject.startsWith("[중요]")) {
            return "[중요] " + faker.lorem().sentence();
        }
        if (originalSubject.startsWith("[공지]")) {
            return "[공지] " + faker.lorem().sentence();
        }
        return faker.lorem().sentence();
    }
}
```

### 8.2 테스트 데이터 생성 자동화

#### Test Data Builder 패턴

```java
public class MailTestDataBuilder {

    private String subject = "기본 테스트 메일";
    private String content = "기본 테스트 내용";
    private String senderEmail = "sender@test.com";
    private List<String> recipientEmails = List.of("recipient@test.com");
    private MailStatus status = MailStatus.SENT;
    private MailPriority priority = MailPriority.NORMAL;
    private LocalDateTime createdAt = LocalDateTime.now();
    private List<Attachment> attachments = new ArrayList<>();

    public static MailTestDataBuilder mail() {
        return new MailTestDataBuilder();
    }

    public MailTestDataBuilder withSubject(String subject) {
        this.subject = subject;
        return this;
    }

    public MailTestDataBuilder withImportantPriority() {
        this.priority = MailPriority.HIGH;
        this.subject = "[중요] " + this.subject;
        return this;
    }

    public MailTestDataBuilder withMultipleRecipients(int count) {
        this.recipientEmails = IntStream.range(1, count + 1)
            .mapToObj(i -> "recipient" + i + "@test.com")
            .collect(Collectors.toList());
        return this;
    }

    public MailTestDataBuilder withAttachment(String fileName, String contentType) {
        Attachment attachment = Attachment.builder()
            .fileName(fileName)
            .contentType(contentType)
            .fileSize(1024L)
            .ecmDocumentId("doc_" + UUID.randomUUID().toString())
            .build();
        this.attachments.add(attachment);
        return this;
    }

    public MailTestDataBuilder createdDaysAgo(int days) {
        this.createdAt = LocalDateTime.now().minusDays(days);
        return this;
    }

    public Mail build() {
        return Mail.builder()
            .subject(subject)
            .content(content)
            .senderEmail(senderEmail)
            .recipientEmails(recipientEmails)
            .status(status)
            .priority(priority)
            .createdAt(createdAt)
            .attachments(attachments)
            .build();
    }
}

// 사용 예시
@Test
void testMailWithAttachments() {
    // Given
    Mail testMail = MailTestDataBuilder.mail()
        .withImportantPriority()
        .withMultipleRecipients(5)
        .withAttachment("document.pdf", "application/pdf")
        .withAttachment("image.png", "image/png")
        .createdDaysAgo(7)
        .build();

    // When & Then
    // 테스트 로직
}
```

### 8.3 테스트 데이터 라이프사이클 관리

#### Database Cleaner 전략

```java
@TestExecutionListeners({
    TransactionalTestExecutionListener.class,
    DbUnitTestExecutionListener.class
})
@DatabaseSetup("classpath:test-dataset.xml")
@DatabaseTearDown(type = DatabaseOperation.DELETE_ALL, value = "classpath:cleanup-dataset.xml")
public class DatabaseTestBase {

    @Autowired
    private DatabaseCleaner databaseCleaner;

    @BeforeEach
    void setUp() {
        databaseCleaner.cleanDatabase();
        databaseCleaner.loadTestData();
    }

    @AfterEach
    void tearDown() {
        databaseCleaner.cleanDatabase();
    }
}

@Component
public class DatabaseCleaner {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public void cleanDatabase() {
        // 외래키 제약조건 일시 해제
        jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 0");

        // 테스트 테이블 정리 (의존성 순서 고려)
        List<String> tableNames = List.of(
            "mail_attachments",
            "mail_recipients",
            "mail",
            "user_groups",
            "users",
            "departments"
        );

        tableNames.forEach(tableName -> {
            jdbcTemplate.execute("TRUNCATE TABLE " + tableName);
        });

        // 외래키 제약조건 재설정
        jdbcTemplate.execute("SET FOREIGN_KEY_CHECKS = 1");
    }

    public void loadTestData() {
        // 기본 테스트 데이터 로드
        loadDepartments();
        loadUsers();
        loadTestMails();
    }

    private void loadDepartments() {
        String sql = "INSERT INTO departments (code, name, parent_code) VALUES " +
                    "('DEV', '개발팀', null), " +
                    "('QA', 'QA팀', null), " +
                    "('SALES', '영업팀', null)";
        jdbcTemplate.execute(sql);
    }

    private void loadUsers() {
        String sql = "INSERT INTO users (email, name, department_code, employee_id, status) VALUES " +
                    "('dev@test.com', '개발자', 'DEV', 'EMP001', 'ACTIVE'), " +
                    "('qa@test.com', 'QA담당자', 'QA', 'EMP002', 'ACTIVE'), " +
                    "('sales@test.com', '영업담당자', 'SALES', 'EMP003', 'ACTIVE')";
        jdbcTemplate.execute(sql);
    }
}
```

이 종합 테스트 계획은 메일 시스템의 품질을 보장하기 위한 체계적이고 실용적인 테스트 접근 방법을 제공합니다. 각 테스트 레벨에서 적절한 도구와 기법을 활용하여 시스템의 신뢰성과 성능을 검증할 수 있습니다.
