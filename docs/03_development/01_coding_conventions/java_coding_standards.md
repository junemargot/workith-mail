# Java 코딩 표준

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **적용 범위**: 백엔드 Java 프로젝트 (Spring Boot)

## 1. 일반 원칙

### 1.1 기본 원칙

- **가독성**: 코드는 읽기 쉽고 이해하기 쉬워야 합니다
- **일관성**: 프로젝트 전체에서 일관된 스타일을 유지합니다
- **단순성**: 복잡한 코드보다 단순하고 명확한 코드를 선호합니다
- **유지보수성**: 변경과 확장이 용이한 구조를 지향합니다

### 1.2 준수 표준

- **Google Java Style Guide** 기반
- **Spring Boot Best Practices**
- **Clean Code 원칙**
- **SOLID 원칙**

## 2. 파일 구조 및 패키지

### 2.1 패키지 명명 규칙

```java
// 올바른 패키지 구조
com.workith.mail.auth.controller
com.workith.mail.auth.service
com.workith.mail.auth.repository
com.workith.mail.auth.domain
com.workith.mail.auth.dto
com.workith.mail.auth.config
com.workith.mail.auth.exception

// 잘못된 예시
com.workith.mail.Auth.Controller  // 대문자 사용 금지
com.workith.mail.auth.controllers // 복수형 사용 금지
```

### 2.2 프로젝트 구조

```
src/main/java/com/workith/mail/
├── auth/                          # 인증 모듈
│   ├── controller/               # REST 컨트롤러
│   ├── service/                  # 비즈니스 로직
│   ├── repository/               # 데이터 접근
│   ├── domain/                   # 도메인 엔티티
│   ├── dto/                      # 데이터 전송 객체
│   ├── config/                   # 설정 클래스
│   └── exception/                # 예외 클래스
├── mail/                          # 메일 모듈
├── user/                          # 사용자 모듈
├── file/                          # 파일 모듈
├── common/                        # 공통 모듈
│   ├── config/                   # 공통 설정
│   ├── exception/                # 공통 예외
│   ├── util/                     # 유틸리티
│   └── constant/                 # 상수
└── Application.java               # 메인 클래스
```

### 2.3 파일 헤더

```java
/**
 * 사용자 인증 컨트롤러
 *
 * SSO 로그인, 토큰 관리, 세션 처리를 담당합니다.
 *
 * @author 홍길동
 * @since 1.0
 */
package com.workith.mail.auth.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.web.bind.annotation.RestController;

import com.workith.mail.auth.dto.LoginRequest;
import com.workith.mail.auth.service.AuthService;
import com.workith.mail.common.response.ApiResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
```

## 3. 명명 규칙

### 3.1 클래스 명명

```java
// 올바른 클래스명
public class UserAuthController { }
public class MailMessageService { }
public class UserRepository { }
public class LoginRequestDto { }
public class UserNotFoundException extends RuntimeException { }

// 잘못된 클래스명
public class userController { }      // 소문자 시작
public class User_Service { }        // 언더스코어 사용
public class UserControllerImpl { }  // Impl 접미사 사용 금지
```

### 3.2 메서드 명명

```java
// 올바른 메서드명 - 동사로 시작
public User findUserById(Long id) { }
public void saveUser(User user) { }
public boolean isUserActive(Long userId) { }
public List<User> getUsersByDepartment(String department) { }

// 조건 확인 메서드
public boolean hasPermission(String permission) { }
public boolean canAccessResource(String resource) { }

// Builder 패턴 메서드
public UserBuilder withName(String name) { }
public UserBuilder withEmail(String email) { }

// 잘못된 메서드명
public User user(Long id) { }           // 동사 없음
public void SaveUser(User user) { }     // 대문자 시작
public boolean is_active(Long id) { }   // 언더스코어 사용
```

### 3.3 변수 명명

```java
// 올바른 변수명
private String userName;
private List<MailMessage> messageList;
private LocalDateTime createdAt;
private boolean isActive;
private int maxRetryCount;

// 상수
public static final String DEFAULT_ENCODING = "UTF-8";
public static final int MAX_RETRY_COUNT = 3;
private static final Logger logger = LoggerFactory.getLogger(UserService.class);

// 잘못된 변수명
private String user_name;        // 언더스코어 사용
private String userName_;        // 마지막 언더스코어
private String UserName;         // 대문자 시작
private List<MailMessage> list;  // 의미 없는 이름
```

