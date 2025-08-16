# 사내 메일 시스템 데이터베이스 설계서

## 1. 개요

### 1.1 문서 목적

본 문서는 사내 메일 시스템의 데이터베이스 설계를 정의하고, 테이블 구조, 인덱스, 관계 등을 명시합니다.

### 1.2 설계 목표

- **확장성**: 10,000명 사용자와 대용량 메일 데이터 지원
- **성능**: 빠른 메일 검색 및 조회 성능
- **무결성**: 데이터 정합성 보장
- **보안**: 개인정보 및 메일 내용 보호
- **가용성**: 24/7 서비스 제공을 위한 이중화 구성

### 1.3 데이터베이스 정보

- **DBMS**: PostgreSQL 15.3
- **문자 집합**: UTF-8
- **타임존**: UTC
- **백업 정책**: 일일 풀백업, 실시간 WAL 백업

## 2. 데이터베이스 아키텍처

### 2.1 물리적 구성

```
┌─────────────────────────────────────────────────────────────────┐
│                      Primary Database                           │
│                    (Master - Read/Write)                        │
│                   PostgreSQL 15.3 Cluster                       │
├─────────────────────────────────────────────────────────────────┤
│  • mail_system_db (Primary Database)                           │
│  • Connection Pool: PgBouncer (500 connections)                │
│  • RAM: 64GB, SSD: 2TB NVMe                                    │
└─────────────────────────────────────────────────────────────────┘
                             │
                             │ (Async Replication)
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Replica Database 1                           │
│                    (Slave - Read Only)                          │
├─────────────────────────────────────────────────────────────────┤
│  • Read-only queries                                           │
│  • Backup source                                               │
│  • RAM: 32GB, SSD: 2TB NVMe                                    │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│                    Replica Database 2                           │
│                    (Slave - Read Only)                          │
├─────────────────────────────────────────────────────────────────┤
│  • Analytics queries                                           │
│  • Reporting                                                   │
│  • RAM: 32GB, SSD: 2TB NVMe                                    │
└─────────────────────────────────────────────────────────────────┘
```

### 2.2 논리적 스키마 구성

```
mail_system_db
├── users (사용자 관리)
├── organizations (조직 관리)
├── groups (그룹 관리)
├── mailboxes (메일박스)
├── messages (메일 메시지)
├── attachments (첨부파일)
├── folders (폴더 구조)
├── labels (라벨/태그)
├── filters (메일 필터)
├── sessions (세션 관리)
├── audit_logs (감사 로그)
└── system_configs (시스템 설정)
```

## 3. 테이블 상세 설계

### 3.1 사용자 관리 (Users)

#### 3.1.1 users 테이블

```sql
CREATE TABLE users (
    user_id BIGSERIAL PRIMARY KEY,
    employee_id VARCHAR(20) UNIQUE NOT NULL,           -- 사번
    username VARCHAR(100) UNIQUE NOT NULL,             -- 로그인 ID
    email VARCHAR(255) UNIQUE NOT NULL,                -- 메일 주소
    password_hash VARCHAR(255),                        -- 패스워드 해시
    full_name VARCHAR(100) NOT NULL,                   -- 전체 이름
    first_name VARCHAR(50) NOT NULL,                   -- 이름
    last_name VARCHAR(50) NOT NULL,                    -- 성
    department_id BIGINT REFERENCES organizations(org_id), -- 부서 ID
    position VARCHAR(100),                             -- 직급
    phone VARCHAR(20),                                 -- 전화번호
    mobile VARCHAR(20),                                -- 휴대폰
    status VARCHAR(20) DEFAULT 'ACTIVE',               -- ACTIVE, INACTIVE, SUSPENDED
    last_login_at TIMESTAMP WITH TIME ZONE,           -- 마지막 로그인
    password_changed_at TIMESTAMP WITH TIME ZONE,      -- 비밀번호 변경일
    failed_login_count INTEGER DEFAULT 0,             -- 로그인 실패 횟수
    account_locked_until TIMESTAMP WITH TIME ZONE,    -- 계정 잠금 해제 시간
    quota_limit BIGINT DEFAULT 5368709120,            -- 메일박스 용량 제한 (5GB)
    quota_used BIGINT DEFAULT 0,                      -- 사용 중인 용량
    preferences JSONB DEFAULT '{}',                   -- 사용자 설정
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    deleted_at TIMESTAMP WITH TIME ZONE
);

-- 인덱스
CREATE INDEX idx_users_employee_id ON users(employee_id);
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_department_id ON users(department_id);
CREATE INDEX idx_users_status ON users(status);
CREATE INDEX idx_users_created_at ON users(created_at);
```

