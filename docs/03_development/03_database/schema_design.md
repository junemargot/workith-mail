# 데이터베이스 스키마 설계

## 문서 정보

- **작성일**: 2024-08-14
- **버전**: 1.0
- **데이터베이스**: PostgreSQL 14+
- **스키마 버전**: 1.0

## 1. 데이터베이스 개요

### 1.1 설계 원칙

- **정규화**: 3NF까지 정규화 적용
- **성능**: 조회 성능을 위한 적절한 인덱스 설계
- **확장성**: 대용량 데이터 처리를 고려한 파티셔닝
- **무결성**: 외래키와 제약조건을 통한 데이터 무결성 보장
- **보안**: 민감 데이터의 암호화 및 접근 제어

### 1.2 데이터베이스 구성

```sql
-- 메인 데이터베이스
workith_mail_main
├── auth_schema          -- 인증 관련 스키마
├── user_schema          -- 사용자 관련 스키마
├── mail_schema          -- 메일 관련 스키마
├── file_schema          -- 파일 관련 스키마
└── admin_schema         -- 관리자 관련 스키마

-- 로그 데이터베이스 (분리)
workith_mail_logs
├── audit_schema         -- 감사 로그
├── performance_schema   -- 성능 로그
└── security_schema      -- 보안 로그
```

### 1.3 명명 규칙

- **테이블명**: 단수형, 소문자, 언더스코어 사용 (user, mail_message)
- **컬럼명**: 소문자, 언더스코어 사용 (created_at, user_id)
- **인덱스명**: idx*테이블명*컬럼명 (idx_user_email)
- **외래키명**: fk*테이블명*참조테이블명 (fk_user_department)
- **제약조건명**: ck*테이블명*컬럼명 (ck_user_status)

## 2. 코어 스키마 설계

### 2.1 사용자 관리 스키마 (user_schema)

#### 2.1.1 사용자 테이블 (user)

```sql
CREATE TABLE user_schema.user (
    -- 기본 식별자
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    employee_id         VARCHAR(20) UNIQUE NOT NULL,

    -- 기본 정보
    name                VARCHAR(100) NOT NULL,
    email               VARCHAR(255) UNIQUE NOT NULL,
    phone_number        VARCHAR(20),
    extension_number    VARCHAR(10),

    -- 조직 정보
    department_id       UUID NOT NULL REFERENCES user_schema.department(id),
    position            VARCHAR(50),
    job_level           VARCHAR(20),

    -- 상태 및 권한
    status              user_status_type NOT NULL DEFAULT 'active',
    role                user_role_type NOT NULL DEFAULT 'user',

    -- 메일 설정
    mailbox_quota       BIGINT NOT NULL DEFAULT 10737418240, -- 10GB in bytes
    mailbox_used        BIGINT NOT NULL DEFAULT 0,

    -- 개인 설정 (JSON)
    preferences         JSONB DEFAULT '{}',

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by          UUID REFERENCES user_schema.user(id),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_by          UUID REFERENCES user_schema.user(id),
    last_login_at       TIMESTAMP WITH TIME ZONE,
    last_login_ip       INET,

    -- 비활성화 정보
    deactivated_at      TIMESTAMP WITH TIME ZONE,
    deactivated_reason  TEXT,

    -- 제약 조건
    CONSTRAINT ck_user_mailbox_used CHECK (mailbox_used >= 0),
    CONSTRAINT ck_user_mailbox_quota CHECK (mailbox_quota > 0),
    CONSTRAINT ck_user_mailbox_limit CHECK (mailbox_used <= mailbox_quota)
);

-- ENUM 타입 정의
CREATE TYPE user_status_type AS ENUM ('active', 'inactive', 'suspended', 'deleted');
CREATE TYPE user_role_type AS ENUM ('user', 'power_user', 'dept_admin', 'system_admin');
```

#### 2.1.2 부서 테이블 (department)

```sql
CREATE TABLE user_schema.department (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                VARCHAR(20) UNIQUE NOT NULL,
    name                VARCHAR(100) NOT NULL,
    name_en             VARCHAR(100),

    -- 계층 구조
    parent_id           UUID REFERENCES user_schema.department(id),
    path                LTREE NOT NULL, -- 계층 경로 (예: top.it.dev)
    level               INTEGER NOT NULL DEFAULT 1,
    sort_order          INTEGER NOT NULL DEFAULT 0,

    -- 부서 정보
    description         TEXT,
    manager_id          UUID REFERENCES user_schema.user(id),
    cost_center         VARCHAR(20),

    -- 상태
    is_active           BOOLEAN NOT NULL DEFAULT true,

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    created_by          UUID REFERENCES user_schema.user(id),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_by          UUID REFERENCES user_schema.user(id),

    -- 제약 조건
    CONSTRAINT ck_department_level CHECK (level > 0),
    CONSTRAINT ck_department_no_self_parent CHECK (id != parent_id)
);
```