### 3.4 패키지 및 디렉터리 명명

```java
// 올바른 패키지명
com.workith.mail.auth.controller
com.workith.mail.user.service.impl
com.workith.mail.common.util

// 잘못된 패키지명
com.workith.mail.Auth.Controller  // 대문자
com.workith.mail.authController   // camelCase
com.workith.mail.auth_controller  // 언더스코어
```

## 4. 코드 포맷팅

### 4.1 들여쓰기 및 공백

```java
// 4칸 들여쓰기 사용
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User findUser(Long id) {
        if (id == null) {
            throw new IllegalArgumentException("ID는 null일 수 없습니다");
        }

        return userRepository.findById(id)
            .orElseThrow(() -> new UserNotFoundException("사용자를 찾을 수 없습니다: " + id));
    }
}
```

### 4.2 중괄호 스타일 (K&R 스타일)

```java
// 올바른 중괄호 스타일
public class UserService {
    public void processUser(User user) {
        if (user.isActive()) {
            processActiveUser(user);
        } else {
            processInactiveUser(user);
        }
    }
}

// 잘못된 중괄호 스타일
public class UserService
{
    public void processUser(User user)
    {
        if (user.isActive())
        {
            processActiveUser(user);
        }
        else
        {
            processInactiveUser(user);
        }
    }
}
```

### 4.3 라인 길이

```java
// 한 줄 최대 120자
public UserResponse createUser(String name, String email, String department,
                             String position, boolean isActive) {
    // 긴 파라미터는 적절히 줄바꿈
    return UserResponse.builder()
        .name(name)
        .email(email)
        .department(department)
        .position(position)
        .isActive(isActive)
        .createdAt(LocalDateTime.now())
        .build();
}

// 메서드 체이닝 시 줄바꿈
List<User> activeUsers = users.stream()
    .filter(User::isActive)
    .filter(user -> user.getDepartment().equals("개발팀"))
    .sorted(Comparator.comparing(User::getName))
    .collect(Collectors.toList());
```

## 5. 클래스 설계

### 5.1 클래스 구조 순서

```java
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Slf4j
public class UserController {

    // 1. 상수
    private static final String DEFAULT_PAGE_SIZE = "20";

    // 2. 필드
    private final UserService userService;
    private final UserMapper userMapper;

    // 3. 생성자 (Lombok @RequiredArgsConstructor 사용 시 생략)

    // 4. 공개 메서드 (API 엔드포인트)
    @GetMapping("/{id}")
    public ApiResponse<UserResponse> getUser(@PathVariable Long id) {
        User user = userService.findById(id);
        UserResponse response = userMapper.toResponse(user);
        return ApiResponse.success(response);
    }

    // 5. 내부 메서드 (private)
    private void validateRequest(UserRequest request) {
        // 검증 로직
    }

    // 6. 내부 클래스 (필요한 경우)
    private static class ValidationResult {
        private final boolean isValid;
        private final String message;

        // 생성자와 getter
    }
}
```

### 5.2 SOLID 원칙 적용

#### 5.2.1 단일 책임 원칙 (SRP)

```java
// 올바른 예 - 각 클래스가 하나의 책임만 가짐
@Service
@RequiredArgsConstructor
public class UserService {
    public User createUser(UserRequest request) {
        // 사용자 생성 로직만 담당
    }
}

@Service
@RequiredArgsConstructor
public class EmailService {
    public void sendWelcomeEmail(User user) {
        // 이메일 발송 로직만 담당
    }
}

// 잘못된 예 - 여러 책임을 가짐
@Service
public class UserService {
    public User createUser(UserRequest request) {
        // 사용자 생성
        User user = new User(request.getName(), request.getEmail());
        userRepository.save(user);

        // 이메일 발송 (다른 책임)
        sendWelcomeEmail(user);

        return user;
    }
}
```

#### 5.2.2 의존성 역전 원칙 (DIP)

