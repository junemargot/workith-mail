# 시스템 아키텍처 설계서

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **상태**: 검토 중

## 1. 아키텍처 개요

### 1.1 아키텍처 원칙

- **확장성 (Scalability)**: 10,000명에서 20,000명으로 확장 가능
- **가용성 (Availability)**: 99.9% 가동률 보장
- **보안성 (Security)**: 다층 보안 구조 적용
- **성능 (Performance)**: 응답시간 목표 달성
- **유지보수성 (Maintainability)**: 마이크로서비스 기반 모듈화

### 1.2 아키텍처 스타일

- **마이크로서비스 아키텍처**: 서비스별 독립적 배포 및 확장
- **이벤트 드리븐 아키텍처**: 비동기 메시징을 통한 느슨한 결합
- **API-First 설계**: RESTful API를 통한 서비스 간 통신
- **클라우드 네이티브**: 컨테이너 기반 배포 및 운영

## 2. 전체 시스템 아키텍처

### 2.1 High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                         Client Layer                        │
├─────────────────┬─────────────────┬─────────────────────────┤
│   Web Browser   │  Desktop App    │     Admin Portal        │
│   (React.js)    │  (Electron)     │      (React.js)         │
└─────────────────┴─────────────────┴─────────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                      API Gateway                            │
│              (Kong / Spring Cloud Gateway)                  │
│        • 인증/인가  • 부하분산  • 요청라우팅  • 속도제한              │
└─────────────────────────────────────────────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                     Application Layer                       │
├─────────────────┬─────────────────┬─────────────────────────┤
│  Auth Service   │  Mail Service   │   User Service          │
│  (Spring Boot)  │  (Spring Boot)  │   (Spring Boot)         │
├─────────────────┼─────────────────┼─────────────────────────┤
│ Search Service  │  File Service   │   Admin Service         │
│ (Elasticsearch) │  (Spring Boot)  │   (Spring Boot)         │
├─────────────────┼─────────────────┼─────────────────────────┤
│ Notification    │  Integration    │   Analytics Service     │
│ Service         │  Service        │   (Spring Boot)         │
└─────────────────┴─────────────────┴─────────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                     Mail Engine Layer                       │
├──────────────────┬──────────────────┬───────────────────────┤
│   SMTP Server    │   POP3/IMAP      │    Mail Queue         │
│   (Postfix)      │   Server         │   (Apache Kafka)      │
│                  │   (Dovecot)      │                       │
└──────────────────┴──────────────────┴───────────────────────┘
                              │
┌─────────────────────────────────────────────────────────────┐
│                       Data Layer                            │
├─────────────────┬─────────────────┬─────────────────────────┤
│   Primary DB    │   Cache Layer   │    Elasticsearch        │
│  (PostgreSQL)   │     (Redis)     │       (Search)          │
├─────────────────┼─────────────────┼─────────────────────────┤
│   File Storage  │   Log Storage   │    Backup Storage       │
│  (MinIO)        │   (ELK Stack)   │      (S3/Tape)          │
└─────────────────┴─────────────────┴─────────────────────────┘
```

### 2.2 배포 아키텍처

```
┌─────────────────────────────────────────────────────────────┐
│                      PRODUCTION                             │
│  ┌─────────────────┐    ┌─────────────────┐                 │
│  │  Load Balancer  │    │  Load Balancer  │                 │
│  │   (HAProxy)     │    │   (HAProxy)     │                 │
│  │   Active        │    │   Standby       │                 │
│  └─────────────────┘    └─────────────────┘                 │
│           │                                                 │
│  ┌─────────────────────────────────────────┐                 │
│  │            Kubernetes Cluster           │                 │
│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐    │                 │
│  │  │ Node 1  │ │ Node 2  │ │ Node 3  │    │                 │
│  │  │(Master) │ │(Worker) │ │(Worker) │    │                 │
│  │  └─────────┘ └─────────┘ └─────────┘    │                 │
│  └─────────────────────────────────────────┘                 │
│           │                                                 │
│  ┌─────────────────────────────────────────┐                 │
│  │           Database Cluster              │                 │
│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐    │                 │
│  │  │PostgreSQL││PostgreSQL││ Redis   │    │                 │
│  │  │ Master   ││ Replica  ││Cluster  │    │                 │
│  │  └─────────┘ └─────────┘ └─────────┘    │                 │
│  └─────────────────────────────────────────┘                 │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│                    DISASTER RECOVERY                        │
│  ┌─────────────────────────────────────────┐                 │
│  │              DR Site                    │                 │
│  │  ┌─────────┐ ┌─────────┐ ┌─────────┐    │                 │
│  │  │ Web     │ │ App     │ │Database │    │                 │
│  │  │ Server  │ │ Server  │ │ Standby │    │                 │
│  │  └─────────┘ └─────────┘ └─────────┘    │                 │
│  └─────────────────────────────────────────┘                 │
└─────────────────────────────────────────────────────────────┘
```

## 3. 마이크로서비스 상세 설계

### 3.1 인증 서비스 (Authentication Service)

#### 3.1.1 서비스 개요

- **역할**: SSO 인증, JWT 토큰 관리, 세션 관리
- **기술 스택**: Spring Boot 3.x, Spring Security, Redis
- **데이터베이스**: Redis (세션), PostgreSQL (사용자 정보)

#### 3.1.2 API 엔드포인트

```yaml
Authentication_Service_API:
  Base_URL: /api/v1/auth

  Endpoints:
    - POST /login
      Description: SSO 로그인 처리
      Request: { sso_token, redirect_url }
      Response: { jwt_token, refresh_token, user_info }

    - POST /logout
      Description: 로그아웃 처리
      Request: { jwt_token }
      Response: { status, message }

    - POST /refresh
      Description: 토큰 갱신
      Request: { refresh_token }
      Response: { jwt_token, refresh_token }

    - GET /validate
      Description: 토큰 유효성 검증
      Request: Authorization Header
      Response: { valid, user_info, permissions }