#### 2.1.3 사용자 그룹 테이블 (user_group)

```sql
CREATE TABLE user_schema.user_group (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id            UUID NOT NULL REFERENCES user_schema.user(id),
    name                VARCHAR(100) NOT NULL,
    description         TEXT,

    -- 그룹 설정
    is_public           BOOLEAN NOT NULL DEFAULT false,
    allow_self_join     BOOLEAN NOT NULL DEFAULT false,
    max_members         INTEGER,

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 제약 조건
    CONSTRAINT ck_user_group_max_members CHECK (max_members IS NULL OR max_members > 0),
    CONSTRAINT uk_user_group_owner_name UNIQUE (owner_id, name)
);

-- 그룹 멤버십 테이블
CREATE TABLE user_schema.user_group_member (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id            UUID NOT NULL REFERENCES user_schema.user_group(id) ON DELETE CASCADE,
    user_id             UUID NOT NULL REFERENCES user_schema.user(id) ON DELETE CASCADE,
    role                group_member_role_type NOT NULL DEFAULT 'member',

    -- 감사 정보
    joined_at           TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    added_by            UUID REFERENCES user_schema.user(id),

    -- 제약 조건
    CONSTRAINT uk_user_group_member UNIQUE (group_id, user_id)
);

CREATE TYPE group_member_role_type AS ENUM ('member', 'admin');
```

### 2.2 메일 스키마 (mail_schema)

#### 2.2.1 메일함 테이블 (mailbox)

```sql
CREATE TABLE mail_schema.mailbox (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES user_schema.user(id) ON DELETE CASCADE,
    name                VARCHAR(100) NOT NULL,
    type                mailbox_type NOT NULL,

    -- 계층 구조 (사용자 정의 폴더용)
    parent_id           UUID REFERENCES mail_schema.mailbox(id),
    path                LTREE,

    -- 통계 정보
    message_count       INTEGER NOT NULL DEFAULT 0,
    unread_count        INTEGER NOT NULL DEFAULT 0,
    total_size          BIGINT NOT NULL DEFAULT 0,

    -- 설정
    auto_expunge_days   INTEGER,
    is_subscribed       BOOLEAN NOT NULL DEFAULT true,
    sort_order          INTEGER NOT NULL DEFAULT 0,

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 제약 조건
    CONSTRAINT ck_mailbox_message_count CHECK (message_count >= 0),
    CONSTRAINT ck_mailbox_unread_count CHECK (unread_count >= 0 AND unread_count <= message_count),
    CONSTRAINT ck_mailbox_total_size CHECK (total_size >= 0),
    CONSTRAINT uk_mailbox_user_name UNIQUE (user_id, name)
);

CREATE TYPE mailbox_type AS ENUM ('inbox', 'sent', 'drafts', 'trash', 'spam', 'custom');
```

#### 2.2.2 메시지 테이블 (message) - 파티셔닝 적용

