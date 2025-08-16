# 시스템 통합 설계 문서

## 개요

본 문서는 기업용 메일 시스템의 외부 시스템 통합을 위한 설계 사양을 정의합니다. 10,000명 규모의 사용자를 지원하며, SSO 인증, ECM 시스템, DRM 시스템 등 핵심 엔터프라이즈 시스템과의 통합을 다룹니다.

## 1. SSO 인증 통합

### 1.1 SSO 아키텍처

#### SAML 2.0 기반 SSO

- **표준 프로토콜**: SAML 2.0 IdP-SP 모델
- **Identity Provider**: 기업 ActiveDirectory/LDAP
- **Service Provider**: 메일 시스템
- **인증 플로우**: SP-initiated SSO

#### SSO 통합 컴포넌트

```
[Active Directory]
        ↓ SAML 2.0
[ADFS/Azure AD] (IdP)
        ↓ SAML Assertion
[메일시스템 SSO 모듈] (SP)
        ↓ JWT Token
[메일 애플리케이션]
```

### 1.2 인증 흐름 설계

#### 자동 로그인 프로세스

1. 사용자가 메일 시스템 접근
2. 미인증 상태 감지시 IdP로 리디렉션
3. IdP에서 사용자 인증 수행
4. SAML Response를 SP로 전송
5. SP에서 SAML Assertion 검증
6. JWT 토큰 생성 및 세션 생성
7. 메일 시스템 대시보드로 리디렉션

#### 세션 관리 규칙

- **중복 로그인 방지**: Redis 기반 세션 저장소
- **세션 만료**: 8시간 (설정 가능)
- **동시 접속 제한**: 1세션/사용자
- **신규 로그인시 기존 세션 만료**

### 1.3 구현 사양

#### SAML 설정

```xml
<!-- SAML SP 메타데이터 -->
<EntityDescriptor entityID="workith-mail-sp">
  <SPSSODescriptor
    AuthnRequestsSigned="true"
    protocolSupportEnumeration="urn:oasis:names:tc:SAML:2.0:protocol">

    <AssertionConsumerService
      Binding="urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST"
      Location="https://mail.company.com/saml/acs"
      index="1" isDefault="true"/>

  </SPSSODescriptor>
</EntityDescriptor>
```

#### JWT 토큰 구조

```json
{
  "sub": "employee_id",
  "name": "사용자명",
  "email": "user@company.com",
  "department": "부서코드",
  "role": ["MAIL_USER", "ADMIN"],
  "iat": 1609459200,
  "exp": 1609488000
}
```

## 2. ECM(문서자산화) 시스템 통합

### 2.1 ECM 연동 아키텍처

#### 파일 첨부 통합 모델

- **하이브리드 방식**: 링크 첨부 + 물리적 첨부 병행
- **기본 정책**: 임직원간 메일은 링크 첨부
- **예외 처리**: 외부 메일은 물리적 첨부

```
[메일 작성화면]
     ↓ 파일 선택
[ECM 업로드 API]
     ↓ 파일 저장
[ECM 파일 저장소]
     ↓ 링크 생성
[메일 본문에 링크 삽입]
```

### 2.2 ECM API 통합 사양

#### 파일 업로드 API

```http
POST /api/v1/documents/upload
Authorization: Bearer {jwt-token}
Content-Type: multipart/form-data

{
  "file": <binary>,
  "metadata": {
    "sender": "employee_id",
    "mailId": "mail_uuid",
    "category": "MAIL_ATTACHMENT"
  }
}

Response:
{
  "documentId": "doc_12345",
  "downloadUrl": "https://ecm.company.com/download/doc_12345",
  "viewUrl": "https://ecm.company.com/view/doc_12345",
  "expireAt": "2024-01-01T00:00:00Z"
}
```

#### 파일 접근 권한 관리

- **권한 기반**: 발송자, 수신자, 참조자만 접근
- **만료 정책**: 메일 보관 기간과 연동
- **다운로드 로그**: 접근 이력 추적

### 2.3 파일 첨부 워크플로우

#### 링크 방식 첨부 (기본)

1. 사용자가 파일 첨부 선택
2. ECM 시스템에 파일 업로드
3. 문서 ID 및 접근 링크 반환
4. 메일 본문에 링크 삽입
5. 수신자 권한 ECM에 등록

#### 물리적 파일 첨부 (선택)

1. 관리자/사용자 설정으로 물리적 첨부 선택
2. 파일을 메일 서버에 직접 첨부
3. 전통적인 MIME 첨부 방식 사용

## 3. DRM 시스템 통합