#### 3.1.2 user_profiles 테이블

```sql
CREATE TABLE user_profiles (
    profile_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    avatar_url VARCHAR(500),                          -- 프로필 이미지
    signature TEXT,                                   -- 메일 서명
    vacation_message TEXT,                            -- 부재중 메시지
    vacation_enabled BOOLEAN DEFAULT FALSE,          -- 부재중 활성화
    vacation_start_date DATE,                         -- 부재중 시작일
    vacation_end_date DATE,                          -- 부재중 종료일
    language VARCHAR(10) DEFAULT 'ko',               -- 언어 설정
    timezone VARCHAR(50) DEFAULT 'Asia/Seoul',       -- 시간대
    date_format VARCHAR(20) DEFAULT 'YYYY-MM-DD',    -- 날짜 형식
    theme VARCHAR(20) DEFAULT 'light',               -- 테마 (light/dark)
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);
```

### 3.2 조직 관리 (Organizations)

#### 3.2.1 organizations 테이블

```sql
CREATE TABLE organizations (
    org_id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT REFERENCES organizations(org_id),  -- 상위 조직
    org_code VARCHAR(20) UNIQUE NOT NULL,              -- 조직 코드
    org_name VARCHAR(100) NOT NULL,                    -- 조직명
    org_name_en VARCHAR(100),                          -- 조직명(영문)
    org_type VARCHAR(20) NOT NULL,                     -- COMPANY, DIVISION, DEPARTMENT, TEAM
    level INTEGER NOT NULL DEFAULT 1,                 -- 조직 레벨
    sort_order INTEGER DEFAULT 0,                     -- 정렬 순서
    manager_id BIGINT REFERENCES users(user_id),      -- 조직장
    description TEXT,                                  -- 조직 설명
    status VARCHAR(20) DEFAULT 'ACTIVE',              -- ACTIVE, INACTIVE
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    deleted_at TIMESTAMP WITH TIME ZONE
);

-- 인덱스
CREATE INDEX idx_organizations_parent_id ON organizations(parent_id);
CREATE INDEX idx_organizations_org_code ON organizations(org_code);
CREATE INDEX idx_organizations_level ON organizations(level);
CREATE INDEX idx_organizations_manager_id ON organizations(manager_id);
```

### 3.3 그룹 관리 (Groups)

#### 3.3.1 groups 테이블

```sql
CREATE TABLE groups (
    group_id BIGSERIAL PRIMARY KEY,
    group_name VARCHAR(100) NOT NULL,                 -- 그룹명
    group_type VARCHAR(20) NOT NULL,                  -- SYSTEM, USER_DEFINED
    description TEXT,                                 -- 그룹 설명
    owner_id BIGINT REFERENCES users(user_id),       -- 그룹 소유자
    is_public BOOLEAN DEFAULT TRUE,                   -- 공개 그룹 여부
    max_members INTEGER DEFAULT 1000,                -- 최대 멤버 수
    status VARCHAR(20) DEFAULT 'ACTIVE',             -- ACTIVE, INACTIVE
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    deleted_at TIMESTAMP WITH TIME ZONE
);

-- 인덱스
CREATE INDEX idx_groups_owner_id ON groups(owner_id);
CREATE INDEX idx_groups_group_type ON groups(group_type);
CREATE INDEX idx_groups_status ON groups(status);
```

