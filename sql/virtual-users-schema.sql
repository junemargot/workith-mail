-- Virtual Mail Users Schema for Postfix/Dovecot
-- Workith Mail Server

-- 가상 도메인 테이블
CREATE TABLE IF NOT EXISTS virtual_domains (
    id SERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    max_users INTEGER DEFAULT 0,  -- 0 = unlimited
    max_aliases INTEGER DEFAULT 0, -- 0 = unlimited
    max_quota BIGINT DEFAULT 0,    -- 0 = unlimited (bytes)
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 사용자 테이블
CREATE TABLE IF NOT EXISTS virtual_users (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER NOT NULL REFERENCES virtual_domains(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,  -- SHA512-CRYPT format
    maildir VARCHAR(255) NOT NULL,
    quota BIGINT DEFAULT 1073741824,  -- 1GB 기본 할당 (bytes)
    local_part VARCHAR(100) NOT NULL, -- email의 @ 앞부분
    active BOOLEAN DEFAULT TRUE,
    is_admin BOOLEAN DEFAULT FALSE,
    last_login TIMESTAMP,
    last_password_change TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    password_expire_days INTEGER DEFAULT 0, -- 0 = never expire
    expires_at TIMESTAMP, -- 계정 만료일
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT unique_email_per_domain UNIQUE(domain_id, local_part)
);

-- 가상 별칭 테이블
CREATE TABLE IF NOT EXISTS virtual_aliases (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER NOT NULL REFERENCES virtual_domains(id) ON DELETE CASCADE,
    source VARCHAR(255) NOT NULL,
    destination VARCHAR(255) NOT NULL,
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(source, destination)
);

-- 메일 포워딩 테이블
CREATE TABLE IF NOT EXISTS virtual_forwardings (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES virtual_users(id) ON DELETE CASCADE,
    destination VARCHAR(255) NOT NULL,
    keep_copy BOOLEAN DEFAULT TRUE, -- 원본 메일함에도 보관 여부
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 접근 제어 테이블 (화이트리스트/블랙리스트)
CREATE TABLE IF NOT EXISTS access_control (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES virtual_users(id) ON DELETE CASCADE,
    domain_id INTEGER REFERENCES virtual_domains(id) ON DELETE CASCADE,
    email_pattern VARCHAR(255) NOT NULL,
    action VARCHAR(20) NOT NULL CHECK (action IN ('ALLOW', 'DENY', 'QUARANTINE')),
    description TEXT,
    priority INTEGER DEFAULT 50,
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CHECK ((user_id IS NOT NULL AND domain_id IS NULL) OR (user_id IS NULL AND domain_id IS NOT NULL))
);

-- 로그인 이력 테이블
CREATE TABLE IF NOT EXISTS login_history (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES virtual_users(id) ON DELETE CASCADE,
    login_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    logout_time TIMESTAMP,
    ip_address INET,
    protocol VARCHAR(10), -- IMAP, POP3, SMTP
    client_info TEXT,
    success BOOLEAN DEFAULT TRUE,
    failure_reason TEXT
);

-- 쿼터 사용량 추적 테이블
CREATE TABLE IF NOT EXISTS quota_usage (
    user_id INTEGER PRIMARY KEY REFERENCES virtual_users(id) ON DELETE CASCADE,
    messages INTEGER DEFAULT 0,
    bytes BIGINT DEFAULT 0,
    last_update TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 인덱스 생성
CREATE INDEX idx_virtual_users_email ON virtual_users(email);
CREATE INDEX idx_virtual_users_domain ON virtual_users(domain_id);
CREATE INDEX idx_virtual_users_active ON virtual_users(active);
CREATE INDEX idx_virtual_aliases_source ON virtual_aliases(source);
CREATE INDEX idx_virtual_aliases_destination ON virtual_aliases(destination);
CREATE INDEX idx_access_control_user ON access_control(user_id) WHERE user_id IS NOT NULL;
CREATE INDEX idx_access_control_domain ON access_control(domain_id) WHERE domain_id IS NOT NULL;
CREATE INDEX idx_login_history_user ON login_history(user_id);
CREATE INDEX idx_login_history_time ON login_history(login_time DESC);

-- 트리거 함수: updated_at 자동 업데이트
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 트리거 생성
CREATE TRIGGER update_virtual_domains_updated_at BEFORE UPDATE ON virtual_domains
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_virtual_users_updated_at BEFORE UPDATE ON virtual_users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_virtual_aliases_updated_at BEFORE UPDATE ON virtual_aliases
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_access_control_updated_at BEFORE UPDATE ON access_control
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();

-- 도메인별 사용량 집계 뷰
CREATE OR REPLACE VIEW domain_usage AS
SELECT 
    vd.id as domain_id,
    vd.name as domain_name,
    COUNT(DISTINCT vu.id) as user_count,
    COUNT(DISTINCT va.id) as alias_count,
    COALESCE(SUM(qu.bytes), 0) as total_bytes_used,
    COALESCE(SUM(vu.quota), 0) as total_quota_allocated,
    vd.max_users,
    vd.max_quota
FROM virtual_domains vd
LEFT JOIN virtual_users vu ON vd.id = vu.domain_id AND vu.active = true
LEFT JOIN virtual_aliases va ON vd.id = va.domain_id AND va.active = true
LEFT JOIN quota_usage qu ON vu.id = qu.user_id
GROUP BY vd.id, vd.name, vd.max_users, vd.max_quota;

-- 함수: 패스워드 생성 (SHA512-CRYPT)
CREATE OR REPLACE FUNCTION generate_password_hash(plain_password TEXT)
RETURNS TEXT AS $$
DECLARE
    salt TEXT;
BEGIN
    -- 랜덤 salt 생성
    salt := encode(gen_random_bytes(16), 'base64');
    -- SHA512-CRYPT 형식으로 반환 (실제로는 애플리케이션에서 처리)
    -- 여기서는 placeholder로 반환
    RETURN '{SHA512-CRYPT}' || encode(digest(plain_password || salt, 'sha512'), 'hex');
END;
$$ LANGUAGE plpgsql;

-- 함수: 메일 주소 검증
CREATE OR REPLACE FUNCTION validate_email(email TEXT)
RETURNS BOOLEAN AS $$
BEGIN
    RETURN email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$';
END;
$$ LANGUAGE plpgsql;

-- 초기 데이터 삽입
INSERT INTO virtual_domains (name, description) 
VALUES ('wrkth.in', 'Primary mail domain for Workith')
ON CONFLICT (name) DO NOTHING;

-- 테스트 사용자 생성 (개발 환경용)
-- 비밀번호는 실제 환경에서 적절히 암호화해야 함
DO $$
DECLARE
    domain_id INTEGER;
BEGIN
    SELECT id INTO domain_id FROM virtual_domains WHERE name = 'wrkth.in';
    
    -- 관리자 계정
    INSERT INTO virtual_users (
        domain_id, 
        email, 
        password, 
        maildir, 
        local_part, 
        is_admin,
        quota
    ) VALUES (
        domain_id,
        'admin@wrkth.in',
        '{SHA512-CRYPT}$6$salt$hashed_password', -- 실제로는 적절한 해시값 사용
        'wrkth.in/admin/',
        'admin',
        true,
        5368709120  -- 5GB
    ) ON CONFLICT (email) DO NOTHING;
    
    -- 테스트 사용자
    INSERT INTO virtual_users (
        domain_id,
        email,
        password,
        maildir,
        local_part,
        quota
    ) VALUES (
        domain_id,
        'test@wrkth.in',
        '{SHA512-CRYPT}$6$salt$hashed_password', -- 실제로는 적절한 해시값 사용
        'wrkth.in/test/',
        'test',
        1073741824  -- 1GB
    ) ON CONFLICT (email) DO NOTHING;
    
    -- 별칭 생성
    INSERT INTO virtual_aliases (domain_id, source, destination)
    VALUES 
        (domain_id, 'postmaster@wrkth.in', 'admin@wrkth.in'),
        (domain_id, 'webmaster@wrkth.in', 'admin@wrkth.in'),
        (domain_id, 'info@wrkth.in', 'admin@wrkth.in')
    ON CONFLICT (source, destination) DO NOTHING;
END $$;

-- 권한 부여
GRANT SELECT ON virtual_domains, virtual_users, virtual_aliases TO mail_user;
GRANT INSERT, UPDATE ON quota_usage, login_history TO mail_user;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA public TO mail_user;