```java
// 올바른 예 - 인터페이스에 의존
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;        // 인터페이스
    private final EmailSender emailSender;             // 인터페이스

    public void createUser(UserRequest request) {
        User user = new User(request.getName(), request.getEmail());
        userRepository.save(user);
        emailSender.sendWelcomeEmail(user);
    }
}

// 인터페이스 정의
public interface EmailSender {
    void sendWelcomeEmail(User user);
}

// 구현체
@Component
public class SmtpEmailSender implements EmailSender {
    @Override
    public void sendWelcomeEmail(User user) {
        // SMTP 이메일 발송 구현
    }
}
```

## 6. Spring Boot 특화 규칙

### 6.1 어노테이션 사용

```java
// Controller 레이어
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Validated
@Slf4j
public class UserController {

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ApiResponse<UserResponse> getUser(
            @PathVariable @Positive Long id) {
        // 구현
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> createUser(
            @RequestBody @Valid UserRequest request) {
        // 구현
    }
}

// Service 레이어
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class UserService {

    @Transactional
    public User createUser(UserRequest request) {
        // 구현
    }
}

// Repository 레이어
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    @Query("SELECT u FROM User u WHERE u.department = :department AND u.isActive = true")
    List<User> findActiveUsersByDepartment(@Param("department") String department);
}
```

### 6.2 Configuration 클래스

```java
@Configuration
@EnableJpaRepositories(basePackages = "com.workith.mail.*.repository")
@EnableConfigurationProperties({MailProperties.class, SecurityProperties.class})
@Slf4j
public class DatabaseConfig {

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.primary")
    public DataSource primaryDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.cache.enabled", havingValue = "true")
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager("users", "mailboxes");
    }
}
```

### 6.3 Properties 클래스

```java
@ConfigurationProperties(prefix = "app.mail")
@ConstructorBinding
@Getter
public class MailProperties {

    private final String host;
    private final int port;
    private final boolean ssl;
    private final Auth auth;

    public MailProperties(String host, int port, boolean ssl, Auth auth) {
        this.host = host;
        this.port = port;
        this.ssl = ssl;
        this.auth = auth;
    }

    @Getter
    public static class Auth {
        private final String username;
        private final String password;

        public Auth(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }
}
```

## 7. 예외 처리

### 7.1 커스텀 예외 정의

```java
// 기본 비즈니스 예외
public abstract class BusinessException extends RuntimeException {
    private final String code;

    protected BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    protected BusinessException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}

// 구체적인 예외 클래스들
public class UserNotFoundException extends BusinessException {
    public UserNotFoundException(String message) {
        super("USER_NOT_FOUND", message);
    }
}

public class MailboxFullException extends BusinessException {
    public MailboxFullException(String message) {
        super("MAILBOX_FULL", message);
    }
}
```