### 3.1 DRM 연동 요구사항 분석

#### DRM 보호 대상

- **메일 본문**: 중요도 높은 메일 내용
- **첨부파일**: 기밀 문서 및 이미지
- **메일 인쇄**: PDF 출력시 워터마크 적용

#### 통합 지점 식별

1. **메일 작성시**: 중요도 설정에 따른 DRM 정책 적용
2. **메일 수신시**: DRM 보호 콘텐츠 복호화
3. **파일 다운로드시**: DRM 래핑된 파일 제공
4. **메일 인쇄시**: 워터마크 및 사용자 정보 삽입

### 3.2 DRM 통합 아키텍처

```
[메일 시스템] ↔ [DRM SDK] ↔ [DRM 서버]
     ↓
[정책 엔진]
     ↓
[암호화/복호화 모듈]
```

#### DRM API 연동 사양

```java
// DRM 정책 적용
@Service
public class DrmIntegrationService {

    @Autowired
    private DrmSdk drmSdk;

    public MailContent applyDrmPolicy(MailContent content, DrmPolicy policy) {
        if (policy.isProtected()) {
            content.setBody(drmSdk.encrypt(content.getBody(), policy));
            content.getAttachments().forEach(file -> {
                drmSdk.wrapFile(file, policy);
            });
        }
        return content;
    }
}
```

### 3.3 DRM 정책 설계

#### 보안 등급별 정책

- **일반**: DRM 미적용
- **대외비**: 복사 금지, 인쇄 제한
- **기밀**: 복사/인쇄/편집 금지, 화면캡처 방지

#### 메일 분류 및 자동 정책 적용

- **제목 키워드**: [중요], [기밀] 등 말머리 기반
- **첨부파일 확장자**: .xlsx, .docx 등 오피스 문서
- **발송자 부서**: 법무팀, 경영진 등 특정 조직

## 4. 외부 시스템 API 및 웹훅

### 4.1 REST API 설계

#### API 아키텍처

- **API Gateway**: Spring Cloud Gateway
- **인증**: JWT Bearer Token
- **버전 관리**: URL Path 기반 (/api/v1/)
- **문서화**: OpenAPI 3.0 (Swagger)

#### 핵심 API 엔드포인트

##### 메일 발송 API

```http
POST /api/v1/mails/send
Authorization: Bearer {jwt-token}
Content-Type: application/json

{
  "from": "sender@company.com",
  "to": ["recipient1@company.com", "recipient2@company.com"],
  "cc": ["cc@company.com"],
  "bcc": ["bcc@company.com"],
  "subject": "[공지] 시스템 점검 안내",
  "body": "메일 내용...",
  "attachments": ["doc_12345", "doc_67890"],
  "priority": "HIGH",
  "readReceipt": true
}
```

##### 메일함 조회 API

```http
GET /api/v1/mails/inbox?page=0&size=20&sort=receivedAt,desc
Authorization: Bearer {jwt-token}

Response:
{
  "content": [
    {
      "id": "mail_uuid",
      "from": "sender@company.com",
      "subject": "메일 제목",
      "receivedAt": "2024-01-01T09:00:00Z",
      "read": false,
      "important": true
    }
  ],
  "totalElements": 150,
  "totalPages": 8
}
```

### 4.2 웹훅 시스템

#### 웹훅 이벤트 유형

- **메일 수신**: `mail.received`
- **메일 읽음**: `mail.read`
- **메일 회신**: `mail.replied`
- **파일 다운로드**: `attachment.downloaded`

#### 웹훅 페이로드 구조

```json
{
  "eventType": "mail.received",
  "timestamp": "2024-01-01T09:00:00Z",
  "data": {
    "mailId": "mail_uuid",
    "from": "sender@company.com",
    "to": ["recipient@company.com"],
    "subject": "메일 제목"
  },
  "signature": "sha256=hash_value"
}
```

#### 웹훅 구현 사양

- **전송 방식**: HTTP POST
- **재시도 정책**: 지수 백오프 (최대 3회)
- **서명 검증**: HMAC-SHA256
- **타임아웃**: 30초

## 5. 메시지 큐 아키텍처

### 5.1 알림 시스템 설계

#### 메시지 큐 구성

```
[메일 이벤트] → [Apache Kafka] → [알림 서비스] → [사용자]
                     ↓
              [이벤트 저장소]
```

#### Kafka 토픽 구조

- **mail-events**: 메일 관련 모든 이벤트
- **notification-requests**: 알림 요청
- **webhook-events**: 외부 시스템 웹훅 이벤트

### 5.2 알림 서비스 구현

#### 알림 채널

