# 개발 가이드라인

## 개요

본 문서는 기업용 메일 시스템 개발을 위한 표준화된 가이드라인을 제공합니다. 10,000명 사용자를 지원하는 대규모 시스템의 코드 품질, 유지보수성, 확장성을 보장하기 위한 개발 원칙과 실무 지침을 다룹니다.

## 1. 코드 구조 및 구성

### 1.1 프로젝트 구조

#### Multi-Module Maven 프로젝트

```
workith-mail/
├── mail-domain/          # 도메인 모델 및 비즈니스 로직
├── mail-application/     # 애플리케이션 서비스 계층
├── mail-infrastructure/  # 인프라스트럭처 계층
├── mail-interfaces/      # 인터페이스 계층 (Controller, API)
├── mail-common/          # 공통 유틸리티 및 설정
├── mail-batch/           # 배치 작업
└── mail-integration/     # 외부 시스템 통합
```

#### 패키지 명명 규칙

- **기본 패키지**: `com.workith.mail`
- **도메인별 패키지**: `com.workith.mail.{domain}`
- **계층별 하위 패키지**:
  - `controller` - REST API 컨트롤러
  - `service` - 애플리케이션 서비스
  - `repository` - 데이터 접근 계층
  - `dto` - 데이터 전송 객체
  - `entity` - JPA 엔티티
  - `config` - 설정 클래스

### 1.2 아키텍처 패턴

#### Hexagonal Architecture (Port & Adapter)

```
[External Systems] ← [Adapters] ← [Ports] ← [Domain] → [Ports] → [Adapters] → [Infrastructure]
```

#### 계층별 역할

- **Domain Layer**: 비즈니스 로직, 엔티티, 도메인 서비스
- **Application Layer**: 유스케이스, 애플리케이션 서비스, DTO
- **Infrastructure Layer**: 데이터베이스, 외부 API, 메시징
- **Interface Layer**: REST API, 웹 컨트롤러, 이벤트 핸들러

### 1.3 의존성 규칙

#### Dependency Inversion Principle

- 상위 계층은 하위 계층에 의존하지 않음
- 인터페이스를 통한 의존성 주입
- Spring Framework의 IoC 컨테이너 활용

```java
// 올바른 의존성 구조
@Service
public class MailApplicationService {

    private final MailRepository mailRepository;      // 인터페이스 의존
    private final NotificationPort notificationPort;  // 포트 의존

    public MailApplicationService(MailRepository mailRepository,
                                  NotificationPort notificationPort) {
        this.mailRepository = mailRepository;
        this.notificationPort = notificationPort;
    }
}
```

## 2. Java/Spring Boot 코딩 표준

### 2.1 명명 규칙

#### 클래스 명명

- **Entity**: `Mail`, `User`, `Department`
- **DTO**: `MailRequestDto`, `UserResponseDto`
- **Service**: `MailService`, `UserManagementService`
- **Repository**: `MailRepository`, `UserRepository`
- **Controller**: `MailController`, `UserController`
- **Exception**: `MailNotFoundException`, `InvalidUserException`

#### 메서드 명명

- **조회**: `findById()`, `findByEmail()`, `getUserList()`
- **생성**: `createMail()`, `registerUser()`
- **수정**: `updateMailStatus()`, `modifyUser()`
- **삭제**: `deleteMail()`, `removeUser()`
- **검증**: `validateEmail()`, `isValidUser()`

### 2.2 코드 스타일

#### Java Code Conventions

```java
// 클래스 정의
@Entity
@Table(name = "mail")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
@Getter
public class Mail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String subject;

    @Lob
    private String content;

    @Enumerated(EnumType.STRING)
    private MailStatus status;

    @CreationTimestamp
    private LocalDateTime createdAt;

    // 비즈니스 메서드
    public void markAsRead() {
        this.status = MailStatus.READ;
    }

    public boolean isImportant() {
        return this.subject.startsWith("[중요]");
    }
}
```

#### Spring Boot 애노테이션 순서

