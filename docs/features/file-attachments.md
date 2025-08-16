# 파일 첨부 기능 구현 가이드

## 개요
Workith Mail의 Phase 1 MVP를 위한 MinIO 기반 파일 첨부 기능 구현 문서입니다.

## 아키텍처

### 시스템 구성
```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│   React     │────▶│ Spring Boot │────▶│    MinIO    │
│  Frontend   │◀────│   Backend   │◀────│   Storage   │
└─────────────┘     └─────────────┘     └─────────────┘
                           │
                           ▼
                    ┌─────────────┐
                    │ PostgreSQL  │
                    │  Metadata   │
                    └─────────────┘
```

### 데이터 플로우
1. **파일 업로드**
   - 사용자가 파일 선택/드래그 앤 드롭
   - Frontend → Backend API 호출 (multipart/form-data)
   - Backend → MinIO 저장
   - Metadata → PostgreSQL 저장
   - 첨부파일 ID 반환

2. **메일 전송**
   - 첨부파일 ID 목록과 함께 메시지 전송
   - Backend에서 메시지와 첨부파일 연결

3. **파일 다운로드**
   - 인증된 요청으로 다운로드 API 호출
   - MinIO에서 파일 조회
   - Blob 형태로 클라이언트에 전송

## 기술 스택

### Backend
- **MinIO Client**: S3 호환 오브젝트 스토리지 클라이언트
- **Spring Boot 3.1**: REST API 서버
- **PostgreSQL 15**: 파일 메타데이터 저장
- **Flyway**: 데이터베이스 마이그레이션

### Frontend
- **react-dropzone**: 드래그 앤 드롭 파일 업로드 UI
- **axios**: HTTP 클라이언트 (인증 및 진행률 추적)
- **TypeScript**: 타입 안정성

## Phase 1 제약사항
- 파일 크기: 최대 10MB
- 파일 개수: 메일당 최대 10개
- MinIO: 단일 노드 구성
- 지원 파일 형식: 이미지, PDF, 문서, 압축 파일

## API 엔드포인트

### 파일 업로드
```http
POST /api/v1/attachments/upload
Content-Type: multipart/form-data

Parameters:
- file: 업로드할 파일
- messageId: 연결할 메시지 ID (선택)
- isInline: 인라인 표시 여부
```

### 파일 다운로드
```http
GET /api/v1/attachments/{attachmentId}/download
Authorization: Bearer {token}

Response: Binary file data
```

### 첨부파일 목록 조회
```http
GET /api/v1/attachments?messageId={messageId}
Authorization: Bearer {token}

Response: AttachmentDto.Info[]
```

## 데이터베이스 스키마

### attachments 테이블
```sql
-- V6__Add_minio_columns_to_attachments.sql
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS minio_object_key VARCHAR(500);
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS minio_bucket VARCHAR(255) DEFAULT 'mail-files';
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS minio_url TEXT;
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS file_hash VARCHAR(64);
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS upload_status VARCHAR(50) DEFAULT 'PENDING';
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS upload_started_at TIMESTAMP;
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS upload_completed_at TIMESTAMP;
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS last_accessed_at TIMESTAMP;
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS access_count INTEGER DEFAULT 0;
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS thumbnail_key VARCHAR(500);
ALTER TABLE attachments ADD COLUMN IF NOT EXISTS metadata JSONB;

-- 인덱스 추가
CREATE INDEX IF NOT EXISTS idx_attachments_minio_object_key ON attachments(minio_object_key);
CREATE INDEX IF NOT EXISTS idx_attachments_upload_status ON attachments(upload_status);
CREATE INDEX IF NOT EXISTS idx_attachments_message_id ON attachments(message_id);
```

## 주요 컴포넌트

### Backend

#### MinioConfig.java
```java
@Configuration
@ConfigurationProperties(prefix = "minio")
public class MinioConfig {
    private String endpoint = "http://localhost:9000";
    private String accessKey = "minioadmin";
    private String secretKey = "minioadmin123";
    private String bucketName = "mail-files";
    
    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
            .endpoint(endpoint)
            .credentials(accessKey, secretKey)
            .build();
    }
}
```

#### FileUploadService.java
주요 메서드:
- `uploadFile(MultipartFile file, AttachmentDto.UploadRequest request)`
- `downloadFile(UUID attachmentId)`
- `deleteFile(AttachmentDto.DeleteRequest request)`
- `generatePreSignedUrl(AttachmentDto.PreSignedUrlRequest request)`

#### AttachmentController.java
REST API 엔드포인트 제공:
- 파일 업로드
- 파일 다운로드
- 첨부파일 목록 조회
- Pre-signed URL 생성
- 파일 삭제

### Frontend

#### FileUpload.tsx
```typescript
interface FileUploadProps {
  onUploadComplete?: (attachments: Attachment[]) => void;
  onUploadError?: (error: string) => void;
  maxFiles?: number;
  maxFileSize?: number;
  acceptedFileTypes?: string[];
  disabled?: boolean;
}
```