```sql
-- 메시지 마스터 테이블 (파티셔닝)
CREATE TABLE mail_schema.message (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id          VARCHAR(255) UNIQUE NOT NULL, -- RFC 5322 Message-ID

    -- 스레드 정보
    thread_id           UUID,
    in_reply_to         VARCHAR(255),
    references          TEXT[], -- 메시지 ID 배열

    -- 기본 헤더 정보
    subject             TEXT NOT NULL DEFAULT '',
    from_address        VARCHAR(255) NOT NULL,
    from_name           VARCHAR(255),
    sender_address      VARCHAR(255),
    reply_to_address    VARCHAR(255),

    -- 수신자 정보
    to_addresses        JSONB NOT NULL DEFAULT '[]',    -- [{"address": "a@b.c", "name": "Name"}]
    cc_addresses        JSONB NOT NULL DEFAULT '[]',
    bcc_addresses       JSONB NOT NULL DEFAULT '[]',

    -- 메시지 내용
    body_text           TEXT,
    body_html           TEXT,
    body_preview        VARCHAR(500), -- 미리보기용

    -- 메시지 속성
    priority            INTEGER NOT NULL DEFAULT 3,    -- 1(높음) ~ 5(낮음)
    importance          importance_type DEFAULT 'normal',
    sensitivity         sensitivity_type DEFAULT 'normal',

    -- 상태 플래그
    flags               message_flag_type[] DEFAULT '{}',

    -- 크기 및 첨부파일
    size                BIGINT NOT NULL DEFAULT 0,
    has_attachment      BOOLEAN NOT NULL DEFAULT false,
    attachment_count    INTEGER NOT NULL DEFAULT 0,

    -- 날짜 정보
    sent_date           TIMESTAMP WITH TIME ZONE,
    received_date       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 전송 정보
    delivery_status     delivery_status_type DEFAULT 'delivered',
    bounce_reason       TEXT,

    -- 보안 및 추적
    spam_score          DECIMAL(5,2),
    is_encrypted        BOOLEAN NOT NULL DEFAULT false,
    read_receipt        BOOLEAN NOT NULL DEFAULT false,
    delivery_receipt    BOOLEAN NOT NULL DEFAULT false,

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 제약 조건
    CONSTRAINT ck_message_priority CHECK (priority BETWEEN 1 AND 5),
    CONSTRAINT ck_message_size CHECK (size >= 0),
    CONSTRAINT ck_message_attachment_count CHECK (attachment_count >= 0)
) PARTITION BY RANGE (received_date);

-- ENUM 타입들
CREATE TYPE importance_type AS ENUM ('low', 'normal', 'high');
CREATE TYPE sensitivity_type AS ENUM ('normal', 'personal', 'private', 'confidential');
CREATE TYPE message_flag_type AS ENUM ('seen', 'answered', 'flagged', 'deleted', 'draft');
CREATE TYPE delivery_status_type AS ENUM ('pending', 'delivered', 'bounced', 'failed');

-- 월별 파티션 생성 함수
CREATE OR REPLACE FUNCTION create_message_partition(partition_date DATE)
RETURNS VOID AS $$
DECLARE
    partition_name TEXT;
    start_date DATE;
    end_date DATE;
BEGIN
    partition_name := 'message_' || TO_CHAR(partition_date, 'YYYY_MM');
    start_date := DATE_TRUNC('month', partition_date);
    end_date := start_date + INTERVAL '1 month';

    EXECUTE format('CREATE TABLE IF NOT EXISTS mail_schema.%I PARTITION OF mail_schema.message
                   FOR VALUES FROM (%L) TO (%L)',
                   partition_name, start_date, end_date);

    -- 파티션별 인덱스 생성
    EXECUTE format('CREATE INDEX IF NOT EXISTS idx_%I_user_received
                   ON mail_schema.%I (received_date DESC)',
                   partition_name, partition_name);
END;
$$ LANGUAGE plpgsql;

-- 현재 월과 다음 월 파티션 생성
SELECT create_message_partition(CURRENT_DATE);
SELECT create_message_partition(CURRENT_DATE + INTERVAL '1 month');
```

#### 2.2.3 메시지 메일함 매핑 테이블 (message_mailbox)

```sql
CREATE TABLE mail_schema.message_mailbox (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id          UUID NOT NULL REFERENCES mail_schema.message(id) ON DELETE CASCADE,
    mailbox_id          UUID NOT NULL REFERENCES mail_schema.mailbox(id) ON DELETE CASCADE,

    -- 메일함별 속성
    flags               message_flag_type[] DEFAULT '{}',
    labels              VARCHAR(50)[] DEFAULT '{}',

    -- 메일함별 날짜 (복사/이동 시 다를 수 있음)
    received_date       TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    read_date           TIMESTAMP WITH TIME ZONE,

    -- 제약 조건
    CONSTRAINT uk_message_mailbox UNIQUE (message_id, mailbox_id)
);
```

#### 2.2.4 첨부파일 테이블 (attachment)

```sql
CREATE TABLE mail_schema.attachment (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id          UUID NOT NULL REFERENCES mail_schema.message(id) ON DELETE CASCADE,

    -- 파일 정보
    filename            VARCHAR(255) NOT NULL,
    original_filename   VARCHAR(255) NOT NULL,
    content_type        VARCHAR(100) NOT NULL,
    content_id          VARCHAR(255), -- 인라인 첨부파일용

    -- 크기 및 체크섬
    size                BIGINT NOT NULL,
    checksum_sha256     VARCHAR(64) NOT NULL,

    -- 저장 정보
    storage_path        VARCHAR(500) NOT NULL,
    storage_type        storage_type_type NOT NULL DEFAULT 'filesystem',

    -- 처리 상태
    scan_status         scan_status_type NOT NULL DEFAULT 'pending',
    scan_result         JSONB,

    -- ECM 연동
    ecm_document_id     VARCHAR(100),
    ecm_version         INTEGER,

    -- 메타데이터
    metadata            JSONB DEFAULT '{}',

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 제약 조건
    CONSTRAINT ck_attachment_size CHECK (size >= 0)
);

CREATE TYPE storage_type_type AS ENUM ('filesystem', 'object_storage', 'ecm');
CREATE TYPE scan_status_type AS ENUM ('pending', 'clean', 'infected', 'error');
```

### 2.3 인증 스키마 (auth_schema)

#### 2.3.1 세션 테이블 (user_session)