```

#### 3.1.3 데이터 모델

```sql
-- Redis Session Data
session:user_id -> {
  jwt_token: string,
  refresh_token: string,
  last_activity: timestamp,
  client_info: json,
  ip_address: string
}

-- PostgreSQL User Data
users {
  id: uuid PRIMARY KEY,
  employee_id: string UNIQUE,
  email: string,
  name: string,
  department_id: uuid,
  role: enum,
  status: enum,
  created_at: timestamp,
  updated_at: timestamp
}
```

### 3.2 메일 코어 서비스 (Mail Core Service)

#### 3.2.1 서비스 개요

- **역할**: 메일 송수신, SMTP/POP3/IMAP 처리, 메일함 관리
- **기술 스택**: Spring Boot 3.x, Apache James, PostgreSQL
- **메시징**: Apache Kafka (비동기 메일 처리)

#### 3.2.2 서비스 구성

```yaml
Mail_Core_Components:
  SMTP_Server:
    Technology: Apache James / Postfix
    Port: 587 (STARTTLS), 465 (SSL)
    Authentication: SASL PLAIN

  POP3_Server:
    Technology: Apache James / Dovecot
    Port: 995 (SSL)
    Authentication: Plain

  IMAP_Server:
    Technology: Apache James / Dovecot
    Port: 993 (SSL)
    Authentication: Plain

  Mail_Processing_Engine:
    Technology: Spring Boot + Kafka
    Functions:
      - Mail routing
      - Spam filtering
      - Virus scanning
      - Rule processing
```

#### 3.2.3 API 엔드포인트

```yaml
Mail_Service_API:
  Base_URL: /api/v1/mail

  Endpoints:
    - GET /mailboxes
      Description: 사용자 메일함 목록 조회
      Response: [{ id, name, type, count, size }]

    - GET /mailboxes/{id}/messages
      Description: 메일함 내 메시지 목록
      Query_Params: { page, size, sort, filter }
      Response: { messages[], total, page_info }

    - GET /messages/{id}
      Description: 메시지 상세 조회
      Response: { id, subject, from, to, cc, bcc, body, attachments[], date }

    - POST /messages
      Description: 메시지 전송
      Request: { to[], cc[], bcc[], subject, body, attachments[], options }
      Response: { message_id, status }

    - PUT /messages/{id}/status
      Description: 메시지 상태 변경 (읽음/안읽음)
      Request: { status }
      Response: { success }

    - DELETE /messages/{id}
      Description: 메시지 삭제 (휴지통 이동)
      Response: { success }