- **실시간 푸시**: WebSocket/Server-Sent Events
- **이메일 알림**: SMTP 전송
- **모바일 푸시**: FCM/APNS
- **알림봇**: Slack/Teams 연동

#### 알림 정책 엔진

```java
@Component
public class NotificationPolicyEngine {

    public List<NotificationChannel> determineChannels(
            MailEvent event, UserPreferences preferences) {

        List<NotificationChannel> channels = new ArrayList<>();

        if (event.isImportant() || preferences.isRealTimeEnabled()) {
            channels.add(NotificationChannel.WEBSOCKET);
        }

        if (preferences.isEmailNotificationEnabled()) {
            channels.add(NotificationChannel.EMAIL);
        }

        return channels;
    }
}
```

### 5.3 이벤트 드리븐 아키텍처

#### 이벤트 소싱 패턴

- **이벤트 저장**: 모든 메일 이벤트 순차 저장
- **상태 재구성**: 이벤트로부터 메일함 상태 복원
- **감사 로그**: 이벤트 기반 사용자 활동 추적

#### 메시지 처리 보장

- **At-least-once 전송**: Kafka 메시지 중복 처리 방지
- **Dead Letter Queue**: 처리 실패 메시지 별도 관리
- **Circuit Breaker**: 외부 시스템 장애 대응

## 6. 통합 패턴 및 모범 사례

### 6.1 통합 패턴

#### API Gateway 패턴

- **단일 진입점**: 모든 외부 API 호출 중앙화
- **횡단 관심사**: 인증, 로깅, 모니터링, 캐싱
- **라우팅**: 서비스별 요청 분산

#### Event-Driven 패턴

- **비동기 통신**: 시스템간 느슨한 결합
- **이벤트 발행/구독**: Kafka 기반 메시지 브로커
- **보상 트랜잭션**: Saga 패턴으로 분산 트랜잭션 관리

#### Circuit Breaker 패턴

- **장애 전파 방지**: 외부 시스템 장애시 빠른 실패
- **자동 복구**: 주기적 헬스체크로 회로 복원
- **Fallback 메커니즘**: 대체 응답 제공

### 6.2 보안 모범 사례

#### API 보안

- **OAuth 2.0/JWT**: 토큰 기반 인증/인가
- **Rate Limiting**: API 호출 제한으로 DoS 방지
- **Input Validation**: 모든 입력값 검증 및 Sanitization

#### 데이터 암호화

- **전송 암호화**: TLS 1.3 적용
- **저장 암호화**: AES-256 데이터 암호화
- **키 관리**: HSM 또는 AWS KMS 활용

### 6.3 성능 최적화

#### 캐싱 전략

- **다계층 캐싱**: Redis (L1) + CDN (L2)
- **캐시 무효화**: 이벤트 기반 선택적 무효화
- **캐시 워밍**: 주요 데이터 미리 로드

#### 데이터베이스 최적화

- **읽기 복제본**: 조회 성능 향상
- **연결 풀링**: HikariCP 연결 풀 최적화
- **쿼리 최적화**: 인덱스 및 실행계획 분석

### 6.4 모니터링 및 관측 가능성

#### 메트릭 수집

- **애플리케이션 메트릭**: Micrometer + Prometheus
- **인프라 메트릭**: Node Exporter
- **비즈니스 메트릭**: 메일 발송량, 사용자 활동

#### 로깅 전략

- **구조화된 로그**: JSON 형태 로그 출력
- **중앙집중식 로그**: ELK Stack (Elasticsearch, Logstash, Kibana)
- **분산 추적**: Sleuth + Zipkin

#### 알람 정책

- **SLA 기반**: 응답시간, 에러율, 가용성
- **비즈니스 임계값**: 메일 발송 실패율, 로그인 실패율
- **예측적 알람**: 트렌드 분석 기반 조기 경고

## 7. 구현 로드맵

### Phase 1: 기본 통합 (2개월)

- SSO 인증 통합
- 기본 REST API 구현
- 메일 발송/수신 기능

### Phase 2: 파일 통합 (1개월)

- ECM 시스템 연동
- 하이브리드 첨부 방식 구현

### Phase 3: 고급 기능 (2개월)

- DRM 시스템 통합
- 웹훅 및 이벤트 시스템
- 알림 서비스 구현

### Phase 4: 최적화 (1개월)

- 성능 튜닝
- 모니터링 시스템 구축
- 보안 강화

이 통합 설계 문서는 메일 시스템이 기업의 핵심 시스템들과 안전하고 효율적으로 연동될 수 있도록 하는 청사진을 제공합니다.