```sql
CREATE TABLE auth_schema.user_session (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES user_schema.user(id) ON DELETE CASCADE,

    -- 세션 정보
    session_id          VARCHAR(128) UNIQUE NOT NULL,
    refresh_token       VARCHAR(256) UNIQUE NOT NULL,

    -- 클라이언트 정보
    client_type         client_type_type NOT NULL,
    client_version      VARCHAR(50),
    device_info         JSONB,

    -- 네트워크 정보
    ip_address          INET NOT NULL,
    user_agent          TEXT,
    location_info       JSONB,

    -- 세션 상태
    status              session_status_type NOT NULL DEFAULT 'active',

    -- 시간 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    last_activity_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    expires_at          TIMESTAMP WITH TIME ZONE NOT NULL,

    -- 종료 정보
    terminated_at       TIMESTAMP WITH TIME ZONE,
    termination_reason  VARCHAR(100),

    -- 제약 조건
    CONSTRAINT ck_session_expiry CHECK (expires_at > created_at)
);

CREATE TYPE client_type_type AS ENUM ('web', 'desktop', 'mobile', 'api');
CREATE TYPE session_status_type AS ENUM ('active', 'expired', 'terminated');
```

#### 2.3.2 로그인 이력 테이블 (login_history)

```sql
CREATE TABLE auth_schema.login_history (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID REFERENCES user_schema.user(id),
    employee_id         VARCHAR(20),

    -- 로그인 시도 정보
    attempt_result      login_result_type NOT NULL,
    failure_reason      VARCHAR(100),

    -- 클라이언트 정보
    client_type         client_type_type,
    client_version      VARCHAR(50),
    device_info         JSONB,

    -- 네트워크 정보
    ip_address          INET NOT NULL,
    user_agent          TEXT,
    location_info       JSONB,

    -- 시간 정보
    attempted_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 추가 정보
    additional_info     JSONB DEFAULT '{}'
) PARTITION BY RANGE (attempted_at);

CREATE TYPE login_result_type AS ENUM ('success', 'failure', 'blocked', 'suspicious');

-- 월별 파티션 생성 (성능을 위해)
CREATE TABLE auth_schema.login_history_2024_08 PARTITION OF auth_schema.login_history
    FOR VALUES FROM ('2024-08-01') TO ('2024-09-01');
```

### 2.4 파일 스키마 (file_schema)

#### 2.4.1 파일 메타데이터 테이블 (file_metadata)

```sql
CREATE TABLE file_schema.file_metadata (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- 파일 기본 정보
    filename            VARCHAR(255) NOT NULL,
    original_filename   VARCHAR(255) NOT NULL,
    content_type        VARCHAR(100) NOT NULL,
    size                BIGINT NOT NULL,

    -- 체크섬 및 해시
    checksum_md5        VARCHAR(32),
    checksum_sha256     VARCHAR(64) NOT NULL,

    -- 저장소 정보
    storage_provider    storage_provider_type NOT NULL DEFAULT 'local',
    storage_path        VARCHAR(500) NOT NULL,
    storage_bucket      VARCHAR(100),

    -- 파일 분석 정보
    file_type           VARCHAR(50),
    mime_type           VARCHAR(100),
    encoding            VARCHAR(50),

    -- 이미지/문서 메타데이터
    dimensions          JSONB, -- {"width": 1920, "height": 1080}
    pages               INTEGER,
    duration            INTEGER, -- 비디오/오디오 길이 (초)

    -- 처리 상태
    processing_status   processing_status_type NOT NULL DEFAULT 'pending',
    thumbnail_path      VARCHAR(500),
    preview_path        VARCHAR(500),

    -- 보안 검사
    virus_scan_status   scan_status_type NOT NULL DEFAULT 'pending',
    virus_scan_result   JSONB,

    -- 소유자 및 권한
    owner_id            UUID NOT NULL REFERENCES user_schema.user(id),
    access_level        access_level_type NOT NULL DEFAULT 'private',

    -- 감사 정보
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    accessed_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    -- 제약 조건
    CONSTRAINT ck_file_size CHECK (size >= 0),
    CONSTRAINT ck_file_pages CHECK (pages IS NULL OR pages > 0),
    CONSTRAINT ck_file_duration CHECK (duration IS NULL OR duration >= 0)
);

CREATE TYPE storage_provider_type AS ENUM ('local', 's3', 'azure', 'gcp', 'ecm');
CREATE TYPE processing_status_type AS ENUM ('pending', 'processing', 'completed', 'failed');
CREATE TYPE access_level_type AS ENUM ('private', 'internal', 'public');
```

#### 2.4.2 파일 공유 테이블 (file_share)