```

#### 3.2.4 데이터 모델

```sql
-- 메일함 테이블
mailboxes {
  id: uuid PRIMARY KEY,
  user_id: uuid REFERENCES users(id),
  name: string,
  type: enum ('inbox', 'sent', 'drafts', 'trash', 'custom'),
  parent_id: uuid REFERENCES mailboxes(id),
  created_at: timestamp
}

-- 메시지 테이블
messages {
  id: uuid PRIMARY KEY,
  mailbox_id: uuid REFERENCES mailboxes(id),
  message_id: string UNIQUE, -- RFC 5322 Message-ID
  thread_id: uuid,
  subject: string,
  from_address: string,
  to_addresses: text[],
  cc_addresses: text[],
  bcc_addresses: text[],
  reply_to: string,
  body_text: text,
  body_html: text,
  priority: integer,
  flags: string[], -- \Seen, \Flagged, \Draft, \Answered
  size: integer,
  received_date: timestamp,
  sent_date: timestamp,
  created_at: timestamp
}

-- 첨부파일 테이블
attachments {
  id: uuid PRIMARY KEY,
  message_id: uuid REFERENCES messages(id),
  filename: string,
  original_name: string,
  content_type: string,
  size: integer,
  minio_object_key: string,   -- MinIO 객체 키
  minio_bucket: string,       -- MinIO 버킷명
  file_hash: string,          -- SHA-256 해시
  thumbnail_key: string,      -- 썸네일 객체 키
  migrated_to_minio: boolean DEFAULT false,
  migrated_at: timestamp,
  created_at: timestamp
}
```

### 3.3 사용자 관리 서비스 (User Management Service)

#### 3.3.1 서비스 개요

- **역할**: 조직도 관리, 사용자 검색, 그룹 관리
- **기술 스택**: Spring Boot 3.x, PostgreSQL, Redis (캐시)
- **연동**: LDAP/AD (조직도 동기화)

#### 3.3.2 API 엔드포인트

```yaml
User_Management_API:
  Base_URL: /api/v1/users

  Endpoints:
    - GET /organization
      Description: 조직도 전체 구조 조회
      Response: { tree_structure, departments[], users[] }

    - GET /search
      Description: 사용자 검색
      Query_Params: { q, department, position, type }
      Response: { users[], total }

    - GET /{id}/profile
      Description: 사용자 프로필 조회
      Response: { id, name, email, department, position, phone, photo }

    - GET /{id}/groups
      Description: 사용자 개인 그룹 목록
      Response: [{ id, name, member_count, created_at }]

    - POST /groups
      Description: 개인 그룹 생성
      Request: { name, description, members[] }
      Response: { group_id, status }
```

### 3.4 검색 서비스 (Search Service)

#### 3.4.1 서비스 개요

- **역할**: 통합 검색, 전문 검색, 검색 인덱싱
- **기술 스택**: Elasticsearch, Logstash, Spring Boot
- **인덱싱**: 실시간 메일/첨부파일 인덱싱

#### 3.4.2 검색 인덱스 구조

```json
{
  "mail_index": {
    "mappings": {
      "properties": {
        "message_id": { "type": "keyword" },
        "user_id": { "type": "keyword" },
        "subject": {
          "type": "text",
          "analyzer": "korean",
          "fields": { "keyword": { "type": "keyword" } }
        },
        "body": {
          "type": "text",
          "analyzer": "korean"
        },
        "from_address": { "type": "keyword" },
        "to_addresses": { "type": "keyword" },
        "attachments": {
          "properties": {
            "filename": { "type": "text", "analyzer": "korean" },
            "content": { "type": "text", "analyzer": "korean" }
          }
        },
        "sent_date": { "type": "date" },
        "received_date": { "type": "date" },
        "tags": { "type": "keyword" },
        "priority": { "type": "integer" },
        "flags": { "type": "keyword" }
      }
    }
  }
}
```

#### 3.4.3 검색 API

```yaml
Search_Service_API:
  Base_URL: /api/v1/search

  Endpoints:
    - POST /messages
      Description: 메일 통합 검색
      Request: {
        query: string,
        filters: {
          date_range: { from, to },
          from_address: string,
          to_address: string,
          has_attachments: boolean,
          priority: integer,
          tags: string[]
        },
        sort: { field, order },
        pagination: { page, size }
      }
      Response: {
        hits: message[],
        total: integer,
        aggregations: {},
        query_time: integer
      }