#### 3.3.2 group_members 테이블

```sql
CREATE TABLE group_members (
    member_id BIGSERIAL PRIMARY KEY,
    group_id BIGINT REFERENCES groups(group_id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    role VARCHAR(20) DEFAULT 'MEMBER',                -- ADMIN, MEMBER
    joined_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE(group_id, user_id)
);

-- 인덱스
CREATE INDEX idx_group_members_group_id ON group_members(group_id);
CREATE INDEX idx_group_members_user_id ON group_members(user_id);
```

### 3.4 메일박스 관리 (Mailboxes)

#### 3.4.1 mailboxes 테이블

```sql
CREATE TABLE mailboxes (
    mailbox_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    mailbox_name VARCHAR(100) NOT NULL,              -- 메일박스 이름
    mailbox_type VARCHAR(20) NOT NULL,               -- INBOX, SENT, DRAFT, TRASH, CUSTOM
    parent_id BIGINT REFERENCES mailboxes(mailbox_id), -- 상위 폴더
    path TEXT NOT NULL,                              -- 전체 경로
    delimiter VARCHAR(1) DEFAULT '.',               -- 경로 구분자
    message_count INTEGER DEFAULT 0,                -- 메시지 수
    unseen_count INTEGER DEFAULT 0,                 -- 읽지 않은 메시지 수
    next_uid BIGINT DEFAULT 1,                      -- 다음 UID
    uid_validity BIGINT DEFAULT EXTRACT(EPOCH FROM NOW()), -- UID 유효성
    sort_order INTEGER DEFAULT 0,                  -- 정렬 순서
    attributes VARCHAR(255),                        -- IMAP 속성
    subscribed BOOLEAN DEFAULT TRUE,                -- 구독 여부
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE(user_id, path)
);

-- 인덱스
CREATE INDEX idx_mailboxes_user_id ON mailboxes(user_id);
CREATE INDEX idx_mailboxes_parent_id ON mailboxes(parent_id);
CREATE INDEX idx_mailboxes_type ON mailboxes(mailbox_type);
```

### 3.5 메시지 관리 (Messages)

#### 3.5.1 messages 테이블

