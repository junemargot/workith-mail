-- Fix duplicate mailboxes and add unique constraint
-- 중복된 메일박스를 정리하고 UNIQUE 제약조건을 추가하여 근본적인 중복 방지

-- 1. 임시 테이블 생성하여 보존할 메일박스 ID 저장
CREATE TEMP TABLE mailboxes_to_keep AS
SELECT DISTINCT ON (user_id, type) 
    id,
    user_id,
    type,
    created_at
FROM mailboxes
WHERE type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH')
ORDER BY user_id, type, created_at ASC;  -- 가장 먼저 생성된 것을 유지

-- 2. 중복된 메일박스의 메시지를 보존할 메일박스로 이동
-- 먼저 메시지 이동을 위한 임시 함수 생성
CREATE OR REPLACE FUNCTION migrate_messages_to_primary_mailbox()
RETURNS void AS $$
DECLARE
    duplicate_record RECORD;
    primary_mailbox_id UUID;
BEGIN
    FOR duplicate_record IN 
        SELECT m.id as duplicate_id, m.user_id, m.type
        FROM mailboxes m
        WHERE m.type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH')
        AND m.id NOT IN (SELECT id FROM mailboxes_to_keep)
    LOOP
        -- 유지할 메일박스 ID 찾기
        SELECT id INTO primary_mailbox_id
        FROM mailboxes_to_keep
        WHERE user_id = duplicate_record.user_id 
        AND type = duplicate_record.type;
        
        -- 메시지 이동
        IF primary_mailbox_id IS NOT NULL THEN
            UPDATE messages 
            SET mailbox_id = primary_mailbox_id
            WHERE mailbox_id = duplicate_record.duplicate_id;
            
            RAISE NOTICE 'Migrated messages from duplicate mailbox % to primary mailbox %', 
                duplicate_record.duplicate_id, primary_mailbox_id;
        END IF;
    END LOOP;
END;
$$ LANGUAGE plpgsql;

-- 메시지 마이그레이션 실행
SELECT migrate_messages_to_primary_mailbox();

-- 3. 중복된 메일박스 삭제
DELETE FROM mailboxes 
WHERE type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH')
AND id NOT IN (SELECT id FROM mailboxes_to_keep);

-- 4. 메시지 카운트 재계산
UPDATE mailboxes m
SET 
    total_count = (SELECT COUNT(*) FROM messages WHERE mailbox_id = m.id),
    unread_count = (SELECT COUNT(*) FROM messages WHERE mailbox_id = m.id AND is_read = false)
WHERE type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH');

-- 5. 임시 함수 삭제
DROP FUNCTION migrate_messages_to_primary_mailbox();

-- 6. UNIQUE 제약조건 추가 (user_id + type 조합)
-- 시스템 메일박스(INBOX, SENT, DRAFTS, TRASH)에 대해서만 적용
ALTER TABLE mailboxes 
ADD CONSTRAINT uk_mailboxes_user_type 
UNIQUE (user_id, type);

-- 7. 추가 인덱스 생성 (성능 최적화)
CREATE INDEX IF NOT EXISTS idx_mailboxes_user_type 
ON mailboxes(user_id, type) 
WHERE type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH');

-- 8. 커스텀 메일박스에 대한 유니크 제약조건 (user_id + name + parent_id)
-- 같은 부모 아래에 같은 이름의 메일박스가 생성되는 것을 방지
ALTER TABLE mailboxes 
ADD CONSTRAINT uk_mailboxes_user_name_parent 
UNIQUE (user_id, name, parent_id);

-- 9. 로그 테이블 생성 (문제 추적용)
CREATE TABLE IF NOT EXISTS mailbox_creation_logs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID NOT NULL,
    mailbox_type VARCHAR(20),
    action VARCHAR(50),
    details TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_mailbox_creation_logs_user_id ON mailbox_creation_logs(user_id);
CREATE INDEX idx_mailbox_creation_logs_created_at ON mailbox_creation_logs(created_at DESC);

-- 10. 정리 및 통계 출력
DO $$
DECLARE
    total_users INTEGER;
    users_with_proper_mailboxes INTEGER;
BEGIN
    SELECT COUNT(DISTINCT id) INTO total_users FROM users;
    
    SELECT COUNT(DISTINCT u.id) INTO users_with_proper_mailboxes
    FROM users u
    WHERE EXISTS (SELECT 1 FROM mailboxes WHERE user_id = u.id AND type = 'INBOX')
      AND EXISTS (SELECT 1 FROM mailboxes WHERE user_id = u.id AND type = 'SENT')
      AND EXISTS (SELECT 1 FROM mailboxes WHERE user_id = u.id AND type = 'DRAFTS')
      AND EXISTS (SELECT 1 FROM mailboxes WHERE user_id = u.id AND type = 'TRASH');
    
    RAISE NOTICE 'Migration complete. Total users: %, Users with all default mailboxes: %', 
        total_users, users_with_proper_mailboxes;
END $$;