### 7.2 Global Exception Handler

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleBusinessException(BusinessException e) {
        log.warn("Business exception occurred: {}", e.getMessage());
        return ApiResponse.error(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Void> handleValidationException(MethodArgumentNotValidException e) {
        List<String> errors = e.getBindingResult()
            .getFieldErrors()
            .stream()
            .map(FieldError::getDefaultMessage)
            .collect(Collectors.toList());

        return ApiResponse.error("VALIDATION_FAILED", "입력값 검증에 실패했습니다", errors);
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Void> handleUnexpectedException(Exception e) {
        log.error("Unexpected exception occurred", e);
        return ApiResponse.error("INTERNAL_ERROR", "서버 내부 오류가 발생했습니다");
    }
}
```

## 8. 테스트 코드

### 8.1 테스트 클래스 구조

```java
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailSender emailSender;

    @InjectMocks
    private UserService userService;

    private User testUser;
    private UserRequest testRequest;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
            .id(1L)
            .name("홍길동")
            .email("hong@workith.com")
            .department("개발팀")
            .isActive(true)
            .build();

        testRequest = UserRequest.builder()
            .name("홍길동")
            .email("hong@workith.com")
            .department("개발팀")
            .build();
    }

    @Test
    @DisplayName("사용자 생성 성공")
    void createUser_Success() {
        // given
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        // when
        User result = userService.createUser(testRequest);

        // then
        assertThat(result)
            .isNotNull()
            .extracting(User::getName, User::getEmail)
            .containsExactly("홍길동", "hong@workith.com");

        verify(userRepository).save(any(User.class));
        verify(emailSender).sendWelcomeEmail(any(User.class));
    }

    @Test
    @DisplayName("존재하지 않는 사용자 조회 시 예외 발생")
    void findUser_NotFound_ThrowsException() {
        // given
        Long userId = 999L;
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> userService.findById(userId))
            .isInstanceOf(UserNotFoundException.class)
            .hasMessage("사용자를 찾을 수 없습니다: " + userId);
    }
}
```

### 8.2 통합 테스트

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(locations = "classpath:application-test.yml")
@Transactional
class UserControllerIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("사용자 생성 API 통합 테스트")
    void createUser_Integration_Success() {
        // given
        UserRequest request = UserRequest.builder()
            .name("김개발")
            .email("kim@workith.com")
            .department("개발팀")
            .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth("valid-jwt-token");

        HttpEntity<UserRequest> requestEntity = new HttpEntity<>(request, headers);

        // when
        ResponseEntity<ApiResponse<UserResponse>> response = restTemplate.exchange(
            "/api/v1/users",
            HttpMethod.POST,
            requestEntity,
            new ParameterizedTypeReference<ApiResponse<UserResponse>>() {}
        );

        // then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();

        UserResponse userResponse = response.getBody().getData();
        assertThat(userResponse)
            .extracting(UserResponse::getName, UserResponse::getEmail)
            .containsExactly("김개발", "kim@workith.com");

        // 데이터베이스 확인
        Optional<User> savedUser = userRepository.findByEmail("kim@workith.com");
        assertThat(savedUser).isPresent();
    }
}
```

## 9. 로깅

### 9.1 로깅 레벨 및 사용법

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;

    public User createUser(UserRequest request) {
        log.debug("사용자 생성 요청: {}", request);

        try {
            User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .build();

            User savedUser = userRepository.save(user);
            log.info("사용자 생성 완료: id={}, email={}", savedUser.getId(), savedUser.getEmail());

            return savedUser;

        } catch (DataIntegrityViolationException e) {
            log.error("사용자 생성 실패 - 중복된 이메일: {}", request.getEmail(), e);
            throw new DuplicateEmailException("이미 존재하는 이메일입니다: " + request.getEmail());
        } catch (Exception e) {
            log.error("사용자 생성 중 예상치 못한 오류 발생", e);
            throw new UserCreationException("사용자 생성에 실패했습니다");
        }
    }

    public User findById(Long id) {
        log.debug("사용자 조회: id={}", id);

        return userRepository.findById(id)
            .orElseThrow(() -> {
                log.warn("사용자를 찾을 수 없습니다: id={}", id);
                return new UserNotFoundException("사용자를 찾을 수 없습니다: " + id);
            });
    }
}
```

### 9.2 성능 로깅

```java
@Component
@Slf4j
public class PerformanceLoggingAspect {

    @Around("execution(* com.workith.mail.*.service.*.*(..))")
    public Object logExecutionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.currentTimeMillis();

        try {
            Object result = joinPoint.proceed();
            long executionTime = System.currentTimeMillis() - start;

            log.debug("메서드 실행 시간: {}.{} - {}ms",
                joinPoint.getSignature().getDeclaringType().getSimpleName(),
                joinPoint.getSignature().getName(),
                executionTime);

            return result;
        } catch (Exception e) {
            long executionTime = System.currentTimeMillis() - start;
            log.error("메서드 실행 실패: {}.{} - {}ms",
                joinPoint.getSignature().getDeclaringType().getSimpleName(),
                joinPoint.getSignature().getName(),
                executionTime, e);
            throw e;
        }
    }
}
```

## 10. 성능 고려사항

### 10.1 데이터베이스 액세스 최적화

```java
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // N+1 문제 해결을 위한 페치 조인
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.department WHERE u.id = :id")
    Optional<User> findByIdWithDepartment(@Param("id") Long id);

    // 배치 처리를 위한 in 쿼리
    @Query("SELECT u FROM User u WHERE u.id IN :ids")
    List<User> findByIdIn(@Param("ids") List<Long> ids);

    // 페이징 처리
    @Query(value = "SELECT u FROM User u WHERE u.department.name = :department",
           countQuery = "SELECT count(u) FROM User u WHERE u.department.name = :department")
    Page<User> findByDepartmentName(@Param("department") String department, Pageable pageable);
}

