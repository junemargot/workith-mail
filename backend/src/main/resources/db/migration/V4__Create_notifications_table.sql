-- Notifications 테이블 생성
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    type VARCHAR(50) NOT NULL,
    title VARCHAR(255) NOT NULL,
    content TEXT,
    reference_id VARCHAR(255),
    reference_type VARCHAR(50),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 인덱스 생성
CREATE INDEX idx_notifications_user_id ON notifications(user_id);
CREATE INDEX idx_notifications_user_read ON notifications(user_id, is_read);
CREATE INDEX idx_notifications_created_at ON notifications(created_at DESC);
CREATE INDEX idx_notifications_reference ON notifications(reference_id, reference_type);

-- 알림 타입 체크 제약조건
ALTER TABLE notifications ADD CONSTRAINT chk_notification_type 
    CHECK (type IN ('NEW_MESSAGE', 'MESSAGE_READ', 'MESSAGE_MOVED', 'MESSAGE_DELETED', 'FILTER_EXECUTED', 'SYSTEM_ALERT'));

-- 코멘트 추가
COMMENT ON TABLE notifications IS '사용자 알림 테이블';
COMMENT ON COLUMN notifications.id IS '알림 ID';
COMMENT ON COLUMN notifications.user_id IS '사용자 ID';
COMMENT ON COLUMN notifications.type IS '알림 유형';
COMMENT ON COLUMN notifications.title IS '알림 제목';
COMMENT ON COLUMN notifications.content IS '알림 내용';
COMMENT ON COLUMN notifications.reference_id IS '참조 객체 ID (메시지 ID 등)';
COMMENT ON COLUMN notifications.reference_type IS '참조 객체 타입 (MESSAGE, FILTER 등)';
COMMENT ON COLUMN notifications.is_read IS '읽음 여부';
COMMENT ON COLUMN notifications.read_at IS '읽은 시간';
COMMENT ON COLUMN notifications.created_at IS '생성 시간';
COMMENT ON COLUMN notifications.updated_at IS '수정 시간';