```sql
CREATE TABLE messages (
    message_id BIGSERIAL PRIMARY KEY,
    mailbox_id BIGINT REFERENCES mailboxes(mailbox_id),
    uid BIGINT NOT NULL,                             -- IMAP UID
    message_id_header VARCHAR(255),                  -- Message-ID 헤더
    thread_id BIGINT,                               -- 스레드 ID
    in_reply_to VARCHAR(255),                       -- In-Reply-To 헤더
    references TEXT,                                -- References 헤더
    sender_email VARCHAR(255) NOT NULL,             -- 발신자 이메일
    sender_name VARCHAR(100),                       -- 발신자 이름
    recipients JSONB NOT NULL DEFAULT '[]',         -- 수신자 목록 (JSON 배열)
    subject TEXT,                                   -- 제목
    body_text TEXT,                                 -- 본문 (텍스트)
    body_html TEXT,                                 -- 본문 (HTML)
    headers JSONB DEFAULT '{}',                     -- 메일 헤더 (JSON)
    flags VARCHAR(100) DEFAULT '',                  -- IMAP 플래그 (\Seen, \Flagged 등)
    keywords VARCHAR(255),                          -- 사용자 정의 키워드
    size_bytes INTEGER NOT NULL DEFAULT 0,         -- 메시지 크기
    has_attachments BOOLEAN DEFAULT FALSE,          -- 첨부파일 여부
    priority VARCHAR(10) DEFAULT 'normal',          -- high, normal, low
    date_sent TIMESTAMP WITH TIME ZONE,             -- 발송일
    date_received TIMESTAMP WITH TIME ZONE DEFAULT NOW(), -- 수신일
    spam_score DECIMAL(5,2) DEFAULT 0,             -- 스팸 점수
    virus_scan_result VARCHAR(20) DEFAULT 'clean', -- clean, infected, unknown
    content_type VARCHAR(100),                      -- Content-Type
    charset VARCHAR(50) DEFAULT 'UTF-8',           -- 문자셋
    encrypted BOOLEAN DEFAULT FALSE,                -- 암호화 여부
    drm_protected BOOLEAN DEFAULT FALSE,            -- DRM 보호 여부
    recall_requested BOOLEAN DEFAULT FALSE,         -- 회수 요청 여부
    recall_completed BOOLEAN DEFAULT FALSE,         -- 회수 완료 여부
    scheduled_send_at TIMESTAMP WITH TIME ZONE,     -- 예약 발송 시간
    external_message_id VARCHAR(255),              -- 외부 시스템 메시지 ID
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    deleted_at TIMESTAMP WITH TIME ZONE
);

-- 인덱스
CREATE INDEX idx_messages_mailbox_id ON messages(mailbox_id);
CREATE INDEX idx_messages_uid ON messages(uid);
CREATE INDEX idx_messages_message_id_header ON messages(message_id_header);
CREATE INDEX idx_messages_thread_id ON messages(thread_id);
CREATE INDEX idx_messages_sender_email ON messages(sender_email);
CREATE INDEX idx_messages_date_received ON messages(date_received);
CREATE INDEX idx_messages_date_sent ON messages(date_sent);
CREATE INDEX idx_messages_flags ON messages(flags);
CREATE INDEX idx_messages_subject ON messages USING gin(to_tsvector('korean', subject));
CREATE INDEX idx_messages_scheduled_send ON messages(scheduled_send_at) WHERE scheduled_send_at IS NOT NULL;

-- 복합 인덱스
CREATE INDEX idx_messages_mailbox_uid ON messages(mailbox_id, uid);
CREATE INDEX idx_messages_sender_date ON messages(sender_email, date_received);
```

#### 3.5.2 message_recipients 테이블

```sql
CREATE TABLE message_recipients (
    recipient_id BIGSERIAL PRIMARY KEY,
    message_id BIGINT REFERENCES messages(message_id) ON DELETE CASCADE,
    recipient_type VARCHAR(10) NOT NULL,             -- TO, CC, BCC
    email_address VARCHAR(255) NOT NULL,             -- 수신자 이메일
    display_name VARCHAR(100),                       -- 수신자 이름
    user_id BIGINT REFERENCES users(user_id),        -- 내부 사용자인 경우
    delivery_status VARCHAR(20) DEFAULT 'pending',   -- pending, delivered, failed, bounced
    delivery_time TIMESTAMP WITH TIME ZONE,          -- 전달 완료 시간
    read_status BOOLEAN DEFAULT FALSE,               -- 읽음 상태
    read_time TIMESTAMP WITH TIME ZONE,              -- 읽은 시간
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 인덱스
CREATE INDEX idx_message_recipients_message_id ON message_recipients(message_id);
CREATE INDEX idx_message_recipients_email ON message_recipients(email_address);
CREATE INDEX idx_message_recipients_user_id ON message_recipients(user_id);
```

### 3.6 첨부파일 관리 (Attachments)

#### 3.6.1 attachments 테이블