// 서비스에서 배치 처리 활용
@Service
@RequiredArgsConstructor
public class UserService {

    @Transactional
    public void updateUsersInBatch(List<UserRequest> requests) {
        List<Long> userIds = requests.stream()
            .map(UserRequest::getId)
            .collect(Collectors.toList());

        List<User> users = userRepository.findByIdIn(userIds);

        // 배치로 처리
        users.forEach(user -> {
            UserRequest request = findRequestById(requests, user.getId());
            user.updateFromRequest(request);
        });

        userRepository.saveAll(users);  // 배치 저장
    }
}
```

### 10.2 캐시 활용

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    @Cacheable(value = "users", key = "#id", unless = "#result == null")
    public User findById(Long id) {
        log.debug("캐시 미스 - DB에서 사용자 조회: id={}", id);
        return userRepository.findById(id)
            .orElseThrow(() -> new UserNotFoundException("사용자를 찾을 수 없습니다: " + id));
    }

    @CacheEvict(value = "users", key = "#user.id")
    public User updateUser(User user) {
        log.debug("사용자 캐시 무효화: id={}", user.getId());
        return userRepository.save(user);
    }

    @Cacheable(value = "departments", key = "#departmentName")
    public List<User> findUsersByDepartment(String departmentName) {
        return userRepository.findByDepartmentName(departmentName);
    }
}
```

## 11. 보안 코딩 가이드

### 11.1 입력 검증

```java
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Validated
public class UserController {

    @PostMapping
    public ApiResponse<UserResponse> createUser(
            @RequestBody @Valid UserRequest request) {

        // 추가 비즈니스 검증
        validateUserRequest(request);

        User user = userService.createUser(request);
        return ApiResponse.success(userMapper.toResponse(user));
    }

    private void validateUserRequest(UserRequest request) {
        // 이메일 도메인 검증
        if (!request.getEmail().endsWith("@workith.com")) {
            throw new InvalidEmailDomainException("회사 이메일만 사용 가능합니다");
        }

        // XSS 방지를 위한 HTML 태그 제거
        String sanitizedName = HtmlUtils.htmlEscape(request.getName());
        request.setName(sanitizedName);
    }
}

// DTO 검증 어노테이션
@Getter
@Setter
@Builder
public class UserRequest {

    @NotBlank(message = "이름은 필수입니다")
    @Size(min = 2, max = 50, message = "이름은 2-50자 사이여야 합니다")
    @Pattern(regexp = "^[가-힣a-zA-Z\\s]+$", message = "이름은 한글, 영문, 공백만 허용됩니다")
    private String name;

    @NotBlank(message = "이메일은 필수입니다")
    @Email(message = "올바른 이메일 형식이 아닙니다")
    @Size(max = 100, message = "이메일은 100자를 초과할 수 없습니다")
    private String email;

    @NotBlank(message = "부서는 필수입니다")
    private String department;
}
```

### 11.2 SQL 인젝션 방지

```java
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // 파라미터 바인딩 사용 (올바른 방법)
    @Query("SELECT u FROM User u WHERE u.name LIKE %:name%")
    List<User> findByNameContaining(@Param("name") String name);

    // 네이티브 쿼리에서도 파라미터 바인딩
    @Query(value = "SELECT * FROM users WHERE department = ?1 AND is_active = true",
           nativeQuery = true)
    List<User> findActiveUsersByDepartmentNative(String department);
}

// 동적 쿼리가 필요한 경우 Criteria API 사용
@Service
@RequiredArgsConstructor
public class UserQueryService {

    private final EntityManager entityManager;

    public List<User> findUsersWithDynamicConditions(UserSearchRequest request) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<User> query = cb.createQuery(User.class);
        Root<User> user = query.from(User.class);

        List<Predicate> predicates = new ArrayList<>();

        if (StringUtils.hasText(request.getName())) {
            predicates.add(cb.like(user.get("name"), "%" + request.getName() + "%"));
        }

        if (StringUtils.hasText(request.getDepartment())) {
            predicates.add(cb.equal(user.get("department"), request.getDepartment()));
        }

        query.select(user).where(cb.and(predicates.toArray(new Predicate[0])));

        return entityManager.createQuery(query).getResultList();
    }
}
```