```sql
CREATE TABLE file_schema.file_share (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    file_id             UUID NOT NULL REFERENCES file_schema.file_metadata(id) ON DELETE CASCADE,

    -- 공유 정보
    share_token         VARCHAR(128) UNIQUE NOT NULL,
    share_url           VARCHAR(500),

    -- 접근 제어
    password_hash       VARCHAR(255),
    max_downloads       INTEGER,
    download_count      INTEGER NOT NULL DEFAULT 0,

    -- 권한
    permissions         share_permission_type[] NOT NULL DEFAULT '{view}',
    allowed_ips         INET[],

    -- 만료 정보
    created_by          UUID NOT NULL REFERENCES user_schema.user(id),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    expires_at          TIMESTAMP WITH TIME ZONE,

    -- 상태
    is_active           BOOLEAN NOT NULL DEFAULT true,
    last_accessed_at    TIMESTAMP WITH TIME ZONE,

    -- 제약 조건
    CONSTRAINT ck_file_share_downloads CHECK (max_downloads IS NULL OR max_downloads > 0),
    CONSTRAINT ck_file_share_count CHECK (download_count >= 0)
);

CREATE TYPE share_permission_type AS ENUM ('view', 'download', 'comment');
```

## 3. 인덱스 설계

### 3.1 주요 인덱스 전략

```sql
-- 사용자 테이블 인덱스
CREATE UNIQUE INDEX idx_user_employee_id ON user_schema.user (employee_id);
CREATE UNIQUE INDEX idx_user_email ON user_schema.user (email);
CREATE INDEX idx_user_department ON user_schema.user (department_id);
CREATE INDEX idx_user_status ON user_schema.user (status) WHERE status != 'deleted';
CREATE INDEX idx_user_last_login ON user_schema.user (last_login_at DESC);

-- 부서 테이블 인덱스 (계층 구조 최적화)
CREATE INDEX idx_department_path ON user_schema.department USING GIST (path);
CREATE INDEX idx_department_parent ON user_schema.department (parent_id);
CREATE INDEX idx_department_active ON user_schema.department (is_active) WHERE is_active = true;

-- 메시지 테이블 인덱스 (각 파티션에 생성)
CREATE INDEX idx_message_message_id ON mail_schema.message (message_id);
CREATE INDEX idx_message_thread ON mail_schema.message (thread_id, received_date DESC);
CREATE INDEX idx_message_from ON mail_schema.message (from_address);
CREATE INDEX idx_message_subject ON mail_schema.message USING GIN (to_tsvector('korean', subject));
CREATE INDEX idx_message_body ON mail_schema.message USING GIN (to_tsvector('korean', coalesce(body_text, '')));
CREATE INDEX idx_message_flags ON mail_schema.message USING GIN (flags);

-- 메시지-메일함 매핑 인덱스
CREATE INDEX idx_message_mailbox_mailbox ON mail_schema.message_mailbox (mailbox_id, received_date DESC);
CREATE INDEX idx_message_mailbox_flags ON mail_schema.message_mailbox USING GIN (flags);
CREATE INDEX idx_message_mailbox_labels ON mail_schema.message_mailbox USING GIN (labels);

-- 첨부파일 인덱스
CREATE INDEX idx_attachment_message ON mail_schema.attachment (message_id);
CREATE INDEX idx_attachment_filename ON mail_schema.attachment (filename);
CREATE INDEX idx_attachment_content_type ON mail_schema.attachment (content_type);
CREATE INDEX idx_attachment_size ON mail_schema.attachment (size);

-- 세션 테이블 인덱스
CREATE INDEX idx_session_user ON auth_schema.user_session (user_id, created_at DESC);
CREATE INDEX idx_session_activity ON auth_schema.user_session (last_activity_at DESC);
CREATE INDEX idx_session_expires ON auth_schema.user_session (expires_at) WHERE status = 'active';

-- 로그인 이력 인덱스 (각 파티션에 생성)
CREATE INDEX idx_login_history_user ON auth_schema.login_history (user_id, attempted_at DESC);
CREATE INDEX idx_login_history_ip ON auth_schema.login_history (ip_address, attempted_at DESC);
CREATE INDEX idx_login_history_result ON auth_schema.login_history (attempt_result, attempted_at DESC);
```

### 3.2 성능 최적화 인덱스

```sql
-- 복합 인덱스 (자주 사용되는 쿼리 패턴)
CREATE INDEX idx_user_dept_status ON user_schema.user (department_id, status)
    WHERE status IN ('active', 'inactive');

CREATE INDEX idx_message_mailbox_unread ON mail_schema.message_mailbox (mailbox_id, received_date DESC)
    WHERE NOT 'seen' = ANY(flags);

CREATE INDEX idx_message_with_attachment ON mail_schema.message (received_date DESC, size DESC)
    WHERE has_attachment = true;

-- 부분 인덱스 (조건부 인덱스)
CREATE INDEX idx_message_recent ON mail_schema.message (received_date DESC)
    WHERE received_date > (CURRENT_DATE - INTERVAL '30 days');

CREATE INDEX idx_user_active_login ON user_schema.user (last_login_at DESC)
    WHERE status = 'active' AND last_login_at IS NOT NULL;

-- 함수 기반 인덱스
CREATE INDEX idx_user_name_lower ON user_schema.user (LOWER(name));
CREATE INDEX idx_message_subject_lower ON mail_schema.message (LOWER(subject));
```