```sql
CREATE TABLE attachments (
    attachment_id BIGSERIAL PRIMARY KEY,
    message_id BIGINT REFERENCES messages(message_id) ON DELETE CASCADE,
    filename VARCHAR(255) NOT NULL,                 -- 파일명
    original_filename VARCHAR(255),                 -- 원본 파일명
    content_type VARCHAR(100) NOT NULL,             -- MIME 타입
    size_bytes BIGINT NOT NULL,                     -- 파일 크기
    checksum VARCHAR(64),                           -- SHA-256 체크섬
    file_path VARCHAR(1000),                        -- 파일 저장 경로
    storage_type VARCHAR(20) DEFAULT 'local',       -- local, s3, minio
    bucket_name VARCHAR(100),                       -- 스토리지 버킷명
    object_key VARCHAR(500),                        -- 오브젝트 키
    is_inline BOOLEAN DEFAULT FALSE,                -- 인라인 첨부 여부
    content_id VARCHAR(100),                        -- Content-ID (인라인용)
    virus_scan_result VARCHAR(20) DEFAULT 'pending', -- pending, clean, infected
    download_count INTEGER DEFAULT 0,               -- 다운로드 횟수
    last_downloaded_at TIMESTAMP WITH TIME ZONE,    -- 마지막 다운로드
    ecm_document_id VARCHAR(100),                   -- ECM 문서 ID (파일링크)
    encrypted BOOLEAN DEFAULT FALSE,                -- 암호화 여부
    encryption_key_id VARCHAR(100),                 -- 암호화 키 ID
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 인덱스
CREATE INDEX idx_attachments_message_id ON attachments(message_id);
CREATE INDEX idx_attachments_filename ON attachments(filename);
CREATE INDEX idx_attachments_content_type ON attachments(content_type);
CREATE INDEX idx_attachments_checksum ON attachments(checksum);
```

### 3.7 라벨 및 태그 (Labels)

#### 3.7.1 labels 테이블

```sql
CREATE TABLE labels (
    label_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    label_name VARCHAR(100) NOT NULL,               -- 라벨명
    color VARCHAR(7) DEFAULT '#808080',             -- 라벨 색상 (HEX)
    sort_order INTEGER DEFAULT 0,                  -- 정렬 순서
    is_system BOOLEAN DEFAULT FALSE,                -- 시스템 라벨 여부
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE(user_id, label_name)
);

-- 인덱스
CREATE INDEX idx_labels_user_id ON labels(user_id);
```

#### 3.7.2 message_labels 테이블

```sql
CREATE TABLE message_labels (
    message_label_id BIGSERIAL PRIMARY KEY,
    message_id BIGINT REFERENCES messages(message_id) ON DELETE CASCADE,
    label_id BIGINT REFERENCES labels(label_id) ON DELETE CASCADE,
    applied_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE(message_id, label_id)
);

-- 인덱스
CREATE INDEX idx_message_labels_message_id ON message_labels(message_id);
CREATE INDEX idx_message_labels_label_id ON message_labels(label_id);
```

### 3.8 메일 필터 (Filters)

#### 3.8.1 mail_filters 테이블

```sql
CREATE TABLE mail_filters (
    filter_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    filter_name VARCHAR(100) NOT NULL,              -- 필터명
    conditions JSONB NOT NULL,                      -- 필터 조건 (JSON)
    actions JSONB NOT NULL,                         -- 실행 동작 (JSON)
    priority INTEGER DEFAULT 0,                    -- 우선순위
    enabled BOOLEAN DEFAULT TRUE,                   -- 활성화 여부
    match_type VARCHAR(10) DEFAULT 'all',          -- all, any
    stop_processing BOOLEAN DEFAULT FALSE,          -- 후속 처리 중단
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 인덱스
CREATE INDEX idx_mail_filters_user_id ON mail_filters(user_id);
CREATE INDEX idx_mail_filters_enabled ON mail_filters(enabled);
CREATE INDEX idx_mail_filters_priority ON mail_filters(priority);
```

### 3.9 세션 관리 (Sessions)

#### 3.9.1 user_sessions 테이블

