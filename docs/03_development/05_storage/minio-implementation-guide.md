# MinIO 파일 첨부 기능 구현 가이드

## 문서 정보
- **작성일**: 2024-08-14  
- **버전**: 1.0
- **대상**: 개발팀
- **범위**: Phase 1 MVP MinIO 통합

## 1. 구현 개요

Phase 1 MVP를 위한 MinIO 기반 파일 첨부 기능이 구현되었습니다. 이 문서는 구현된 기능의 사용 방법과 향후 확장 방안을 설명합니다.

## 2. 기술 스택

### 2.1 백엔드
- **Spring Boot 3.1** + Java 17
- **MinIO Java SDK 8.5.11**
- **Spring Web** (파일 업로드)
- **PostgreSQL 15** (메타데이터 저장)

### 2.2 프론트엔드
- **React 18** + TypeScript
- **react-dropzone 14.3.8** (드래그 앤 드롭)
- **Axios** (API 통신)
- **Tailwind CSS** (스타일링)

## 3. 아키텍처

### 3.1 Phase 1 MVP 아키텍처
```
┌──────────────┐     ┌──────────────┐     ┌──────────────┐
│   React UI   │────▶│  Spring Boot │────▶│    MinIO     │
│              │     │     API      │     │  (단일노드)    │
└──────────────┘     └──────────────┘     └──────────────┘
                            │
                            ▼
                     ┌──────────────┐
                     │  PostgreSQL  │
                     │ (메타데이터)   │
                     └──────────────┘
```

### 3.2 데이터 플로우
1. 사용자가 파일 선택/드래그 앤 드롭
2. React 컴포넌트에서 파일 검증 (크기, 타입)
3. Multipart/form-data로 백엔드 업로드
4. Spring Boot에서 MinIO에 저장
5. 메타데이터를 PostgreSQL에 저장
6. Pre-signed URL 생성하여 반환

## 4. 백엔드 구현 세부사항

### 4.1 MinIO 설정
```yaml
# application.yml
minio:
  endpoint: http://localhost:9000
  access-key: minioadmin
  secret-key: minioadmin123
  bucket-name: workith-mail-attachments
  secure: false
```

### 4.2 주요 컴포넌트

#### MinioConfig.java
- MinIO 클라이언트 빈 설정
- 버킷 자동 생성 로직

#### FileUploadService.java
주요 메서드:
- `uploadFile()`: 파일 업로드 및 메타데이터 저장
- `generatePresignedUrl()`: 다운로드 URL 생성
- `deleteFile()`: 파일 삭제

#### AttachmentController.java
REST 엔드포인트:
- `POST /api/v1/attachments/upload` - 파일 업로드
- `GET /api/v1/attachments/{id}` - 파일 정보 조회
- `GET /api/v1/attachments/{id}/download-url` - 다운로드 URL 생성
- `DELETE /api/v1/attachments/{id}` - 파일 삭제

### 4.3 데이터베이스 스키마
```sql
CREATE TABLE attachments (
    id UUID PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    original_name VARCHAR(255),
    content_type VARCHAR(100),
    file_size BIGINT,
    file_hash VARCHAR(64),
    minio_object_key VARCHAR(500),
    minio_bucket VARCHAR(255),
    message_id UUID,
    user_id UUID NOT NULL,
    uploaded_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

## 5. 프론트엔드 구현 세부사항

### 5.1 주요 컴포넌트

#### FileUpload.tsx
메인 파일 업로드 컴포넌트:
- 드래그 앤 드롭 지원
- 파일 크기/타입 검증
- 업로드 진행률 표시
- 다중 파일 지원

#### FileItem.tsx
개별 파일 아이템 표시:
- 파일 정보 표시
- 업로드 상태 표시
- 재시도/삭제 기능

#### attachmentApi.ts
API 통신 레이어:
- 파일 업로드 API 호출
- 진행률 추적
- 에러 처리

### 5.2 사용 예제
```tsx
import { FileUpload } from '@/components/FileUpload';