```java
@RestController
@RequestMapping("/api/v1/mails")
@Validated
@Slf4j
@RequiredArgsConstructor
public class MailController {

    private final MailApplicationService mailService;

    @GetMapping("/{mailId}")
    @PreAuthorize("hasRole('MAIL_USER')")
    public ResponseEntity<MailResponseDto> getMail(
            @PathVariable @NotNull Long mailId,
            @AuthenticationPrincipal UserPrincipal principal) {
        // 메서드 구현
    }
}
```

### 2.3 예외 처리

#### 계층별 예외 처리 전략

```java
// 도메인 예외
@Getter
public class MailDomainException extends RuntimeException {
    private final ErrorCode errorCode;

    public MailDomainException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}

// 글로벌 예외 핸들러
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(MailNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMailNotFound(MailNotFoundException e) {
        log.warn("메일을 찾을 수 없습니다: {}", e.getMessage());

        ErrorResponse error = ErrorResponse.builder()
            .code("MAIL_NOT_FOUND")
            .message("요청한 메일을 찾을 수 없습니다")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error);
    }
}
```

### 2.4 Spring Boot 설정 원칙

#### Configuration 클래스 구조

```java
@Configuration
@EnableJpaRepositories(basePackages = "com.workith.mail.infrastructure.repository")
@EnableScheduling
@EnableAsync
public class DatabaseConfiguration {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.primary")
    public DataSourceProperties primaryDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    public DataSource primaryDataSource() {
        return primaryDataSourceProperties()
            .initializeDataSourceBuilder()
            .type(HikariDataSource.class)
            .build();
    }
}
```

#### Properties 관리

```yaml
# application.yml
workith:
  mail:
    smtp:
      host: ${SMTP_HOST:localhost}
      port: ${SMTP_PORT:587}
      username: ${SMTP_USERNAME:}
      password: ${SMTP_PASSWORD:}
    storage:
      max-attachment-size: ${MAX_ATTACHMENT_SIZE:50MB}
      temp-directory: ${TEMP_DIR:/tmp/mail}
    security:
      jwt:
        secret: ${JWT_SECRET:}
        expiration: ${JWT_EXPIRATION:28800}
```

## 3. REST API 설계 규칙

### 3.1 RESTful API 원칙

#### Resource 기반 URL 설계

```
GET    /api/v1/mails              # 메일 목록 조회
POST   /api/v1/mails              # 메일 발송
GET    /api/v1/mails/{mailId}     # 특정 메일 조회
PUT    /api/v1/mails/{mailId}     # 메일 수정 (전체)
PATCH  /api/v1/mails/{mailId}     # 메일 부분 수정
DELETE /api/v1/mails/{mailId}     # 메일 삭제

# 중첩 리소스
GET    /api/v1/mails/{mailId}/attachments
POST   /api/v1/mails/{mailId}/replies
GET    /api/v1/users/{userId}/mailboxes
```

#### HTTP 상태 코드 표준

- **200 OK**: 성공적인 조회/수정
- **201 Created**: 리소스 생성 성공
- **204 No Content**: 삭제 성공
- **400 Bad Request**: 잘못된 요청
- **401 Unauthorized**: 인증 실패
- **403 Forbidden**: 권한 없음
- **404 Not Found**: 리소스 없음
- **409 Conflict**: 중복 생성 시도
- **500 Internal Server Error**: 서버 오류

### 3.2 API Response 표준화

#### 성공 응답 구조

```json
{
  "success": true,
  "data": {
    "id": "12345",
    "subject": "메일 제목",
    "content": "메일 내용",
    "createdAt": "2024-01-01T09:00:00Z"
  },
  "message": "메일이 성공적으로 발송되었습니다",
  "timestamp": "2024-01-01T09:00:00Z"
}
```

#### 오류 응답 구조

```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_FAILED",
    "message": "입력값 검증에 실패했습니다",
    "details": [
      {
        "field": "subject",
        "message": "제목은 필수입니다"
      }
    ]
  },
  "timestamp": "2024-01-01T09:00:00Z"
}
```

### 3.3 API 버전 관리

#### URL Path 기반 버전 관리

```java
@RequestMapping("/api/v1/mails")
public class MailControllerV1 {
    // v1 API 구현
}

@RequestMapping("/api/v2/mails")
public class MailControllerV2 {
    // v2 API 구현
}
```

#### 버전별 호환성 정책