주요 기능:
- 드래그 앤 드롭 지원
- 파일 선택 버튼
- 업로드 진행률 표시
- 파일 크기/타입 검증
- 중복 파일명 처리

#### attachmentApi.ts
```typescript
export const attachmentApi = {
  uploadFile: async (fileRequest: FileUploadRequest, onProgress?: UploadProgressCallback) => { },
  downloadFile: async (attachmentId: string, filename: string) => { },
  deleteFile: async (attachmentId: string) => { }
}
```

## 보안 고려사항

### 인증 및 권한
- 모든 API 요청에 JWT 토큰 필요
- 사용자는 자신의 첨부파일만 접근 가능
- OAuth2UserPrincipal을 통한 사용자 검증

### 파일 검증
- 파일 크기 제한 (10MB)
- 파일 타입 검증 (MIME type)
- 파일명 안전성 검사
- 악성 코드 스캔 (Phase 2)

### 데이터 보호
- MinIO 접근 키 환경 변수 관리
- HTTPS 통신 (프로덕션)
- Pre-signed URL 만료 시간 설정

## 개발 환경 설정

### MinIO 실행
```bash
# Docker Compose로 실행
docker-compose up -d minio

# 또는 개별 실행
docker run -d \
  -p 9000:9000 \
  -p 9001:9001 \
  --name minio \
  -e MINIO_ROOT_USER=minioadmin \
  -e MINIO_ROOT_PASSWORD=minioadmin123 \
  -v minio-data:/data \
  minio/minio server /data --console-address ":9001"
```

### 환경 변수
```yaml
# application.yml
minio:
  endpoint: http://localhost:9000
  access-key: minioadmin
  secret-key: minioadmin123
  bucket-name: mail-files
  region: us-east-1
```

### Vite Proxy 설정
```typescript
// vite.config.ts
export default defineConfig({
  server: {
    port: 3001,
    proxy: {
      '/api': {
        target: 'http://localhost:8082',
        changeOrigin: true,
        secure: false,
      }
    }
  }
})
```

## 문제 해결 가이드

### 1. 401 인증 에러
**문제**: 파일 다운로드 시 401 Unauthorized
**원인**: window.open()으로 직접 URL 호출 시 인증 토큰 미포함
**해결**: axios를 통한 인증된 요청 + Blob 다운로드

### 2. 첨부파일이 표시되지 않음
**문제**: 보낸 메일함에서 첨부파일 아이콘 미표시
**원인**: Backend와 Frontend 데이터 구조 불일치
**해결**: MessageDto.Response에 attachments 필드 추가

### 3. 파일명/용량 표시 오류
**문제**: NaN 또는 undefined 표시
**원인**: displayName vs filename, formattedSize vs size 필드 불일치
**해결**: 호환성을 위한 fallback 로직 추가

### 4. CORS 에러
**문제**: Cross-Origin 요청 차단
**원인**: 다른 포트 간 직접 통신
**해결**: Vite proxy 설정으로 같은 origin 유지

## 테스트 시나리오

### 단위 테스트
- [ ] FileUploadService 파일 업로드/다운로드
- [ ] AttachmentController 엔드포인트
- [ ] 파일 크기/타입 검증 로직

### 통합 테스트
- [ ] 메일 작성 → 파일 첨부 → 전송
- [ ] 보낸 메일함 첨부파일 표시
- [ ] 첨부파일 다운로드
- [ ] 대용량 파일 처리
- [ ] 동시 다중 업로드

### E2E 테스트
- [ ] 전체 파일 첨부 워크플로우
- [ ] 인증 실패 시나리오
- [ ] 네트워크 오류 처리

## Phase 2 개선 계획

### 기능 확장
- 대용량 파일 지원 (청크 업로드)
- 파일 미리보기 (이미지, PDF)
- 썸네일 자동 생성
- 드래그 앤 드롭으로 파일 순서 변경

### 성능 최적화
- CDN 통합
- 이미지 최적화 (WebP 변환)
- 지연 로딩
- 캐싱 전략

### 보안 강화
- 바이러스 스캔 통합
- DLP (Data Loss Prevention)
- 암호화된 저장
- 감사 로깅

### 인프라 개선
- MinIO 클러스터 구성
- ECM 시스템 통합
- 백업 및 복구 전략
- 모니터링 대시보드

## 참고 자료
- [MinIO Java SDK Documentation](https://docs.min.io/docs/java-client-quickstart-guide.html)
- [react-dropzone Documentation](https://react-dropzone.js.org/)
- [Spring Boot File Upload Guide](https://spring.io/guides/gs/uploading-files/)
- [Vite Proxy Configuration](https://vitejs.dev/config/server-options.html#server-proxy)