```

### 3.5 파일 관리 서비스 (File Management Service)

#### 3.5.1 서비스 개요

- **역할**: 첨부파일 처리, ECM 연동, 파일 스토리지 관리
- **기술 스택**: Spring Boot 3.x, MinIO, Apache Tika
- **스토리지**: MinIO 객체 스토리지 (Phase 1: 단일 노드, Phase 2: 클러스터)

#### 3.5.2 파일 처리 플로우

```mermaid
graph TD
    A[파일 업로드] --> B{파일 크기 검증}
    B -->|통과| C[바이러스 스캔]
    B -->|초과| D[오류 반환]
    C -->|안전| E[파일 분석]
    C -->|감염| D
    E --> F[메타데이터 추출]
    F --> G[썸네일 생성]
    G --> H[스토리지 저장]
    H --> I[인덱싱]
    I --> J[ECM 연동]
    J --> K[완료]
```

#### 3.5.3 API 엔드포인트

```yaml
File_Service_API:
  Base_URL: /api/v1/files

  Endpoints:
    - POST /upload
      Description: 파일 업로드
      Request: multipart/form-data
      Response: { file_id, file_info, ecm_link }

    - GET /{id}/download
      Description: 파일 다운로드
      Response: Binary data with appropriate headers

    - GET /{id}/preview
      Description: 파일 미리보기
      Response: { preview_url, thumbnail_url, metadata }

    - POST /{id}/share
      Description: 파일 공유 링크 생성
      Request: { permissions, expiry_date }
      Response: { share_link, access_token }
```

## 4. 인터페이스 설계

### 4.1 외부 시스템 연동

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   SSO System    │───▶│  Mail System    │◀───│   ECM System    │
│   (SAML/OAuth)  │    │                 │    │   (File Link)   │
└─────────────────┘    └─────────────────┘    └─────────────────┘
                              │
                              │
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   DRM System    │◀───│                 │───▶│  ChatBot API    │
│  (Document      │    │                 │    │  (AI Service)   │
│   Protection)   │    │                 │    │                 │
└─────────────────┘    └─────────────────┘    └─────────────────┘
```

### 4.2 API 인터페이스

- **RESTful API**: JSON 기반 표준 REST API
- **GraphQL**: 복잡한 쿼리용 GraphQL 엔드포인트
- **WebSocket**: 실시간 알림용 WebSocket 연결

## 5. 데이터 흐름

### 5.1 메일 발송 프로세스

```
[사용자] → [Web UI] → [API Gateway] → [Mail Service]
    ↓
[메일 검증] → [DRM 적용] → [Queue 등록] → [SMTP Server] → [수신자]
```

### 5.2 메일 수신 프로세스

```
[외부 메일] → [SMTP Server] → [스팸 필터] → [바이러스 검사]
    ↓
[자동 분류] → [데이터베이스 저장] → [인덱싱] → [알림 발송]
```

## 6. 데이터베이스 설계

### 6.1 데이터베이스 구성

#### 6.1.1 Primary Database (PostgreSQL)

```yaml
PostgreSQL_Configuration:
  Version: 14+
  Architecture: Master-Slave Replication

  Databases:
    - mail_system_main
    - user_management
    - file_storage_meta
    - system_logs

  Performance_Settings:
    shared_buffers: 8GB
    effective_cache_size: 24GB
    work_mem: 256MB
    maintenance_work_mem: 2GB
    max_connections: 1000
```

#### 6.1.2 Cache Layer (Redis)

```yaml
Redis_Configuration:
  Version: 7.0+
  Architecture: Cluster Mode
  Nodes: 6 (3 Master + 3 Replica)

  Use_Cases:
    - Session Storage
    - Mail List Cache
    - Search Result Cache
    - Rate Limiting
    - Real-time Counters

  Memory_Configuration:
    maxmemory: 16GB per node
    maxmemory-policy: allkeys-lru
    save: "900 1" "300 10" "60 10000"
```

#### 6.1.3 Search Engine (Elasticsearch)

```yaml
Elasticsearch_Configuration:
  Version: 8.0+
  Cluster_Name: workith-mail-search
  Nodes: 3

  Indices:
    - mail_messages
    - user_directory
    - file_contents
    - audit_logs

  Settings:
    number_of_shards: 3
    number_of_replicas: 1
    refresh_interval: "5s"
```