- **Major Version**: 호환성 깨는 변경 (v1 → v2)
- **Minor Version**: 하위 호환성 유지 변경 (v1.1 → v1.2)
- **Patch Version**: 버그 수정 (v1.1.0 → v1.1.1)

### 3.4 API 문서화

#### OpenAPI 3.0 애노테이션

```java
@Operation(summary = "메일 발송", description = "새로운 메일을 작성하고 발송합니다")
@ApiResponses(value = {
    @ApiResponse(responseCode = "201", description = "메일 발송 성공",
        content = @Content(schema = @Schema(implementation = MailResponseDto.class))),
    @ApiResponse(responseCode = "400", description = "잘못된 요청",
        content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
})
@PostMapping
public ResponseEntity<MailResponseDto> sendMail(
        @RequestBody @Valid MailRequestDto request,
        @AuthenticationPrincipal UserPrincipal principal) {
    // 구현
}
```

## 4. 데이터베이스 접근 패턴

### 4.1 JPA 및 Spring Data JPA

#### Repository 인터페이스 설계

```java
@Repository
public interface MailRepository extends JpaRepository<Mail, Long>,
                                       MailCustomRepository {

    // 쿼리 메서드
    List<Mail> findByRecipientEmailAndStatusOrderByCreatedAtDesc(
        String recipientEmail, MailStatus status);

    @Query("SELECT m FROM Mail m WHERE m.subject LIKE %:keyword% " +
           "AND m.createdAt BETWEEN :startDate AND :endDate")
    Page<Mail> findBySubjectKeywordAndDateRange(
        @Param("keyword") String keyword,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate,
        Pageable pageable);

    // 네이티브 쿼리 (성능 최적화 필요시)
    @Query(value = "SELECT * FROM mail m " +
                   "WHERE MATCH(m.subject, m.content) AGAINST(?1 IN NATURAL LANGUAGE MODE)",
           nativeQuery = true)
    List<Mail> findByFullTextSearch(String searchText);
}
```

#### Custom Repository 구현

```java
@Repository
@RequiredArgsConstructor
public class MailCustomRepositoryImpl implements MailCustomRepository {

    private final JPAQueryFactory queryFactory;

    @Override
    public List<MailStatisticsDto> getMailStatistics(LocalDate startDate, LocalDate endDate) {
        return queryFactory
            .select(Projections.constructor(MailStatisticsDto.class,
                mail.createdAt.as("date"),
                mail.count().as("totalCount"),
                mail.status.when(MailStatus.READ).then(1).otherwise(0).sum().as("readCount")))
            .from(mail)
            .where(mail.createdAt.between(startDate.atStartOfDay(), endDate.atTime(23, 59, 59)))
            .groupBy(mail.createdAt.castToNum(Integer.class))
            .orderBy(mail.createdAt.asc())
            .fetch();
    }
}
```

### 4.2 트랜잭션 관리

#### 서비스 레이어 트랜잭션

```java
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MailService {

    private final MailRepository mailRepository;
    private final NotificationService notificationService;

    @Transactional
    public MailResponseDto sendMail(MailRequestDto request, String senderEmail) {
        // 메일 엔티티 생성
        Mail mail = Mail.builder()
            .subject(request.getSubject())
            .content(request.getContent())
            .senderEmail(senderEmail)
            .recipientEmails(request.getRecipients())
            .status(MailStatus.SENT)
            .build();

        // 메일 저장
        Mail savedMail = mailRepository.save(mail);

        // 비동기 알림 발송 (별도 트랜잭션)
        notificationService.sendMailNotification(savedMail);

        return MailResponseDto.from(savedMail);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateMailStatus(Long mailId, MailStatus status) {
        Mail mail = mailRepository.findById(mailId)
            .orElseThrow(() -> new MailNotFoundException("메일을 찾을 수 없습니다: " + mailId));

        mail.updateStatus(status);
    }
}
```

### 4.3 성능 최적화

#### N+1 문제 해결

