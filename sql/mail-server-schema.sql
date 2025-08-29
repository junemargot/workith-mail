-- Workith Mail Server PostgreSQL Schema
-- 가상 메일 서버를 위한 데이터베이스 스키마

-- 가상 도메인 테이블
CREATE TABLE IF NOT EXISTS virtual_domains (
    id SERIAL PRIMARY KEY,
    domain VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 가상 사용자 테이블
CREATE TABLE IF NOT EXISTS virtual_users (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER REFERENCES virtual_domains(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL, -- bcrypt 해시
    name VARCHAR(255),
    quota INTEGER DEFAULT 1024, -- MB 단위
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_login TIMESTAMP
);

-- 가상 별칭 테이블
CREATE TABLE IF NOT EXISTS virtual_aliases (
    id SERIAL PRIMARY KEY,
    domain_id INTEGER REFERENCES virtual_domains(id) ON DELETE CASCADE,
    source VARCHAR(255) NOT NULL,
    destination VARCHAR(255) NOT NULL,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(source, destination)
);

-- 릴레이 도메인 테이블
CREATE TABLE IF NOT EXISTS relay_domains (
    id SERIAL PRIMARY KEY,
    domain VARCHAR(255) NOT NULL UNIQUE,
    relay_host VARCHAR(255),
    relay_port INTEGER DEFAULT 25,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 메일 로그 테이블
CREATE TABLE IF NOT EXISTS mail_logs (
    id SERIAL PRIMARY KEY,
    message_id VARCHAR(255),
    from_address VARCHAR(255),
    to_address TEXT,
    subject TEXT,
    status VARCHAR(50),
    size INTEGER,
    relay_info TEXT,
    error_message TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 스팸 규칙 테이블
CREATE TABLE IF NOT EXISTS spam_rules (
    id SERIAL PRIMARY KEY,
    rule_type VARCHAR(50), -- blacklist, whitelist, regex
    pattern VARCHAR(500),
    action VARCHAR(50), -- reject, quarantine, tag
    score FLOAT DEFAULT 0,
    description TEXT,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 접근 제어 목록
CREATE TABLE IF NOT EXISTS access_control (
    id SERIAL PRIMARY KEY,
    ip_address INET,
    domain VARCHAR(255),
    action VARCHAR(50), -- allow, deny, relay
    description TEXT,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 자동 응답 테이블
CREATE TABLE IF NOT EXISTS autoresponders (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES virtual_users(id) ON DELETE CASCADE,
    subject VARCHAR(255),
    message TEXT,
    start_date DATE,
    end_date DATE,
    active BOOLEAN DEFAULT false,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 메일 필터 테이블
CREATE TABLE IF NOT EXISTS mail_filters (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES virtual_users(id) ON DELETE CASCADE,
    filter_name VARCHAR(255),
    conditions JSONB, -- JSON 형식의 필터 조건
    actions JSONB, -- JSON 형식의 필터 동작
    priority INTEGER DEFAULT 0,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 메일 포워딩 테이블
CREATE TABLE IF NOT EXISTS mail_forwards (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES virtual_users(id) ON DELETE CASCADE,
    forward_to VARCHAR(255) NOT NULL,
    keep_copy BOOLEAN DEFAULT true,
    active BOOLEAN DEFAULT true,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 메일 통계 테이블
CREATE TABLE IF NOT EXISTS mail_statistics (
    id SERIAL PRIMARY KEY,
    date DATE NOT NULL,
    domain_id INTEGER REFERENCES virtual_domains(id),
    sent_count INTEGER DEFAULT 0,
    received_count INTEGER DEFAULT 0,
    spam_count INTEGER DEFAULT 0,
    virus_count INTEGER DEFAULT 0,
    bounced_count INTEGER DEFAULT 0,
    total_size BIGINT DEFAULT 0,
    UNIQUE(date, domain_id)
);

-- 인덱스 생성
CREATE INDEX idx_virtual_users_email ON virtual_users(email);
CREATE INDEX idx_virtual_users_domain ON virtual_users(domain_id);
CREATE INDEX idx_virtual_aliases_source ON virtual_aliases(source);
CREATE INDEX idx_mail_logs_created ON mail_logs(created_at);
CREATE INDEX idx_mail_logs_message_id ON mail_logs(message_id);
CREATE INDEX idx_mail_statistics_date ON mail_statistics(date);

-- 기본 도메인 추가
INSERT INTO virtual_domains (domain, description) 
VALUES ('wrkth.in', 'Primary mail domain')
ON CONFLICT (domain) DO NOTHING;

-- 테스트 사용자 추가 (비밀번호: admin123 - bcrypt 해시)
INSERT INTO virtual_users (domain_id, email, password, name, quota) 
VALUES (
    (SELECT id FROM virtual_domains WHERE domain = 'wrkth.in'),
    'admin@wrkth.in',
    '$2a$10$N9qo8uLOickgx2ZMRZoMye/CZpLNA5V7v2qGKQ2xO6H5zQxU6FqI6',
    'Administrator',
    5120
)
ON CONFLICT (email) DO NOTHING;

-- 포스트마스터 별칭 추가
INSERT INTO virtual_aliases (domain_id, source, destination)
VALUES (
    (SELECT id FROM virtual_domains WHERE domain = 'wrkth.in'),
    'postmaster@wrkth.in',
    'admin@wrkth.in'
)
ON CONFLICT (source, destination) DO NOTHING;

-- 업데이트 트리거 함수
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

-- 업데이트 트리거 생성
CREATE TRIGGER update_virtual_domains_updated_at BEFORE UPDATE ON virtual_domains
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();
    
CREATE TRIGGER update_virtual_users_updated_at BEFORE UPDATE ON virtual_users
    FOR EACH ROW EXECUTE FUNCTION update_updated_at_column();