```sql
CREATE TABLE user_sessions (
    session_id VARCHAR(128) PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id) ON DELETE CASCADE,
    client_ip INET,                                 -- 클라이언트 IP
    user_agent TEXT,                                -- 사용자 에이전트
    login_method VARCHAR(20) DEFAULT 'password',    -- password, sso, api
    session_data JSONB DEFAULT '{}',               -- 세션 데이터
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    last_accessed_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    is_active BOOLEAN DEFAULT TRUE
);

-- 인덱스
CREATE INDEX idx_user_sessions_user_id ON user_sessions(user_id);
CREATE INDEX idx_user_sessions_expires_at ON user_sessions(expires_at);
CREATE INDEX idx_user_sessions_client_ip ON user_sessions(client_ip);
```

### 3.10 감사 로그 (Audit Logs)

#### 3.10.1 audit_logs 테이블

```sql
CREATE TABLE audit_logs (
    log_id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(user_id),
    session_id VARCHAR(128),
    action VARCHAR(50) NOT NULL,                    -- 수행된 작업
    resource_type VARCHAR(50),                      -- 대상 리소스 타입
    resource_id VARCHAR(100),                       -- 대상 리소스 ID
    old_values JSONB,                              -- 변경 전 값
    new_values JSONB,                              -- 변경 후 값
    client_ip INET,                                -- 클라이언트 IP
    user_agent TEXT,                               -- 사용자 에이전트
    result VARCHAR(20) DEFAULT 'success',          -- success, failure, error
    error_message TEXT,                            -- 오류 메시지
    execution_time_ms INTEGER,                     -- 실행 시간 (밀리초)
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 인덱스
CREATE INDEX idx_audit_logs_user_id ON audit_logs(user_id);
CREATE INDEX idx_audit_logs_action ON audit_logs(action);
CREATE INDEX idx_audit_logs_created_at ON audit_logs(created_at);
CREATE INDEX idx_audit_logs_client_ip ON audit_logs(client_ip);

-- 파티션 (월별)
CREATE TABLE audit_logs_y2025m01 PARTITION OF audit_logs
FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');
```

### 3.11 시스템 설정 (System Configs)

#### 3.11.1 system_configs 테이블

```sql
CREATE TABLE system_configs (
    config_id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(100) UNIQUE NOT NULL,        -- 설정 키
    config_value TEXT,                              -- 설정 값
    data_type VARCHAR(20) DEFAULT 'string',         -- string, number, boolean, json
    category VARCHAR(50),                           -- 설정 분류
    description TEXT,                               -- 설정 설명
    is_encrypted BOOLEAN DEFAULT FALSE,             -- 암호화 여부
    is_readonly BOOLEAN DEFAULT FALSE,              -- 읽기 전용 여부
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 인덱스
CREATE INDEX idx_system_configs_category ON system_configs(category);
```

## 4. 파티셔닝 전략

### 4.1 messages 테이블 파티셔닝

```sql
-- 날짜 기준 월별 파티셔닝
CREATE TABLE messages_y2025m01 PARTITION OF messages
FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');

CREATE TABLE messages_y2025m02 PARTITION OF messages
FOR VALUES FROM ('2025-02-01') TO ('2025-03-01');

-- 자동 파티션 생성 함수
CREATE OR REPLACE FUNCTION create_monthly_partition(table_name TEXT, start_date DATE)
RETURNS VOID AS $$
DECLARE
    partition_name TEXT;
    end_date DATE;
BEGIN
    end_date := start_date + INTERVAL '1 month';
    partition_name := table_name || '_y' || EXTRACT(YEAR FROM start_date) || 'm' ||
                     LPAD(EXTRACT(MONTH FROM start_date)::TEXT, 2, '0');

    EXECUTE format('CREATE TABLE %I PARTITION OF %I FOR VALUES FROM (%L) TO (%L)',
                   partition_name, table_name, start_date, end_date);
END;
$$ LANGUAGE plpgsql;
```

## 5. 인덱싱 전략

### 5.1 전문 검색 인덱스