## 4. 제약 조건 및 트리거

### 4.1 데이터 무결성 제약조건

```sql
-- 사용자 테이블 제약조건
ALTER TABLE user_schema.user
    ADD CONSTRAINT ck_user_email_format
    CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$');

ALTER TABLE user_schema.user
    ADD CONSTRAINT ck_user_phone_format
    CHECK (phone_number IS NULL OR phone_number ~* '^[0-9-+() ]+$');

-- 메시지 테이블 제약조건
ALTER TABLE mail_schema.message
    ADD CONSTRAINT ck_message_addresses_not_empty
    CHECK (jsonb_array_length(to_addresses) > 0 OR
           jsonb_array_length(cc_addresses) > 0 OR
           jsonb_array_length(bcc_addresses) > 0);

-- 첨부파일 제약조건
ALTER TABLE mail_schema.attachment
    ADD CONSTRAINT ck_attachment_filename_not_empty
    CHECK (LENGTH(TRIM(filename)) > 0);

ALTER TABLE mail_schema.attachment
    ADD CONSTRAINT ck_attachment_safe_extension
    CHECK (filename !~* '\.(exe|bat|scr|com|pif|cmd|vbs|js)$');
```

### 4.2 자동화 트리거

```sql
-- 사용자 업데이트 시간 자동 갱신
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_user_updated_at
    BEFORE UPDATE ON user_schema.user
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- 메일함 통계 자동 업데이트
CREATE OR REPLACE FUNCTION update_mailbox_stats()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        -- 메시지 추가 시
        UPDATE mail_schema.mailbox
        SET message_count = message_count + 1,
            unread_count = CASE
                WHEN NOT 'seen' = ANY(NEW.flags) THEN unread_count + 1
                ELSE unread_count
            END,
            total_size = total_size + (
                SELECT size FROM mail_schema.message WHERE id = NEW.message_id
            ),
            updated_at = NOW()
        WHERE id = NEW.mailbox_id;

    ELSIF TG_OP = 'UPDATE' THEN
        -- 플래그 변경 시 읽지 않은 메일 수 조정
        IF OLD.flags != NEW.flags THEN
            UPDATE mail_schema.mailbox
            SET unread_count = unread_count +
                CASE
                    WHEN 'seen' = ANY(OLD.flags) AND NOT 'seen' = ANY(NEW.flags) THEN 1
                    WHEN NOT 'seen' = ANY(OLD.flags) AND 'seen' = ANY(NEW.flags) THEN -1
                    ELSE 0
                END,
                updated_at = NOW()
            WHERE id = NEW.mailbox_id;
        END IF;

    ELSIF TG_OP = 'DELETE' THEN
        -- 메시지 삭제 시
        UPDATE mail_schema.mailbox
        SET message_count = message_count - 1,
            unread_count = CASE
                WHEN NOT 'seen' = ANY(OLD.flags) THEN unread_count - 1
                ELSE unread_count
            END,
            total_size = total_size - (
                SELECT size FROM mail_schema.message WHERE id = OLD.message_id
            ),
            updated_at = NOW()
        WHERE id = OLD.mailbox_id;
    END IF;

    RETURN COALESCE(NEW, OLD);
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_mailbox_stats
    AFTER INSERT OR UPDATE OR DELETE ON mail_schema.message_mailbox
    FOR EACH ROW EXECUTE FUNCTION update_mailbox_stats();

-- 사용자 메일함 용량 업데이트
CREATE OR REPLACE FUNCTION update_user_mailbox_used()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' OR TG_OP = 'UPDATE' THEN
        UPDATE user_schema.user
        SET mailbox_used = (
            SELECT COALESCE(SUM(mb.total_size), 0)
            FROM mail_schema.mailbox mb
            WHERE mb.user_id = (
                SELECT user_id FROM mail_schema.mailbox WHERE id = NEW.mailbox_id
            )
        )
        WHERE id = (
            SELECT user_id FROM mail_schema.mailbox WHERE id = NEW.mailbox_id
        );
    END IF;

    RETURN COALESCE(NEW, OLD);
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tr_user_mailbox_used
    AFTER UPDATE ON mail_schema.mailbox
    FOR EACH ROW
    WHEN (OLD.total_size IS DISTINCT FROM NEW.total_size)
    EXECUTE FUNCTION update_user_mailbox_used();
```

## 5. 보안 및 암호화

### 5.1 데이터 암호화