function EmailComposer() {
  const handleUploadComplete = (attachments) => {
    console.log('업로드 완료:', attachments);
  };

  return (
    <FileUpload
      onUploadComplete={handleUploadComplete}
      maxFiles={5}
      maxFileSize={10 * 1024 * 1024} // 10MB
      acceptedFileTypes={['image/*', 'application/pdf']}
    />
  );
}
```

## 6. 보안 고려사항

### 6.1 구현된 보안 기능
- 파일 크기 제한 (10MB)
- 파일 타입 검증
- Pre-signed URL로 안전한 다운로드
- 사용자별 권한 검증
- 파일명 중복 처리

### 6.2 Phase 2 보안 강화 계획
- 바이러스 스캔 통합
- DRM 보호
- 암호화된 저장
- 접근 로그 기록

## 7. 성능 최적화

### 7.1 현재 구현
- 비동기 파일 업로드
- 진행률 추적
- 클라이언트 측 파일 검증

### 7.2 Phase 2 최적화 계획
- Multipart 업로드 (대용량 파일)
- 썸네일 생성
- CDN 통합
- 압축 알고리즘 적용

## 8. 모니터링 및 운영

### 8.1 MinIO 콘솔 접근
- URL: http://localhost:9001
- 계정: minioadmin / minioadmin123
- 버킷 관리, 파일 조회, 정책 설정 가능

### 8.2 로깅
```java
// 업로드 로그
logger.info("파일 업로드 시작: {} ({})", filename, fileSize);
logger.info("MinIO 저장 완료: {}", objectKey);

// 에러 로그
logger.error("파일 업로드 실패: {}", e.getMessage());
```

### 8.3 메트릭 수집 (Phase 2)
- 업로드 성공/실패율
- 평균 파일 크기
- 스토리지 사용량
- API 응답 시간

## 9. 테스트

### 9.1 단위 테스트
```bash
# 백엔드 테스트
./gradlew test

# 프론트엔드 테스트
pnpm test
```

### 9.2 통합 테스트 시나리오
1. 파일 업로드 (정상)
2. 대용량 파일 거부
3. 잘못된 파일 타입 거부
4. 동시 다중 업로드
5. 네트워크 오류 처리

## 10. 문제 해결

### 10.1 일반적인 문제

#### MinIO 연결 실패
```bash
# MinIO 컨테이너 상태 확인
docker ps | grep minio

# 컨테이너 재시작
docker-compose restart minio
```

#### 업로드 실패
- 파일 크기 확인 (10MB 제한)
- 네트워크 연결 확인
- MinIO 디스크 공간 확인

### 10.2 디버깅 팁
```bash
# MinIO 로그 확인
docker logs workith-mail-minio

# Spring Boot 로그 레벨 조정
logging.level.com.workith.mail.service=DEBUG
```

## 11. 마이그레이션 가이드

### 11.1 기존 시스템에서 마이그레이션
```sql
-- 기존 첨부파일 데이터 마이그레이션
INSERT INTO attachments (
    id, file_name, original_name, 
    content_type, file_size, message_id, user_id
)
SELECT 
    id, filename, original_filename,
    mime_type, size, message_id, user_id
FROM legacy_attachments;
```

### 11.2 Phase 2 업그레이드 경로
1. MinIO 클러스터 구성
2. 기존 데이터 복제
3. 멀티파트 업로드 활성화
4. DRM/암호화 적용

## 12. API 레퍼런스

### 12.1 파일 업로드
```bash
curl -X POST http://localhost:8080/api/v1/attachments/upload \
  -H "Authorization: Bearer {token}" \
  -F "file=@document.pdf" \
  -F "folder=messages/2024/08"
```

### 12.2 다운로드 URL 획득
```bash
curl -X GET http://localhost:8080/api/v1/attachments/{id}/download-url \
  -H "Authorization: Bearer {token}"
```

## 13. 향후 계획

### Phase 2 (주요 기능 확장)
- [ ] 멀티파트 업로드 (100MB+)
- [ ] 썸네일 생성
- [ ] 바이러스 스캔
- [ ] DRM 통합

### Phase 3 (엔터프라이즈)
- [ ] MinIO 클러스터 (4노드)
- [ ] ECM 시스템 연동
- [ ] 고급 검색 기능
- [ ] 파일 버전 관리

## 14. 참고 자료

- [MinIO 공식 문서](https://min.io/docs)
- [Spring Boot 파일 업로드](https://spring.io/guides/gs/uploading-files/)
- [React Dropzone](https://react-dropzone.js.org/)
- [프로젝트 구현 계획](./phase1-minio-mvp-plan.md)

---

**문서 관리자**: 개발팀
**최종 업데이트**: 2024-08-14
**다음 검토**: Phase 2 시작 시점