```java
@Entity
public class Mail {
    @OneToMany(mappedBy = "mail", fetch = FetchType.LAZY)
    private List<Attachment> attachments = new ArrayList<>();
}

// Repository에서 페치 조인 사용
@Query("SELECT DISTINCT m FROM Mail m " +
       "LEFT JOIN FETCH m.attachments " +
       "WHERE m.id IN :mailIds")
List<Mail> findMailsWithAttachments(@Param("mailIds") List<Long> mailIds);
```

#### 배치 조회 최적화

```java
@Repository
public class MailBatchRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public List<Mail> findMailsInBatches(List<Long> mailIds, int batchSize) {
        List<Mail> result = new ArrayList<>();

        for (int i = 0; i < mailIds.size(); i += batchSize) {
            List<Long> batch = mailIds.subList(i, Math.min(i + batchSize, mailIds.size()));
            List<Mail> batchResult = entityManager
                .createQuery("SELECT m FROM Mail m WHERE m.id IN :ids", Mail.class)
                .setParameter("ids", batch)
                .getResultList();
            result.addAll(batchResult);
        }

        return result;
    }
}
```

## 5. 에러 처리 및 로깅 표준

### 5.1 구조화된 로깅

#### Logback 설정

```xml
<!-- logback-spring.xml -->
<configuration>
    <include resource="org/springframework/boot/logging/logback/defaults.xml"/>

    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder class="net.logstash.logback.encoder.LoggingEventCompositeJsonEncoder">
            <providers>
                <timestamp/>
                <logLevel/>
                <loggerName/>
                <message/>
                <mdc/>
                <arguments/>
                <stackTrace/>
            </providers>
        </encoder>
    </appender>

    <appender name="FILE" class="ch.qos.logback.core.rolling.RollingFileAppender">
        <file>logs/workith-mail.log</file>
        <rollingPolicy class="ch.qos.logback.core.rolling.TimeBasedRollingPolicy">
            <fileNamePattern>logs/workith-mail.%d{yyyy-MM-dd}.%i.gz</fileNamePattern>
            <maxFileSize>100MB</maxFileSize>
            <maxHistory>30</maxHistory>
        </rollingPolicy>
        <encoder class="net.logstash.logback.encoder.LoggingEventCompositeJsonEncoder">
            <providers>
                <timestamp/>
                <logLevel/>
                <loggerName/>
                <message/>
                <mdc/>
            </providers>
        </encoder>
    </appender>

    <logger name="com.workith.mail" level="INFO"/>
    <logger name="org.springframework.security" level="DEBUG"/>

    <root level="INFO">
        <appender-ref ref="STDOUT"/>
        <appender-ref ref="FILE"/>
    </root>
</configuration>
```

#### 로깅 표준 사용법

```java
@Service
@Slf4j
public class MailService {

    public MailResponseDto sendMail(MailRequestDto request, String senderEmail) {
        // 구조화된 로깅
        MDC.put("operation", "sendMail");
        MDC.put("senderEmail", senderEmail);
        MDC.put("recipientCount", String.valueOf(request.getRecipients().size()));

        log.info("메일 발송 시작 - 제목: {}, 수신자 수: {}",
                request.getSubject(), request.getRecipients().size());

        try {
            Mail savedMail = processMail(request, senderEmail);

            log.info("메일 발송 완료 - mailId: {}, 소요시간: {}ms",
                    savedMail.getId(), getProcessingTime());

            return MailResponseDto.from(savedMail);

        } catch (Exception e) {
            log.error("메일 발송 실패 - 에러: {}", e.getMessage(), e);
            throw new MailSendException("메일 발송에 실패했습니다", e);
        } finally {
            MDC.clear();
        }
    }
}
```

### 5.2 에러 코드 체계

#### 에러 코드 정의

