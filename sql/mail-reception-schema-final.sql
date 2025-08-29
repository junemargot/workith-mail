-- 메일 수신 스키마 최종 수정
-- 기존 테이블 구조에 맞춰 수정

-- 1. 함수 삭제 후 재생성: 이메일 주소로 사용자 ID 찾기 (UUID 타입)
DROP FUNCTION IF EXISTS get_user_id_by_email(VARCHAR);
CREATE OR REPLACE FUNCTION get_user_id_by_email(email_addr VARCHAR)
RETURNS UUID AS $$
DECLARE
    user_id_result UUID;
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

-- 2. 뷰: 사용자별 수신 메일 요약 (수정된 버전)
DROP VIEW IF EXISTS user_mail_summary;
CREATE OR REPLACE VIEW user_mail_summary AS
SELECT 
    u.id as user_id,
    u.name as user_name,
    u.email,
    COUNT(DISTINCT m.id) as total_messages,
    COUNT(DISTINCT CASE WHEN m.is_read = false THEN m.id END) as unread_messages,
    MAX(m.received_at) as last_received_at,
    vm.quota_mb,
    vm.mailbox_path
FROM users u
LEFT JOIN virtual_mailboxes vm ON u.id = vm.user_id
LEFT JOIN messages m ON u.id = m.user_id
GROUP BY u.id, u.name, u.email, vm.quota_mb, vm.mailbox_path;

-- 3. 테스트 사용자의 가상 메일박스 생성 (수정된 버전)
-- 먼저 테스트 사용자 생성 (이미 존재하면 무시)
INSERT INTO users (id, name, email, employee_id, role, status, created_at, updated_at)
VALUES 
    (gen_random_uuid(), 'Test User', 'testuser@wrkth.in', 'EMP-TEST-001', 'USER', 'ACTIVE', NOW(), NOW()),
    (gen_random_uuid(), 'Admin User', 'admin@wrkth.in', 'EMP-ADMIN-001', 'ADMIN', 'ACTIVE', NOW(), NOW()),
    (gen_random_uuid(), 'Dev User', 'dev@dev.wrkth.in', 'EMP-DEV-001', 'USER', 'ACTIVE', NOW(), NOW())
ON CONFLICT (email) DO NOTHING;

-- 테스트 사용자들의 가상 메일박스 생성
INSERT INTO virtual_mailboxes (user_id, email_address, mailbox_path)
SELECT id, email, CONCAT('/var/mail/wrkth.in/', REPLACE(LOWER(email), '@', '_at_'))
FROM users
WHERE email IN ('testuser@wrkth.in', 'admin@wrkth.in', 'dev@dev.wrkth.in')
ON CONFLICT (email_address) DO NOTHING;

-- 4. 기존 사용자들의 가상 메일박스 자동 생성
INSERT INTO virtual_mailboxes (user_id, email_address, mailbox_path)
SELECT id, email, CONCAT('/var/mail/wrkth.in/', REPLACE(LOWER(email), '@', '_at_'))
FROM users
WHERE email LIKE '%@wrkth.in' OR email LIKE '%@dev.wrkth.in'
ON CONFLICT (email_address) DO NOTHING;

-- 5. 권한 재부여
GRANT ALL ON ALL TABLES IN SCHEMA public TO mail_user;
GRANT ALL ON ALL SEQUENCES IN SCHEMA public TO mail_user;
GRANT EXECUTE ON ALL FUNCTIONS IN SCHEMA public TO mail_user;

-- 6. 확인 쿼리
SELECT 
    u.name,
    u.email,
    vm.mailbox_path,
    vm.active
FROM users u
JOIN virtual_mailboxes vm ON u.id = vm.user_id
ORDER BY u.email;