## 12. 코드 리뷰 체크리스트

### 12.1 필수 체크 항목

- [ ] **명명 규칙**: 클래스, 메서드, 변수명이 의미를 명확히 전달하는가?
- [ ] **메서드 크기**: 메서드가 하나의 책임만 가지고 있는가? (15-20줄 이내 권장)
- [ ] **주석**: 코드 자체로 이해하기 어려운 부분에 적절한 주석이 있는가?
- [ ] **예외 처리**: 적절한 예외 처리가 구현되어 있는가?
- [ ] **테스트**: 주요 로직에 대한 단위 테스트가 작성되어 있는가?
- [ ] **로깅**: 적절한 로깅 레벨과 메시지가 사용되었는가?
- [ ] **성능**: N+1 문제 등 성능 이슈는 없는가?
- [ ] **보안**: 입력 검증, SQL 인젝션 방지 등 보안 고려사항이 반영되었는가?

### 12.2 Spring Boot 특화 체크 항목

- [ ] **어노테이션**: 적절한 Spring 어노테이션이 사용되었는가?
- [ ] **의존성 주입**: 생성자 주입을 사용하고 있는가?
- [ ] **트랜잭션**: 적절한 트랜잭션 처리가 구현되어 있는가?
- [ ] **설정**: 하드코딩된 값들이 Properties로 외부화되어 있는가?

## 13. IDE 설정 및 도구

### 13.1 IntelliJ IDEA 설정

```xml
<!-- .editorconfig -->
root = true

[*.java]
indent_style = space
indent_size = 4
end_of_line = lf
charset = utf-8
trim_trailing_whitespace = true
insert_final_newline = true
max_line_length = 120
```

### 13.2 Checkstyle 설정

```xml
<!-- checkstyle.xml -->
<?xml version="1.0"?>
<!DOCTYPE module PUBLIC
    "-//Checkstyle//DTD Checkstyle Configuration 1.3//EN"
    "https://checkstyle.org/dtds/configuration_1_3.dtd">

<module name="Checker">
    <module name="TreeWalker">
        <module name="NeedBraces"/>
        <module name="LeftCurly"/>
        <module name="RightCurly"/>
        <module name="WhitespaceAround"/>
        <module name="EmptyBlock"/>
        <module name="ConstantName"/>
        <module name="LocalFinalVariableName"/>
        <module name="LocalVariableName"/>
        <module name="MemberName"/>
        <module name="MethodName"/>
        <module name="PackageName"/>
        <module name="ParameterName"/>
        <module name="StaticVariableName"/>
        <module name="TypeName"/>
    </module>
</module>
```

### 13.3 Maven 플러그인 설정

```xml
<!-- pom.xml -->
<build>
    <plugins>
        <!-- Checkstyle 플러그인 -->
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-checkstyle-plugin</artifactId>
            <version>3.2.0</version>
            <configuration>
                <configLocation>checkstyle.xml</configLocation>
                <failOnViolation>true</failOnViolation>
            </configuration>
        </plugin>

        <!-- SpotBugs 플러그인 -->
        <plugin>
            <groupId>com.github.spotbugs</groupId>
            <artifactId>spotbugs-maven-plugin</artifactId>
            <version>4.7.3.0</version>
        </plugin>

        <!-- JaCoCo 코드 커버리지 -->
        <plugin>
            <groupId>org.jacoco</groupId>
            <artifactId>jacoco-maven-plugin</artifactId>
            <version>0.8.8</version>
            <executions>
                <execution>
                    <goals>
                        <goal>prepare-agent</goal>
                    </goals>
                </execution>
                <execution>
                    <id>report</id>
                    <phase>test</phase>
                    <goals>
                        <goal>report</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

---

**문서 작성자**: [개발팀 리드]
**문서 검토자**: [시니어 개발자], [아키텍트]  
**최종 승인자**: [CTO]
**다음 검토일**: 2024-11-14
**관련 문서**: JavaScript 코딩 표준, 코드 리뷰 가이드, 테스트 가이드