```java
@Getter
@AllArgsConstructor
public enum ErrorCode {

    // 공통 에러 (1000~1999)
    INVALID_INPUT_VALUE(1000, "입력값이 올바르지 않습니다"),
    UNAUTHORIZED_ACCESS(1001, "인증이 필요합니다"),
    ACCESS_DENIED(1002, "권한이 없습니다"),

    // 메일 관련 에러 (2000~2999)
    MAIL_NOT_FOUND(2000, "메일을 찾을 수 없습니다"),
    MAIL_SEND_FAILED(2001, "메일 발송에 실패했습니다"),
    ATTACHMENT_TOO_LARGE(2002, "첨부파일 크기가 너무 큽니다"),
    RECIPIENT_LIMIT_EXCEEDED(2003, "수신자 수가 제한을 초과했습니다"),

    // 사용자 관리 에러 (3000~3999)
    USER_NOT_FOUND(3000, "사용자를 찾을 수 없습니다"),
    DUPLICATE_EMAIL(3001, "이미 존재하는 이메일입니다"),

    // 시스템 에러 (9000~9999)
    INTERNAL_SERVER_ERROR(9000, "내부 서버 오류가 발생했습니다"),
    DATABASE_ERROR(9001, "데이터베이스 오류가 발생했습니다");

    private final int code;
    private final String message;
}
```

### 5.3 메트릭 및 모니터링

#### Micrometer 메트릭 수집

```java
@Service
@RequiredArgsConstructor
public class MailMetricsService {

    private final MeterRegistry meterRegistry;
    private final Counter mailSentCounter;
    private final Timer mailProcessingTimer;

    @PostConstruct
    public void initializeMetrics() {
        this.mailSentCounter = Counter.builder("mail.sent.count")
            .description("발송된 메일 수")
            .tag("type", "total")
            .register(meterRegistry);

        this.mailProcessingTimer = Timer.builder("mail.processing.time")
            .description("메일 처리 소요 시간")
            .register(meterRegistry);
    }

    public void recordMailSent(String mailType) {
        mailSentCounter.increment(Tags.of("type", mailType));
    }

    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }
}
```

## 6. 테스트 요구사항 및 커버리지 목표

### 6.1 테스트 전략

#### 테스트 피라미드

```
     [E2E Tests]      - 5%
    [Integration Tests] - 15%
   [Unit Tests]         - 80%
```

#### 테스트 커버리지 목표

- **전체 코드 커버리지**: 최소 80%
- **핵심 비즈니스 로직**: 95% 이상
- **Controller 계층**: 90% 이상
- **Service 계층**: 95% 이상
- **Repository 계층**: 85% 이상

### 6.2 단위 테스트

#### JUnit 5 및 Mockito 사용

```java
@ExtendWith(MockitoExtension.class)
class MailServiceTest {

    @Mock
    private MailRepository mailRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private MailService mailService;

    @Test
    @DisplayName("메일 발송 시 정상적으로 메일이 저장되고 알림이 발송되어야 한다")
    void sendMail_ShouldSaveMailAndSendNotification() {
        // Given
        MailRequestDto request = MailRequestDto.builder()
            .subject("테스트 메일")
            .content("테스트 내용")
            .recipients(List.of("recipient@test.com"))
            .build();

        String senderEmail = "sender@test.com";

        Mail expectedMail = Mail.builder()
            .id(1L)
            .subject(request.getSubject())
            .content(request.getContent())
            .senderEmail(senderEmail)
            .status(MailStatus.SENT)
            .build();

        when(mailRepository.save(any(Mail.class))).thenReturn(expectedMail);

        // When
        MailResponseDto result = mailService.sendMail(request, senderEmail);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getSubject()).isEqualTo("테스트 메일");
        assertThat(result.getStatus()).isEqualTo(MailStatus.SENT);

        verify(mailRepository, times(1)).save(any(Mail.class));
        verify(notificationService, times(1)).sendMailNotification(expectedMail);
    }

    @Test
    @DisplayName("존재하지 않는 메일 조회 시 예외가 발생해야 한다")
    void getMail_WithNonExistentId_ShouldThrowException() {
        // Given
        Long nonExistentId = 999L;
        when(mailRepository.findById(nonExistentId)).thenReturn(Optional.empty());

        // When & Then
        assertThatThrownBy(() -> mailService.getMail(nonExistentId))
            .isInstanceOf(MailNotFoundException.class)
            .hasMessage("메일을 찾을 수 없습니다: " + nonExistentId);
    }
}
```

### 6.3 통합 테스트