### 6.2 데이터 파티셔닝 전략

#### 6.2.1 수평 파티셔닝 (Sharding)

```sql
-- 메시지 테이블 월별 파티셔닝
CREATE TABLE messages (
    id uuid,
    user_id uuid,
    subject text,
    body text,
    sent_date timestamp,
    -- ... other columns
) PARTITION BY RANGE (sent_date);

-- 월별 파티션 생성
CREATE TABLE messages_2024_08 PARTITION OF messages
FOR VALUES FROM ('2024-08-01') TO ('2024-09-01');

CREATE TABLE messages_2024_09 PARTITION OF messages
FOR VALUES FROM ('2024-09-01') TO ('2024-10-01');
```

#### 6.2.2 사용자별 파티셔닝

```sql
-- 대용량 사용자의 경우 사용자별 파티셔닝 고려
CREATE TABLE user_messages (
    user_id uuid,
    message_id uuid,
    -- ... other columns
) PARTITION BY HASH (user_id);

-- 해시 파티션 생성
CREATE TABLE user_messages_0 PARTITION OF user_messages
FOR VALUES WITH (MODULUS 4, REMAINDER 0);
```

## 7. 보안 아키텍처

### 7.1 네트워크 보안 구성

#### 7.1.1 네트워크 분할 (Network Segmentation)

```
┌─────────────────┐
│      DMZ        │  ← 웹 서버, 로드 밸런서
├─────────────────┤
│  Application    │  ← 애플리케이션 서버
│     Zone        │
├─────────────────┤
│   Database      │  ← 데이터베이스 서버
│     Zone        │
├─────────────────┤
│  Management     │  ← 관리 도구, 모니터링
│     Zone        │
└─────────────────┘
```

#### 7.1.2 방화벽 규칙

```yaml
Firewall_Rules:
  DMZ_to_APP:
    - Allow: HTTP/HTTPS (80, 443)
    - Allow: Application ports (8080-8090)

  APP_to_DB:
    - Allow: PostgreSQL (5432)
    - Allow: Redis (6379)
    - Allow: Elasticsearch (9200, 9300)
    - Allow: MinIO (9000, 9001)

  Management_Access:
    - Allow: SSH (22) from Admin IPs only
    - Allow: Monitoring ports (specific IPs)

  External_Access:
    - Allow: HTTPS (443) from Internet
    - Allow: SMTP/IMAP/POP3 (587, 993, 995)
    - Block: All other ports
```

### 7.2 애플리케이션 보안

#### 7.2.1 인증 및 권한

```yaml
Security_Configuration:
  Authentication:
    SSO_Provider: SAML 2.0
    Session_Management: JWT + Redis
    Multi_Factor_Auth: Optional TOTP

  Authorization:
    Model: RBAC + ABAC
    Roles: [admin, manager, user, readonly]
    Permissions: Resource + Action based

  API_Security:
    Rate_Limiting: 1000 req/min per user
    Input_Validation: JSON Schema validation
    CORS: Restricted origins
    CSRF: Token based protection
```

#### 7.2.2 데이터 암호화

```yaml
Encryption_Strategy:
  Data_at_Rest:
    Database: TDE (Transparent Data Encryption)
    Files: MinIO Server-Side Encryption (AES-256)
    Backups: AES-256 with separate keys

  Data_in_Transit:
    External: TLS 1.3
    Internal: mTLS (mutual TLS)
    Database: SSL/TLS connections

  Key_Management:
    Provider: HashiCorp Vault
    Rotation: Automatic every 90 days
    Backup: Secure key escrow
```

## 8. 모니터링 및 로깅

### 8.1 모니터링 스택

#### 8.1.1 메트릭 수집

```yaml
Monitoring_Stack:
  Metrics_Collection:
    - Prometheus (메트릭 수집)
    - Grafana (시각화)
    - AlertManager (알림 관리)

  Application_Monitoring:
    - Micrometer (Spring Boot 메트릭)
    - JVM 메트릭
    - Custom business 메트릭

  Infrastructure_Monitoring:
    - Node Exporter (시스템 메트릭)
    - PostgreSQL Exporter
    - Redis Exporter
    - Elasticsearch Exporter
```