```sql
-- 암호화 확장 설치
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 민감 정보 암호화 함수
CREATE OR REPLACE FUNCTION encrypt_sensitive_data(data TEXT, key TEXT DEFAULT 'workith_mail_2024')
RETURNS TEXT AS $$
BEGIN
    RETURN encode(pgp_sym_encrypt(data, key), 'base64');
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

CREATE OR REPLACE FUNCTION decrypt_sensitive_data(encrypted_data TEXT, key TEXT DEFAULT 'workith_mail_2024')
RETURNS TEXT AS $$
BEGIN
    RETURN pgp_sym_decrypt(decode(encrypted_data, 'base64'), key);
EXCEPTION
    WHEN others THEN
        RETURN NULL;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;

-- 민감 정보 테이블에 암호화 컬럼 추가 예시
ALTER TABLE user_schema.user
    ADD COLUMN phone_number_encrypted TEXT,
    ADD COLUMN personal_info_encrypted TEXT;
```

### 5.2 접근 제어 (Row Level Security)

```sql
-- RLS 활성화
ALTER TABLE user_schema.user ENABLE ROW LEVEL SECURITY;
ALTER TABLE mail_schema.message ENABLE ROW LEVEL SECURITY;
ALTER TABLE mail_schema.mailbox ENABLE ROW LEVEL SECURITY;

-- 사용자는 자신의 정보만 조회 가능
CREATE POLICY user_self_access ON user_schema.user
    FOR ALL TO authenticated_users
    USING (id = current_user_id());

-- 관리자는 모든 사용자 정보 조회 가능
CREATE POLICY user_admin_access ON user_schema.user
    FOR ALL TO admin_users
    USING (true);

-- 사용자는 자신의 메일함과 메시지만 접근 가능
CREATE POLICY mailbox_owner_access ON mail_schema.mailbox
    FOR ALL TO authenticated_users
    USING (user_id = current_user_id());

CREATE POLICY message_owner_access ON mail_schema.message
    FOR ALL TO authenticated_users
    USING (
        EXISTS (
            SELECT 1 FROM mail_schema.message_mailbox mm
            JOIN mail_schema.mailbox mb ON mm.mailbox_id = mb.id
            WHERE mm.message_id = message.id
            AND mb.user_id = current_user_id()
        )
    );

-- 헬퍼 함수
CREATE OR REPLACE FUNCTION current_user_id()
RETURNS UUID AS $$
BEGIN
    -- 실제 구현에서는 세션에서 사용자 ID를 가져옴
    RETURN current_setting('app.current_user_id', true)::UUID;
END;
$$ LANGUAGE plpgsql SECURITY DEFINER;
```

## 6. 성능 모니터링 및 최적화

### 6.1 성능 모니터링 뷰

```sql
-- 테이블 크기 모니터링
CREATE VIEW admin_schema.table_sizes AS
SELECT
    schemaname,
    tablename,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename)) as total_size,
    pg_size_pretty(pg_relation_size(schemaname||'.'||tablename)) as table_size,
    pg_size_pretty(pg_total_relation_size(schemaname||'.'||tablename) - pg_relation_size(schemaname||'.'||tablename)) as index_size
FROM pg_tables
WHERE schemaname IN ('user_schema', 'mail_schema', 'auth_schema', 'file_schema')
ORDER BY pg_total_relation_size(schemaname||'.'||tablename) DESC;

-- 인덱스 사용률 모니터링
CREATE VIEW admin_schema.index_usage AS
SELECT
    schemaname,
    tablename,
    indexname,
    idx_tup_read,
    idx_tup_fetch,
    CASE
        WHEN idx_tup_read = 0 THEN 0
        ELSE (idx_tup_fetch::float / idx_tup_read::float * 100)::numeric(5,2)
    END as hit_ratio
FROM pg_stat_user_indexes
WHERE schemaname IN ('user_schema', 'mail_schema', 'auth_schema', 'file_schema')
ORDER BY hit_ratio ASC;

-- 슬로우 쿼리 식별을 위한 뷰
CREATE VIEW admin_schema.slow_queries AS
SELECT
    query,
    calls,
    total_time,
    mean_time,
    min_time,
    max_time,
    stddev_time
FROM pg_stat_statements
WHERE mean_time > 1000 -- 1초 이상
ORDER BY mean_time DESC
LIMIT 50;
```

### 6.2 파티션 관리 자동화