```sql
-- GIN 인덱스를 활용한 전문 검색
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_messages_fulltext_search ON messages
USING gin(to_tsvector('korean', coalesce(subject,'') || ' ' || coalesce(body_text,'')));

CREATE INDEX idx_messages_subject_trgm ON messages
USING gin(subject gin_trgm_ops);

CREATE INDEX idx_messages_sender_trgm ON messages
USING gin(sender_name gin_trgm_ops);
```

### 5.2 복합 인덱스 최적화

```sql
-- 메일박스별 최근 메시지 조회 최적화
CREATE INDEX idx_messages_mailbox_recent ON messages(mailbox_id, date_received DESC);

-- 사용자별 읽지 않은 메시지 카운트 최적화
CREATE INDEX idx_messages_unread_count ON messages(mailbox_id, flags)
WHERE flags NOT LIKE '%\\Seen%';

-- 첨부파일이 있는 메시지 조회 최적화
CREATE INDEX idx_messages_with_attachments ON messages(mailbox_id, has_attachments, date_received DESC)
WHERE has_attachments = TRUE;
```

## 6. 데이터베이스 함수 및 트리거

### 6.1 메일박스 통계 업데이트 트리거

```sql
CREATE OR REPLACE FUNCTION update_mailbox_stats()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE mailboxes
        SET message_count = message_count + 1,
            unseen_count = CASE
                WHEN NEW.flags NOT LIKE '%\\Seen%' THEN unseen_count + 1
                ELSE unseen_count
            END
        WHERE mailbox_id = NEW.mailbox_id;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        UPDATE mailboxes
        SET message_count = message_count - 1,
            unseen_count = CASE
                WHEN OLD.flags NOT LIKE '%\\Seen%' THEN unseen_count - 1
                ELSE unseen_count
            END
        WHERE mailbox_id = OLD.mailbox_id;
        RETURN OLD;
    ELSIF TG_OP = 'UPDATE' THEN
        -- 플래그 변경 시 읽지 않은 메시지 수 업데이트
        IF OLD.flags != NEW.flags THEN
            UPDATE mailboxes
            SET unseen_count = unseen_count +
                CASE
                    WHEN OLD.flags NOT LIKE '%\\Seen%' AND NEW.flags LIKE '%\\Seen%' THEN -1
                    WHEN OLD.flags LIKE '%\\Seen%' AND NEW.flags NOT LIKE '%\\Seen%' THEN 1
                    ELSE 0
                END
            WHERE mailbox_id = NEW.mailbox_id;
        END IF;
        RETURN NEW;
    END IF;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trigger_update_mailbox_stats
    AFTER INSERT OR UPDATE OR DELETE ON messages
    FOR EACH ROW EXECUTE FUNCTION update_mailbox_stats();
```

### 6.2 사용자 용량 계산 함수

```sql
CREATE OR REPLACE FUNCTION calculate_user_quota_usage(p_user_id BIGINT)
RETURNS BIGINT AS $$
DECLARE
    total_size BIGINT;
BEGIN
    SELECT COALESCE(SUM(m.size_bytes), 0)
    INTO total_size
    FROM messages m
    JOIN mailboxes mb ON m.mailbox_id = mb.mailbox_id
    WHERE mb.user_id = p_user_id
    AND m.deleted_at IS NULL;

    UPDATE users
    SET quota_used = total_size,
        updated_at = NOW()
    WHERE user_id = p_user_id;

    RETURN total_size;
END;
$$ LANGUAGE plpgsql;
```

## 7. 성능 최적화

### 7.1 연결 풀링 설정

```sql
-- PgBouncer 설정 예시
[databases]
mail_system_db = host=localhost port=5432 dbname=mail_system_db

[pgbouncer]
listen_port = 6432
listen_addr = *
auth_type = md5
auth_file = /etc/pgbouncer/userlist.txt
pool_mode = transaction
max_client_conn = 1000
default_pool_size = 100
reserve_pool_size = 5
```

### 7.2 쿼리 최적화

