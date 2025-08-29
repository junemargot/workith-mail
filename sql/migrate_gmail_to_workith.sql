-- Gmail 사용자를 wrkth.in 도메인으로 마이그레이션하는 스크립트
-- 작성일: 2025-01-21
-- 목적: Google OAuth 로그인 사용자의 이메일 도메인을 gmail.com에서 wrkth.in으로 변경

-- 백업 테이블 생성 (안전을 위해)
CREATE TABLE IF NOT EXISTS users_backup AS SELECT * FROM users;

-- 현재 Gmail 사용자 확인
SELECT id, email, name, created_at 
FROM users 
WHERE email LIKE '%@gmail.com' OR email LIKE '%@googlemail.com';

-- Gmail 도메인을 wrkth.in으로 변경
-- 트랜잭션으로 처리하여 실패 시 롤백 가능
BEGIN;

-- 이메일 도메인 변경 (gmail.com -> wrkth.in)
UPDATE users 
SET email = REPLACE(email, '@gmail.com', '@wrkth.in'),
    updated_at = NOW()
WHERE email LIKE '%@gmail.com';

-- 이메일 도메인 변경 (googlemail.com -> wrkth.in)
UPDATE users 
SET email = REPLACE(email, '@googlemail.com', '@wrkth.in'),
    updated_at = NOW()
WHERE email LIKE '%@googlemail.com';

-- 변경된 사용자 확인
SELECT id, email, name, updated_at 
FROM users 
WHERE email LIKE '%@wrkth.in'
ORDER BY updated_at DESC;

-- 메시지 테이블의 발신자 주소도 업데이트
UPDATE messages 
SET from_address = REPLACE(from_address, '@gmail.com', '@wrkth.in')
WHERE from_address LIKE '%@gmail.com';

UPDATE messages 
SET from_address = REPLACE(from_address, '@googlemail.com', '@wrkth.in')
WHERE from_address LIKE '%@googlemail.com';

-- 메시지 수신자 주소 업데이트 (JSONB 배열 처리)
-- PostgreSQL의 JSONB 함수를 사용하여 배열 내의 이메일 주소 변경
UPDATE messages
SET to_addresses = (
    SELECT jsonb_agg(
        CASE 
            WHEN elem::text LIKE '%"@gmail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@gmail.com', '@wrkth.in')::text)
            WHEN elem::text LIKE '%"@googlemail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@googlemail.com', '@wrkth.in')::text)
            ELSE elem
        END
    )
    FROM jsonb_array_elements(to_addresses) elem
)
WHERE to_addresses::text LIKE '%gmail.com%' OR to_addresses::text LIKE '%googlemail.com%';

-- CC 주소 업데이트
UPDATE messages
SET cc_addresses = (
    SELECT jsonb_agg(
        CASE 
            WHEN elem::text LIKE '%"@gmail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@gmail.com', '@wrkth.in')::text)
            WHEN elem::text LIKE '%"@googlemail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@googlemail.com', '@wrkth.in')::text)
            ELSE elem
        END
    )
    FROM jsonb_array_elements(cc_addresses) elem
)
WHERE cc_addresses IS NOT NULL 
  AND (cc_addresses::text LIKE '%gmail.com%' OR cc_addresses::text LIKE '%googlemail.com%');

-- BCC 주소 업데이트
UPDATE messages
SET bcc_addresses = (
    SELECT jsonb_agg(
        CASE 
            WHEN elem::text LIKE '%"@gmail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@gmail.com', '@wrkth.in')::text)
            WHEN elem::text LIKE '%"@googlemail.com"%' THEN 
                to_jsonb(REPLACE(elem::text, '@googlemail.com', '@wrkth.in')::text)
            ELSE elem
        END
    )
    FROM jsonb_array_elements(bcc_addresses) elem
)
WHERE bcc_addresses IS NOT NULL 
  AND (bcc_addresses::text LIKE '%gmail.com%' OR bcc_addresses::text LIKE '%googlemail.com%');

-- 변경 사항 확인
SELECT 
    'Users updated' as table_name,
    COUNT(*) as count 
FROM users 
WHERE email LIKE '%@wrkth.in%'
UNION ALL
SELECT 
    'Messages updated (from_address)' as table_name,
    COUNT(*) as count 
FROM messages 
WHERE from_address LIKE '%@wrkth.in%';

-- 모든 변경사항이 정상적으로 완료되면 커밋
-- 문제가 있으면 ROLLBACK; 실행
COMMIT;

-- 검증 쿼리
-- 1. 더 이상 Gmail 도메인 사용자가 없는지 확인
SELECT COUNT(*) as remaining_gmail_users 
FROM users 
WHERE email LIKE '%@gmail.com' OR email LIKE '%@googlemail.com';

-- 2. Workith 도메인으로 변경된 사용자 수 확인
SELECT COUNT(*) as workith_users 
FROM users 
WHERE email LIKE '%@wrkth.in';

-- 3. 중복 이메일 체크 (혹시 충돌이 있는지)
SELECT email, COUNT(*) as count 
FROM users 
GROUP BY email 
HAVING COUNT(*) > 1;