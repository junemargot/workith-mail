-- 중복 메일박스 문제 해결 SQL 스크립트
-- 실행 전 백업 권장!

-- 1. 현재 중복 상황 확인
SELECT u.email, m.type, COUNT(*) as duplicate_count
FROM mailboxes m
JOIN users u ON m.user_id = u.id
GROUP BY u.email, m.type
HAVING COUNT(*) > 1
ORDER BY duplicate_count DESC;

-- 2. 중복된 메일박스의 메시지를 가장 오래된 메일박스로 이동
WITH duplicate_mailboxes AS (
    SELECT 
        m.id,
        m.user_id,
        m.type,
        m.created_at,
        ROW_NUMBER() OVER (PARTITION BY m.user_id, m.type ORDER BY m.created_at) as rn
    FROM mailboxes m
)
UPDATE messages msg
SET mailbox_id = (
    SELECT dm.id 
    FROM duplicate_mailboxes dm 
    WHERE dm.user_id = (SELECT user_id FROM mailboxes WHERE id = msg.mailbox_id)
    AND dm.type = (SELECT type FROM mailboxes WHERE id = msg.mailbox_id)
    AND dm.rn = 1
)
WHERE mailbox_id IN (
    SELECT id 
    FROM duplicate_mailboxes 
    WHERE rn > 1
);

-- 3. 중복 메일박스 삭제 (가장 오래된 것만 유지)
WITH duplicate_mailboxes AS (
    SELECT 
        m.id,
        m.user_id,
        m.type,
        m.created_at,
        ROW_NUMBER() OVER (PARTITION BY m.user_id, m.type ORDER BY m.created_at) as rn
    FROM mailboxes m
)
DELETE FROM mailboxes
WHERE id IN (
    SELECT id 
    FROM duplicate_mailboxes 
    WHERE rn > 1
);

-- 4. UNIQUE 제약조건 추가 (user_id + type 조합)
ALTER TABLE mailboxes 
ADD CONSTRAINT uk_mailboxes_user_type 
UNIQUE (user_id, type);

-- 5. 인덱스 추가 (성능 최적화)
CREATE INDEX IF NOT EXISTS idx_mailboxes_user_type 
ON mailboxes(user_id, type);

-- 6. 메일박스 생성 로그 테이블 (문제 추적용)
CREATE TABLE IF NOT EXISTS mailbox_creation_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    mailbox_type VARCHAR(20) NOT NULL,
    creation_status VARCHAR(20) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 7. 결과 확인
SELECT 
    'Total Users' as metric, 
    COUNT(DISTINCT id) as count 
FROM users
UNION ALL
SELECT 
    'Total Mailboxes' as metric, 
    COUNT(*) as count 
FROM mailboxes
UNION ALL
SELECT 
    'Users with INBOX' as metric, 
    COUNT(DISTINCT user_id) as count 
FROM mailboxes 
WHERE type = 'INBOX'
UNION ALL
SELECT 
    'Duplicate Check' as metric, 
    COUNT(*) as count 
FROM (
    SELECT user_id, type, COUNT(*) as cnt
    FROM mailboxes
    GROUP BY user_id, type
    HAVING COUNT(*) > 1
) as duplicates;

-- 8. 모든 사용자가 필수 메일박스를 가지고 있는지 확인
SELECT u.email, 
       MAX(CASE WHEN m.type = 'INBOX' THEN 1 ELSE 0 END) as has_inbox,
       MAX(CASE WHEN m.type = 'SENT' THEN 1 ELSE 0 END) as has_sent,
       MAX(CASE WHEN m.type = 'DRAFTS' THEN 1 ELSE 0 END) as has_drafts,
       MAX(CASE WHEN m.type = 'TRASH' THEN 1 ELSE 0 END) as has_trash
FROM users u
LEFT JOIN mailboxes m ON u.id = m.user_id
GROUP BY u.id, u.email
HAVING 
    MAX(CASE WHEN m.type = 'INBOX' THEN 1 ELSE 0 END) = 0 OR
    MAX(CASE WHEN m.type = 'SENT' THEN 1 ELSE 0 END) = 0 OR
    MAX(CASE WHEN m.type = 'DRAFTS' THEN 1 ELSE 0 END) = 0 OR
    MAX(CASE WHEN m.type = 'TRASH' THEN 1 ELSE 0 END) = 0;