```sql
-- 월별 파티션 자동 생성 함수
CREATE OR REPLACE FUNCTION create_monthly_partitions()
RETURNS VOID AS $$
DECLARE
    current_month DATE;
    next_month DATE;
    partition_name TEXT;
BEGIN
    -- 현재 월과 다음 3개월의 파티션 생성
    FOR i IN 0..3 LOOP
        current_month := DATE_TRUNC('month', CURRENT_DATE + (i || ' month')::INTERVAL);
        next_month := current_month + INTERVAL '1 month';

        -- 메시지 파티션
        partition_name := 'message_' || TO_CHAR(current_month, 'YYYY_MM');
        PERFORM create_message_partition(current_month);

        -- 로그인 이력 파티션
        partition_name := 'login_history_' || TO_CHAR(current_month, 'YYYY_MM');
        EXECUTE format('CREATE TABLE IF NOT EXISTS auth_schema.%I PARTITION OF auth_schema.login_history
                       FOR VALUES FROM (%L) TO (%L)',
                       partition_name, current_month, next_month);
    END LOOP;
END;
$$ LANGUAGE plpgsql;

-- 오래된 파티션 삭제 함수
CREATE OR REPLACE FUNCTION drop_old_partitions(retention_months INTEGER DEFAULT 36)
RETURNS VOID AS $$
DECLARE
    partition_record RECORD;
    cutoff_date DATE;
BEGIN
    cutoff_date := DATE_TRUNC('month', CURRENT_DATE - (retention_months || ' month')::INTERVAL);

    -- 오래된 메시지 파티션 삭제
    FOR partition_record IN
        SELECT schemaname, tablename
        FROM pg_tables
        WHERE schemaname = 'mail_schema'
        AND tablename ~ '^message_\d{4}_\d{2}$'
        AND TO_DATE(substring(tablename from '\d{4}_\d{2}$'), 'YYYY_MM') < cutoff_date
    LOOP
        EXECUTE format('DROP TABLE IF EXISTS %I.%I',
                      partition_record.schemaname, partition_record.tablename);
        RAISE NOTICE 'Dropped partition: %.%',
                     partition_record.schemaname, partition_record.tablename;
    END LOOP;
END;
$$ LANGUAGE plpgsql;
```

## 7. 백업 및 복구 전략

### 7.1 백업 설정

```sql
-- 백업 메타데이터 테이블
CREATE TABLE admin_schema.backup_log (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    backup_type         backup_type_type NOT NULL,
    schema_name         VARCHAR(50),
    table_name          VARCHAR(50),
    backup_path         VARCHAR(500) NOT NULL,
    backup_size         BIGINT,
    start_time          TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time            TIMESTAMP WITH TIME ZONE,
    status              backup_status_type NOT NULL DEFAULT 'running',
    error_message       TEXT,

    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TYPE backup_type_type AS ENUM ('full', 'incremental', 'differential');
CREATE TYPE backup_status_type AS ENUM ('running', 'completed', 'failed');
```

### 7.2 데이터 아카이빙

```sql
-- 아카이브 테이블 생성 함수
CREATE OR REPLACE FUNCTION create_archive_table(source_table TEXT, archive_schema TEXT DEFAULT 'archive_schema')
RETURNS VOID AS $$
DECLARE
    archive_table TEXT;
    create_sql TEXT;
BEGIN
    archive_table := archive_schema || '.' || source_table || '_archive';

    -- 아카이브 테이블 생성 (원본 테이블과 동일한 구조)
    EXECUTE format('CREATE TABLE IF NOT EXISTS %s (LIKE %s INCLUDING ALL)',
                   archive_table, source_table);

    -- 아카이브 날짜 컬럼 추가
    EXECUTE format('ALTER TABLE %s ADD COLUMN IF NOT EXISTS archived_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()',
                   archive_table);
END;
$$ LANGUAGE plpgsql;

-- 오래된 데이터 아카이브 함수
CREATE OR REPLACE FUNCTION archive_old_data(
    table_name TEXT,
    date_column TEXT,
    retention_days INTEGER
) RETURNS INTEGER AS $$
DECLARE
    archive_count INTEGER;
    cutoff_date DATE;
BEGIN
    cutoff_date := CURRENT_DATE - retention_days;

    -- 아카이브 테이블 생성
    PERFORM create_archive_table(table_name);

    -- 데이터 이동
    EXECUTE format('
        WITH moved_rows AS (
            DELETE FROM %s
            WHERE %s < %L
            RETURNING *
        )
        INSERT INTO archive_schema.%s_archive
        SELECT *, NOW() as archived_at FROM moved_rows',
        table_name, date_column, cutoff_date, table_name
    );

    GET DIAGNOSTICS archive_count = ROW_COUNT;

    RETURN archive_count;
END;
$$ LANGUAGE plpgsql;
```

---

**문서 작성자**: [데이터베이스 설계자]  
**문서 검토자**: [시니어 DBA], [시스템 아키텍트]
**최종 승인자**: [기술 리드]
**다음 검토일**: 2024-11-14
**관련 문서**: 시스템 아키텍처 설계서, 성능 최적화 가이드, 백업 운영 매뉴얼
