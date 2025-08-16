-- V6__Add_minio_columns_to_attachments.sql
-- Phase 1 MVP MinIO 지원을 위한 첨부파일 테이블 확장
-- 기존 attachments 테이블에 MinIO 관련 컬럼 추가

-- MinIO 관련 컬럼들이 없는 경우에만 추가
DO $$
BEGIN
    -- minio_object_key 컬럼 추가 (MinIO 객체 키)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'minio_object_key') THEN
        ALTER TABLE attachments ADD COLUMN minio_object_key VARCHAR(500);
        COMMENT ON COLUMN attachments.minio_object_key IS 'MinIO 객체 키 (Phase 1 MVP)';
    END IF;
    
    -- minio_bucket 컬럼 추가 (MinIO 버킷명)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'minio_bucket') THEN
        ALTER TABLE attachments ADD COLUMN minio_bucket VARCHAR(255);
        COMMENT ON COLUMN attachments.minio_bucket IS 'MinIO 버킷명 (Phase 1: workith-mail-attachments)';
    END IF;
    
    -- file_hash 컬럼 추가 (파일 해시)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'file_hash') THEN
        ALTER TABLE attachments ADD COLUMN file_hash VARCHAR(64);
        COMMENT ON COLUMN attachments.file_hash IS '파일 SHA-256 해시';
    END IF;
    
    -- thumbnail_key 컬럼 추가 (썸네일 객체 키 - Phase 2 준비)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'thumbnail_key') THEN
        ALTER TABLE attachments ADD COLUMN thumbnail_key VARCHAR(500);
        COMMENT ON COLUMN attachments.thumbnail_key IS '썸네일 객체 키 (Phase 2에서 구현)';
    END IF;
    
    -- migrated_to_minio 컬럼 추가 (MinIO 마이그레이션 상태)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'migrated_to_minio') THEN
        ALTER TABLE attachments ADD COLUMN migrated_to_minio BOOLEAN DEFAULT FALSE;
        COMMENT ON COLUMN attachments.migrated_to_minio IS 'MinIO 마이그레이션 완료 여부';
    END IF;
    
    -- migrated_at 컬럼 추가 (마이그레이션 일시)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'migrated_at') THEN
        ALTER TABLE attachments ADD COLUMN migrated_at TIMESTAMP;
        COMMENT ON COLUMN attachments.migrated_at IS 'MinIO 마이그레이션 일시';
    END IF;
    
    -- user_id 컬럼 추가 (업로드 사용자)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'user_id') THEN
        ALTER TABLE attachments ADD COLUMN user_id UUID;
        ALTER TABLE attachments ADD CONSTRAINT fk_attachments_user 
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL;
        COMMENT ON COLUMN attachments.user_id IS '업로드한 사용자 ID';
    END IF;
    
    -- uploaded_at 컬럼 추가 (업로드 일시)
    IF NOT EXISTS (SELECT FROM information_schema.columns 
                   WHERE table_name = 'attachments' AND column_name = 'uploaded_at') THEN
        ALTER TABLE attachments ADD COLUMN uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
        COMMENT ON COLUMN attachments.uploaded_at IS '파일 업로드 일시';
    END IF;
END $$;

-- MinIO 관련 인덱스 생성
CREATE INDEX IF NOT EXISTS idx_attachments_minio_object_key 
ON attachments(minio_object_key) WHERE minio_object_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_attachments_minio_bucket 
ON attachments(minio_bucket) WHERE minio_bucket IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_attachments_file_hash 
ON attachments(file_hash) WHERE file_hash IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_attachments_user_id 
ON attachments(user_id) WHERE user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_attachments_uploaded_at 
ON attachments(uploaded_at DESC);

CREATE INDEX IF NOT EXISTS idx_attachments_migrated_status 
ON attachments(migrated_to_minio) WHERE migrated_to_minio = FALSE;

-- 테이블 코멘트 업데이트
COMMENT ON TABLE attachments IS 'Phase 1 MVP - MinIO 기반 첨부파일 관리 테이블 (확장됨)';

-- 완료 메시지
DO $$
BEGIN
    RAISE NOTICE '=== V6 마이그레이션 완료 ===';
    RAISE NOTICE 'MinIO 관련 컬럼들이 attachments 테이블에 추가되었습니다.';
    RAISE NOTICE '=====================================';
END $$;