#### Spring Boot Test Slices 활용

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class MailRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:14")
            .withDatabaseName("test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private MailRepository mailRepository;

    @Test
    @DisplayName("키워드와 날짜 범위로 메일 검색이 정상 작동해야 한다")
    void findBySubjectKeywordAndDateRange_ShouldReturnCorrectResults() {
        // Given
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime yesterday = now.minusDays(1);
        LocalDateTime tomorrow = now.plusDays(1);

        Mail mail1 = createMail("중요한 공지사항", now);
        Mail mail2 = createMail("일반 메일", yesterday);
        Mail mail3 = createMail("또 다른 공지", tomorrow);

        entityManager.persistAndFlush(mail1);
        entityManager.persistAndFlush(mail2);
        entityManager.persistAndFlush(mail3);

        Pageable pageable = PageRequest.of(0, 10);

        // When
        Page<Mail> result = mailRepository.findBySubjectKeywordAndDateRange(
            "공지", yesterday, tomorrow, pageable);

        // Then
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent())
            .extracting(Mail::getSubject)
            .containsExactlyInAnyOrder("중요한 공지사항", "또 다른 공지");
    }

    private Mail createMail(String subject, LocalDateTime createdAt) {
        return Mail.builder()
            .subject(subject)
            .content("테스트 내용")
            .senderEmail("test@test.com")
            .createdAt(createdAt)
            .status(MailStatus.SENT)
            .build();
    }
}
```

### 6.4 웹 계층 테스트

#### MockMvc를 이용한 API 테스트

```java
@WebMvcTest(MailController.class)
@Import(SecurityConfig.class)
class MailControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MailApplicationService mailService;

    @Test
    @WithMockUser(username = "test@test.com", roles = "MAIL_USER")
    @DisplayName("메일 발송 API는 유효한 요청에 대해 201 상태코드를 반환해야 한다")
    void sendMail_WithValidRequest_ShouldReturn201() throws Exception {
        // Given
        MailRequestDto request = MailRequestDto.builder()
            .subject("테스트 메일")
            .content("테스트 내용")
            .recipients(List.of("recipient@test.com"))
            .build();

        MailResponseDto response = MailResponseDto.builder()
            .id(1L)
            .subject("테스트 메일")
            .status(MailStatus.SENT)
            .createdAt(LocalDateTime.now())
            .build();

        when(mailService.sendMail(any(MailRequestDto.class), eq("test@test.com")))
            .thenReturn(response);

        // When & Then
        mockMvc.perform(post("/api/v1/mails")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpected(jsonPath("$.success").value(true))
                .andExpected(jsonPath("$.data.id").value(1))
                .andExpected(jsonPath("$.data.subject").value("테스트 메일"))
                .andExpected(jsonPath("$.data.status").value("SENT"));

        verify(mailService, times(1)).sendMail(any(MailRequestDto.class), eq("test@test.com"));
    }

    @Test
    @WithMockUser(username = "test@test.com", roles = "MAIL_USER")
    @DisplayName("필수 필드가 누락된 요청에 대해 400 상태코드를 반환해야 한다")
    void sendMail_WithInvalidRequest_ShouldReturn400() throws Exception {
        // Given
        MailRequestDto invalidRequest = MailRequestDto.builder()
            .content("제목이 없는 메일")
            .recipients(List.of("recipient@test.com"))
            .build(); // subject가 누락됨

        // When & Then
        mockMvc.perform(post("/api/v1/mails")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpected(jsonPath("$.success").value(false))
                .andExpected(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }
}
```

## 7. Git 워크플로우 및 브랜칭 전략

### 7.1 Git Flow 전략

#### 브랜치 구조

```
main
├── develop
│   ├── feature/MAIL-123-send-mail-api
│   ├── feature/MAIL-124-attachment-system
│   └── feature/MAIL-125-notification-service
├── release/v1.0.0
└── hotfix/MAIL-999-critical-bug-fix
```

#### 브랜치 명명 규칙

- **Feature 브랜치**: `feature/MAIL-{JIRA번호}-{간단한-설명}`
- **Release 브랜치**: `release/v{major}.{minor}.{patch}`
- **Hotfix 브랜치**: `hotfix/MAIL-{JIRA번호}-{간단한-설명}`
- **Bugfix 브랜치**: `bugfix/MAIL-{JIRA번호}-{간단한-설명}`

### 7.2 커밋 메시지 규칙

#### Conventional Commits 규칙

```
<type>[optional scope]: <description>

[optional body]

[optional footer(s)]
```

#### 커밋 타입

- **feat**: 새로운 기능 추가
- **fix**: 버그 수정
- **docs**: 문서 수정
- **style**: 코드 스타일 변경 (포매팅, 세미콜론 추가 등)
- **refactor**: 코드 리팩토링
- **test**: 테스트 추가 또는 수정
- **chore**: 빌드 프로세스 또는 도구 변경

#### 커밋 메시지 예제

```
feat(mail): 메일 발송 API 구현

- REST API 엔드포인트 추가
- 첨부파일 업로드 지원
- 수신자 유효성 검증 로직 구현

Closes MAIL-123
```

### 7.3 브랜치 보호 규칙

#### Pull Request 요구사항

- **최소 리뷰어**: 2명 (시니어 개발자 1명 포함)
- **CI 검증**: 모든 테스트 통과 필수
- **코드 커버리지**: 80% 이상 유지
- **충돌 해결**: 최신 develop 브랜치와 merge 후 PR 생성

#### 자동화된 검증

```yaml
# .github/workflows/pr-validation.yml
name: PR Validation
on:
  pull_request:
    branches: [develop, main]

jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout
        uses: actions/checkout@v3

      - name: Setup JDK 17
        uses: actions/setup-java@v3
        with:
          java-version: "17"
          distribution: "temurin"

      - name: Run Tests
        run: ./gradlew clean test jacocoTestReport

      - name: Check Coverage
        run: ./gradlew jacocoTestCoverageVerification

      - name: SonarQube Analysis
        run: ./gradlew sonarqube
```

## 8. 코드 리뷰 프로세스

### 8.1 리뷰 체크리스트

#### 기능적 검토

- [ ] 요구사항이 정확히 구현되었는가?
- [ ] 예외 상황이 적절히 처리되었는가?
- [ ] 보안 취약점이 없는가?
- [ ] 성능상 문제가 없는가?

#### 코드 품질 검토

- [ ] 코딩 컨벤션을 준수했는가?
- [ ] 의미있는 변수/메서드명을 사용했는가?
- [ ] 중복 코드가 없는가?
- [ ] 적절한 추상화 레벨을 유지했는가?

#### 테스트 검토

- [ ] 핵심 로직에 대한 테스트가 작성되었는가?
- [ ] 예외 상황에 대한 테스트가 포함되었는가?
- [ ] 테스트가 실제로 의도한 동작을 검증하는가?

### 8.2 리뷰 가이드라인

#### 리뷰어 가이드

- **건설적 피드백**: 개선 방향을 제시하며 구체적인 예시 포함
- **우선순위 표시**: MUST/SHOULD/CONSIDER로 중요도 구분
- **코드 컨텍스트**: 단순 지적보다는 이유와 대안 제시

#### 리뷰 코멘트 예시

```
MUST: 이 메서드는 null을 반환할 수 있어 NullPointerException 위험이 있습니다.
Optional<Mail>을 반환하거나 예외를 던지는 것을 고려해보세요.

SHOULD: 이 로직이 복잡해 보입니다. 별도 메서드로 추출하면 가독성이 개선될 것 같습니다.
예: extractValidRecipients(), validateMailContent()

CONSIDER: Lombok @Builder 패턴을 사용하면 객체 생성 코드가 더 깔끔해질 것 같습니다.
```

### 8.3 품질 게이트

#### 자동화된 품질 검사

- **정적 분석**: SonarQube, SpotBugs
- **코드 스타일**: Checkstyle, PMD
- **보안 검사**: OWASP Dependency Check
- **라이선스 검사**: License Maven Plugin

#### 수동 검토 포인트

- **아키텍처 일관성**: 레이어간 의존성 규칙 준수
- **비즈니스 로직**: 도메인 규칙의 정확한 구현
- **API 설계**: RESTful 원칙 및 일관성
- **데이터베이스 설계**: 정규화 및 성능 고려

이 개발 가이드라인은 전체 개발팀이 일관된 코드 품질과 개발 프로세스를 유지할 수 있도록 하는 기준을 제공합니다. 지속적인 개선을 통해 더 나은 코드베이스를 만들어 나가겠습니다.
