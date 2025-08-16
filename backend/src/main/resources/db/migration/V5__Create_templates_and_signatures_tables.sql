-- 템플릿 카테고리 테이블 생성
CREATE TABLE template_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL,
    description TEXT,
    color VARCHAR(7), -- 헥스 컬러 코드 (#FFFFFF)
    created_by UUID NOT NULL,
    organization_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_template_categories_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_template_category_name_user UNIQUE (name, created_by)
);

-- 메일 템플릿 테이블 생성
CREATE TABLE mail_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(200) NOT NULL,
    subject VARCHAR(500),
    content TEXT NOT NULL,
    category_id UUID,
    variables TEXT, -- JSON 형태로 저장 {"name": "string", "date": "date", "company": "string"}
    is_shared BOOLEAN NOT NULL DEFAULT FALSE,
    shared_with_organization BOOLEAN NOT NULL DEFAULT FALSE,
    usage_count INTEGER NOT NULL DEFAULT 0,
    created_by UUID NOT NULL,
    organization_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_mail_templates_category FOREIGN KEY (category_id) REFERENCES template_categories(id) ON DELETE SET NULL,
    CONSTRAINT fk_mail_templates_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE CASCADE
);

-- 메일 서명 테이블 생성
CREATE TABLE mail_signatures (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(200) NOT NULL,
    content TEXT NOT NULL, -- HTML 형태의 서명 내용
    plain_text_content TEXT, -- 플레인 텍스트 형태의 서명 내용
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    signature_type VARCHAR(50) NOT NULL DEFAULT 'PERSONAL', -- PERSONAL, BUSINESS
    include_image BOOLEAN NOT NULL DEFAULT FALSE,
    image_url VARCHAR(500),
    created_by UUID NOT NULL,
    organization_id UUID,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_mail_signatures_created_by FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE CASCADE
);

-- 템플릿 사용 통계 테이블
CREATE TABLE template_usage_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    template_id UUID NOT NULL,
    user_id UUID NOT NULL,
    variables_used TEXT, -- JSON 형태로 실제 사용된 변수 값들 저장
    used_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_template_usage_template FOREIGN KEY (template_id) REFERENCES mail_templates(id) ON DELETE CASCADE,
    CONSTRAINT fk_template_usage_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- 인덱스 생성
CREATE INDEX idx_template_categories_created_by ON template_categories(created_by);
CREATE INDEX idx_template_categories_organization ON template_categories(organization_id);

CREATE INDEX idx_mail_templates_created_by ON mail_templates(created_by);
CREATE INDEX idx_mail_templates_category ON mail_templates(category_id);
CREATE INDEX idx_mail_templates_organization ON mail_templates(organization_id);
CREATE INDEX idx_mail_templates_shared ON mail_templates(is_shared, shared_with_organization);
CREATE INDEX idx_mail_templates_usage_count ON mail_templates(usage_count DESC);

CREATE INDEX idx_mail_signatures_created_by ON mail_signatures(created_by);
CREATE INDEX idx_mail_signatures_default ON mail_signatures(created_by, is_default);
CREATE INDEX idx_mail_signatures_type ON mail_signatures(signature_type);
CREATE INDEX idx_mail_signatures_organization ON mail_signatures(organization_id);

CREATE INDEX idx_template_usage_template ON template_usage_logs(template_id);
CREATE INDEX idx_template_usage_user ON template_usage_logs(user_id);
CREATE INDEX idx_template_usage_date ON template_usage_logs(used_at DESC);

-- 제약 조건 추가
ALTER TABLE mail_signatures ADD CONSTRAINT chk_signature_type 
    CHECK (signature_type IN ('PERSONAL', 'BUSINESS'));

-- 기본 서명은 사용자당 하나만 가능하도록 하는 유니크 인덱스
CREATE UNIQUE INDEX idx_mail_signatures_default_unique 
    ON mail_signatures(created_by) 
    WHERE is_default = TRUE;

-- 코멘트 추가
COMMENT ON TABLE template_categories IS '템플릿 카테고리 테이블';
COMMENT ON COLUMN template_categories.id IS '카테고리 ID';
COMMENT ON COLUMN template_categories.name IS '카테고리 이름';
COMMENT ON COLUMN template_categories.description IS '카테고리 설명';
COMMENT ON COLUMN template_categories.color IS '카테고리 색상 (헥스 코드)';
COMMENT ON COLUMN template_categories.created_by IS '생성자 ID';
COMMENT ON COLUMN template_categories.organization_id IS '조직 ID';

COMMENT ON TABLE mail_templates IS '메일 템플릿 테이블';
COMMENT ON COLUMN mail_templates.id IS '템플릿 ID';
COMMENT ON COLUMN mail_templates.name IS '템플릿 이름';
COMMENT ON COLUMN mail_templates.subject IS '메일 제목 템플릿';
COMMENT ON COLUMN mail_templates.content IS '메일 본문 템플릿';
COMMENT ON COLUMN mail_templates.category_id IS '카테고리 ID';
COMMENT ON COLUMN mail_templates.variables IS '템플릿 변수 정의 (JSON)';
COMMENT ON COLUMN mail_templates.is_shared IS '공유 여부';
COMMENT ON COLUMN mail_templates.shared_with_organization IS '조직 공유 여부';
COMMENT ON COLUMN mail_templates.usage_count IS '사용 횟수';
COMMENT ON COLUMN mail_templates.created_by IS '생성자 ID';
COMMENT ON COLUMN mail_templates.organization_id IS '조직 ID';

COMMENT ON TABLE mail_signatures IS '메일 서명 테이블';
COMMENT ON COLUMN mail_signatures.id IS '서명 ID';
COMMENT ON COLUMN mail_signatures.name IS '서명 이름';
COMMENT ON COLUMN mail_signatures.content IS '서명 내용 (HTML)';
COMMENT ON COLUMN mail_signatures.plain_text_content IS '서명 내용 (플레인 텍스트)';
COMMENT ON COLUMN mail_signatures.is_default IS '기본 서명 여부';
COMMENT ON COLUMN mail_signatures.signature_type IS '서명 타입 (PERSONAL, BUSINESS)';
COMMENT ON COLUMN mail_signatures.include_image IS '이미지 포함 여부';
COMMENT ON COLUMN mail_signatures.image_url IS '이미지 URL';
COMMENT ON COLUMN mail_signatures.created_by IS '생성자 ID';
COMMENT ON COLUMN mail_signatures.organization_id IS '조직 ID';

COMMENT ON TABLE template_usage_logs IS '템플릿 사용 로그 테이블';
COMMENT ON COLUMN template_usage_logs.id IS '로그 ID';
COMMENT ON COLUMN template_usage_logs.template_id IS '템플릿 ID';
COMMENT ON COLUMN template_usage_logs.user_id IS '사용자 ID';
COMMENT ON COLUMN template_usage_logs.variables_used IS '사용된 변수 값 (JSON)';
COMMENT ON COLUMN template_usage_logs.used_at IS '사용 시간';