#### 8.1.2 로그 관리

```yaml
Logging_Stack:
  Collection: Fluentd/Fluent Bit
  Storage: Elasticsearch
  Visualization: Kibana
  Retention:
    - Application Logs: 3 months
    - Security Logs: 12 months
    - Audit Logs: 7 years

  Log_Levels:
    Production: INFO and above
    Staging: DEBUG and above
    Development: ALL levels
```

### 8.2 알림 및 알람

#### 8.2.1 알림 규칙

```yaml
Alert_Rules:
  Critical:
    - System Down (response time > 30s)
    - Database Connection Lost
    - Disk Usage > 95%
    - Memory Usage > 95%

  Warning:
    - Response Time > 5s
    - Error Rate > 5%
    - Disk Usage > 85%
    - Unusual Traffic Pattern

  Notification_Channels:
    - Slack (실시간 알림)
    - Email (중요 알림)
    - SMS (긴급 알림)
    - PagerDuty (장애 대응)
```

## 9. 성능 최적화 전략

### 9.1 캐싱 전략

#### 9.1.1 다층 캐싱

```yaml
Caching_Strategy:
  L1_Cache: Application Level
    - Spring Cache (Caffeine)
    - User Session Data
    - Frequent Queries

  L2_Cache: Redis Cluster
    - Mail List Cache (TTL: 5 min)
    - Search Results (TTL: 15 min)
    - Organization Data (TTL: 1 hour)
    - User Profiles (TTL: 30 min)

  L3_Cache: CDN
    - Static Assets
    - Profile Images
    - Public Resources
```

#### 9.1.2 캐시 무효화

```yaml
Cache_Invalidation:
  Strategy: Write-through + TTL

  Invalidation_Events:
    - User_Profile_Update: Clear user cache
    - Mail_Received: Clear mailbox cache
    - Organization_Change: Clear org cache

  Cache_Warming:
    - Preload popular user data
    - Preload organization structure
    - Background cache refresh
```

### 9.2 데이터베이스 최적화

#### 9.2.1 인덱스 전략

```sql
-- 메시지 테이블 인덱스
CREATE INDEX idx_messages_user_date ON messages (user_id, sent_date DESC);
CREATE INDEX idx_messages_thread ON messages (thread_id, sent_date);
CREATE INDEX idx_messages_search ON messages USING gin(to_tsvector('korean', subject || ' ' || body));

-- 첨부파일 인덱스
CREATE INDEX idx_attachments_message ON attachments (message_id);
CREATE INDEX idx_attachments_type ON attachments (content_type);

-- 사용자 인덱스
CREATE INDEX idx_users_employee_id ON users (employee_id);
CREATE INDEX idx_users_department ON users (department_id);
```

#### 9.2.2 쿼리 최적화

```sql
-- 메일 목록 조회 최적화
EXPLAIN (ANALYZE, BUFFERS)
SELECT m.id, m.subject, m.from_address, m.sent_date, m.flags
FROM messages m
WHERE m.user_id = $1
  AND m.mailbox_id = $2
  AND m.sent_date >= $3
ORDER BY m.sent_date DESC
LIMIT 50;

-- 커넥션 풀 설정
HikariCP_Settings:
  maximum-pool-size: 50
  minimum-idle: 10
  connection-timeout: 20000
  idle-timeout: 300000
  max-lifetime: 1200000
```

## 10. 장애복구 및 백업 전략

### 10.1 고가용성 구성

#### 10.1.1 서비스 레벨 HA

```yaml
High_Availability:
  Load_Balancer:
    Type: Active-Passive
    Health_Check: HTTP /health every 5s
    Failover_Time: < 30s

  Application_Servers:
    Type: Active-Active
    Min_Instances: 3 per service
    Auto_Scaling: CPU > 70% or Memory > 80%

  Database:
    Primary: PostgreSQL Master
    Replica: 2 Read Replicas
    Failover: Automatic with Patroni
    RTO: < 5 minutes
    RPO: < 1 minute
```

#### 10.1.2 재해복구 계획

