-- 메일 수신 스키마 추가
-- wrkth.in 도메인 사용자들이 외부에서 메일을 수신할 수 있도록 스키마 확장

-- 1. 수신 메일 메타데이터 테이블 (기존 messages 테이블 활용 또는 확장)
ALTER TABLE messages ADD COLUMN IF NOT EXISTS s3_bucket VARCHAR(255);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS s3_key VARCHAR(500);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS raw_headers TEXT;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS spam_score DECIMAL(5,2);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS spam_status VARCHAR(50);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS dkim_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS spf_verified BOOLEAN DEFAULT FALSE;
ALTER TABLE messages ADD COLUMN IF NOT EXISTS ses_message_id VARCHAR(255);
ALTER TABLE messages ADD COLUMN IF NOT EXISTS received_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP;

-- 2. 가상 메일박스 테이블 (Dovecot 연동용)
CREATE TABLE IF NOT EXISTS virtual_mailboxes (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    email_address VARCHAR(255) NOT NULL UNIQUE,
    mailbox_path VARCHAR(500) NOT NULL,
    quota_mb INTEGER DEFAULT 1024,
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. 가상 별칭 테이블 (이메일 포워딩/별칭)
CREATE TABLE IF NOT EXISTS virtual_aliases (
    id SERIAL PRIMARY KEY,
    source_email VARCHAR(255) NOT NULL,
    destination_email VARCHAR(255) NOT NULL,
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(source_email, destination_email)
);

-- 4. 도메인 테이블
CREATE TABLE IF NOT EXISTS mail_domains (
    id SERIAL PRIMARY KEY,
    domain_name VARCHAR(255) NOT NULL UNIQUE,
    is_active BOOLEAN DEFAULT TRUE,
    is_default BOOLEAN DEFAULT FALSE,
    max_users INTEGER DEFAULT 1000,
    max_aliases INTEGER DEFAULT 1000,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 5. 메일 수신 로그 테이블
CREATE TABLE IF NOT EXISTS mail_reception_logs (
    id SERIAL PRIMARY KEY,
    ses_message_id VARCHAR(255),
    from_address VARCHAR(500),
    to_addresses TEXT,
    subject VARCHAR(1000),
    processing_status VARCHAR(50), -- 'received', 'processing', 'delivered', 'failed'
    error_message TEXT,
    lambda_request_id VARCHAR(255),
    s3_bucket VARCHAR(255),
    s3_key VARCHAR(500),
    received_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP
);

-- 6. 사용자별 메일 설정 테이블
CREATE TABLE IF NOT EXISTS user_mail_settings (
    id SERIAL PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    auto_reply_enabled BOOLEAN DEFAULT FALSE,
    auto_reply_message TEXT,
    forward_enabled BOOLEAN DEFAULT FALSE,
    forward_address VARCHAR(255),
    spam_filter_level VARCHAR(20) DEFAULT 'medium', -- 'low', 'medium', 'high'
    signature TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id)
);

-- 7. 인덱스 생성
CREATE INDEX IF NOT EXISTS idx_messages_ses_message_id ON messages(ses_message_id);
CREATE INDEX IF NOT EXISTS idx_messages_received_at ON messages(received_at);
CREATE INDEX IF NOT EXISTS idx_virtual_mailboxes_email ON virtual_mailboxes(email_address);
CREATE INDEX IF NOT EXISTS idx_virtual_mailboxes_user_id ON virtual_mailboxes(user_id);
CREATE INDEX IF NOT EXISTS idx_virtual_aliases_source ON virtual_aliases(source_email);
CREATE INDEX IF NOT EXISTS idx_mail_reception_logs_ses_id ON mail_reception_logs(ses_message_id);
CREATE INDEX IF NOT EXISTS idx_mail_reception_logs_status ON mail_reception_logs(processing_status);

-- 8. 기본 도메인 데이터 삽입
INSERT INTO mail_domains (domain_name, is_active, is_default) 
VALUES 
    ('wrkth.in', true, true),
    ('dev.wrkth.in', true, false)
ON CONFLICT (domain_name) DO NOTHING;

-- 9. 테스트용 가상 메일박스 생성 (기존 사용자가 있다면)
-- 이 부분은 실제 사용자 데이터가 있을 때 실행
-- INSERT INTO virtual_mailboxes (user_id, email_address, mailbox_path)
-- SELECT id, email, CONCAT('/var/mail/wrkth.in/', LOWER(username))
-- FROM users
-- WHERE email LIKE '%@wrkth.in'
-- ON CONFLICT (email_address) DO NOTHING;

-- 10. 함수: 이메일 주소로 사용자 ID 찾기
CREATE OR REPLACE FUNCTION get_user_id_by_email(email_addr VARCHAR)
RETURNS INTEGER AS $$
DECLARE
    user_id_result INTEGER;
BEGIN
    -- 먼저 virtual_mailboxes에서 확인
    SELECT user_id INTO user_id_result
    FROM virtual_mailboxes
    WHERE email_address = email_addr AND active = true;
    
    -- 없으면 users 테이블에서 확인
    IF user_id_result IS NULL THEN
        SELECT id INTO user_id_result
        FROM users
        WHERE email = email_addr;
    END IF;
    
    RETURN user_id_result;
END;
$$ LANGUAGE plpgsql;

-- 11. 트리거: virtual_mailboxes 업데이트 시 updated_at 갱신
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER update_virtual_mailboxes_updated_at 
    BEFORE UPDATE ON virtual_mailboxes
    FOR EACH ROW 
    EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER update_user_mail_settings_updated_at 
    BEFORE UPDATE ON user_mail_settings
    FOR EACH ROW 
    EXECUTE FUNCTION update_updated_at_column();

-- 12. 뷰: 사용자별 수신 메일 요약
CREATE OR REPLACE VIEW user_mail_summary AS
SELECT 
    u.id as user_id,
    u.username,
    u.email,
    COUNT(DISTINCT m.id) as total_messages,
    COUNT(DISTINCT CASE WHEN m.is_read = false THEN m.id END) as unread_messages,
    MAX(m.received_at) as last_received_at,
    vm.quota_mb,
    vm.mailbox_path
FROM users u
LEFT JOIN virtual_mailboxes vm ON u.id = vm.user_id
LEFT JOIN messages m ON u.id = m.recipient_id
GROUP BY u.id, u.username, u.email, vm.quota_mb, vm.mailbox_path;

-- 권한 부여 (mail_user가 데이터베이스 사용자라고 가정)
GRANT ALL ON ALL TABLES IN SCHEMA public TO mail_user;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO mail_user;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA public TO mail_user;