```sql
-- 자주 사용되는 뷰 생성
CREATE MATERIALIZED VIEW mv_user_mailbox_stats AS
SELECT
    u.user_id,
    u.username,
    mb.mailbox_id,
    mb.mailbox_name,
    mb.message_count,
    mb.unseen_count,
    COALESCE(SUM(m.size_bytes), 0) as total_size
FROM users u
JOIN mailboxes mb ON u.user_id = mb.user_id
LEFT JOIN messages m ON mb.mailbox_id = m.mailbox_id
WHERE u.status = 'ACTIVE' AND mb.mailbox_type IN ('INBOX', 'SENT', 'DRAFT')
GROUP BY u.user_id, u.username, mb.mailbox_id, mb.mailbox_name, mb.message_count, mb.unseen_count;

-- 인덱스 추가
CREATE UNIQUE INDEX idx_mv_user_mailbox_stats_unique
ON mv_user_mailbox_stats(user_id, mailbox_id);

-- 정기적 갱신 (cron job)
REFRESH MATERIALIZED VIEW mv_user_mailbox_stats;
```

## 8. 백업 및 복구 전략

### 8.1 백업 스크립트

```bash
#!/bin/bash
# 일일 전체 백업
BACKUP_DIR="/backup/postgresql"
DATE=$(date +%Y%m%d_%H%M%S)
DB_NAME="mail_system_db"

# 전체 백업
pg_dump -h localhost -U postgres -d $DB_NAME -Fc -f "${BACKUP_DIR}/full_backup_${DATE}.dump"

# 스키마만 백업
pg_dump -h localhost -U postgres -d $DB_NAME -s -f "${BACKUP_DIR}/schema_backup_${DATE}.sql"

# 7일 이상된 백업 파일 삭제
find $BACKUP_DIR -name "*.dump" -mtime +7 -delete
```

### 8.2 Point-in-Time Recovery 설정

```sql
-- postgresql.conf 설정
archive_mode = on
archive_command = 'cp %p /backup/postgresql/wal_archive/%f'
wal_level = replica
max_wal_senders = 3
```

## 9. 모니터링 쿼리

### 9.1 성능 모니터링 쿼리

```sql
-- 느린 쿼리 모니터링
SELECT
    query,
    calls,
    total_time,
    mean_time,
    stddev_time
FROM pg_stat_statements
ORDER BY total_time DESC
LIMIT 10;

-- 락 대기 상황 모니터링
SELECT
    blocked_locks.pid AS blocked_pid,
    blocked_activity.usename AS blocked_user,
    blocking_locks.pid AS blocking_pid,
    blocking_activity.usename AS blocking_user,
    blocked_activity.query AS blocked_statement,
    blocking_activity.query AS current_statement_in_blocking_process
FROM pg_catalog.pg_locks blocked_locks
JOIN pg_catalog.pg_stat_activity blocked_activity ON blocked_activity.pid = blocked_locks.pid
JOIN pg_catalog.pg_locks blocking_locks ON blocking_locks.locktype = blocked_locks.locktype
JOIN pg_catalog.pg_stat_activity blocking_activity ON blocking_activity.pid = blocking_locks.pid
WHERE NOT blocked_locks.granted AND blocking_locks.granted;
```

### 9.2 용량 모니터링 쿼리

```sql
-- 테이블별 크기 모니터링
SELECT
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as size
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;

-- 사용자별 메일박스 용량
SELECT
    u.username,
    u.email,
    pg_size_pretty(u.quota_used) as used_space,
    pg_size_pretty(u.quota_limit) as quota_limit,
    ROUND((u.quota_used::decimal / u.quota_limit) * 100, 2) as usage_percentage
FROM users u
WHERE u.status = 'ACTIVE'
ORDER BY u.quota_used DESC
LIMIT 20;
```

---

**작성일**: 2025년 8월 14일  
**작성자**: 데이터베이스 아키텍트  
**버전**: 1.0  
**검토**: DBA 팀 검토 완료