```yaml
Disaster_Recovery:
  DR_Site: Geographic separation (> 100km)

  Recovery_Objectives:
    RTO: 4 hours (업무 재개 시간)
    RPO: 15 minutes (데이터 손실 허용)

  Backup_Strategy:
    Database:
      - Continuous WAL shipping
      - Daily full backup
      - Point-in-time recovery

    Files:
      - MinIO mirror (Phase 1: 단일 노드 백업)
      - Daily incremental backup
      - Weekly full backup to S3/cold storage

  DR_Testing:
    Schedule: Quarterly
    Scope: Full system failover
    Documentation: Runbook maintenance
```

### 10.2 백업 및 복구

#### 10.2.1 백업 스케줄

```bash
#!/bin/bash
# 데이터베이스 백업 스크립트

# 전체 백업 (주 1회)
pg_dump -h $DB_HOST -U $DB_USER -d mail_system | \
  gzip > /backup/db/full_backup_$(date +%Y%m%d).sql.gz

# 증분 백업 (일 1회)
pg_receivewal -h $DB_HOST -U $DB_USER -D /backup/wal/

# 파일 백업 (rsync)
rsync -av --delete /data/mail_storage/ /backup/files/

# 백업 검증
pg_restore --list /backup/db/full_backup_$(date +%Y%m%d).sql.gz
```

#### 10.2.2 복구 절차

```yaml
Recovery_Procedures:
  Point_in_Time_Recovery: 1. Stop application services
    2. Restore base backup
    3. Apply WAL files up to target time
    4. Update recovery configuration
    5. Start database in recovery mode
    6. Verify data integrity
    7. Restart application services

  Full_System_Recovery: 1. Activate DR site
    2. Update DNS records
    3. Restore from latest backup
    4. Sync incremental changes
    5. Test system functionality
    6. Switch traffic to DR site
```

## 11. 배포 아키텍처

### 11.1 환경 구성

- **개발 환경**: Docker Compose 기반 로컬 개발
- **테스트 환경**: Kubernetes 기반 통합 테스트
- **운영 환경**: Kubernetes 클러스터 (HA 구성)

### 11.2 배포 전략

- **Blue-Green 배포**: 무중단 배포
- **카나리 배포**: 점진적 배포
- **롤백 전략**: 자동 롤백 지원

## 12. 시스템 특성

### 12.1 확장성 (Scalability)

- **수평 확장**: 마이크로서비스 아키텍처로 개별 서비스 확장 가능
- **데이터베이스 샤딩**: 사용자 기반 데이터 분산
- **로드 밸런싱**: 다중 인스턴스 운영

### 12.2 가용성 (Availability)

- **목표 SLA**: 99.9% (연간 다운타임 8.76시간 이하)
- **다중화 구성**: 모든 중요 컴포넌트 이중화
- **자동 장애복구**: Health Check 기반 자동 복구

### 12.3 성능 (Performance)

- **응답시간**: 웹 UI 응답시간 2초 이내
- **동시 사용자**: 5,000명 동시 접속 지원
- **메일 처리량**: 시간당 100,000건 처리

### 12.4 보안 (Security)

- **데이터 암호화**: 전송 구간 TLS 1.3, 저장 구간 AES-256
- **접근 제어**: RBAC 기반 권한 관리
- **감사 로깅**: 모든 중요 작업 로그 기록

## 13. 메일 엔진 계층 상세

### 13.1 SMTP Server (발송 서버)

- Postfix 기반
- 메일 큐 관리
- 스팸 필터링
- DKIM, SPF 지원

### 13.2 POP3/IMAP Server (수신 서버)

- Dovecot 기반
- 메일박스 관리
- 메일 동기화
- 오프라인 지원

### 13.3 Mail Queue (메일 큐)

- Apache Kafka 기반
- 비동기 처리
- 메시지 재시도
- 순서 보장

## 14. 시간 시리즈 데이터베이스

### 14.1 InfluxDB 구성

- **용도**: 메트릭 데이터 저장
- **데이터 유형**: 성능 메트릭, 사용 통계
- **보존 정책**: 30일(상세), 1년(집계)

### 14.2 수집 메트릭

- 시스템 메트릭 (CPU, 메모리, 디스크)
- 애플리케이션 메트릭 (응답시간, 처리량)
- 비즈니스 메트릭 (메일 발송량, 사용자 활동)

---

**문서 승인자**: [시스템 아키텍트], [기술 리드], [인프라 팀장]
**다음 검토일**: 2024-09-14
**관련 문서**: API 설계서, 데이터베이스 설계서, 보안 설계서
