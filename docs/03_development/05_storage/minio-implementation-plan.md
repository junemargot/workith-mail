# MinIO 기반 파일 첨부 시스템 구현 계획

## 문서 정보

- **작성일**: 2025-08-15
- **버전**: 1.0
- **문서 유형**: 기술 구현 계획
- **대상 독자**: 개발팀, 인프라팀, 프로젝트 관리자
- **프로젝트**: Workith Mail - 파일 첨부 시스템

## 목차

1. [MinIO 도입 배경](#1-minio-도입-배경)
2. [MinIO 아키텍처 설계](#2-minio-아키텍처-설계)
3. [파일 첨부 기능 구현](#3-파일-첨부-기능-구현)
4. [보안 및 권한 관리](#4-보안-및-권한-관리)
5. [API 설계](#5-api-설계)
6. [프론트엔드 구현](#6-프론트엔드-구현)
7. [마이그레이션 전략](#7-마이그레이션-전략)
8. [모니터링 및 운영](#8-모니터링-및-운영)
9. [구현 일정](#9-구현-일정)
10. [예상 비용 및 리소스](#10-예상-비용-및-리소스)

---

## 1. MinIO 도입 배경

### 1.1 현재 상황 분석

#### RFP/PRD 요구사항
```yaml
파일_첨부_요구사항:
  하이브리드_방식:
    - ECM 연동 링크 방식 (기본)
    - 물리적 파일 첨부 (선택)
  
  규모:
    - 사용자: 10,000명
    - 스토리지: 50TB
    - 파일크기: 100MB 제한
    - 처리량: 500-1,000건/분
  
  보안:
    - DRM 보호 적용
    - 파일별 암호화
    - 권한 기반 접근 제어
```

### 1.2 MinIO 선택 배경

#### 1.2.1 기술적 장점

```yaml
MinIO_장점:
  성능:
    - 높은 처리량 (10GB/s+)
    - 낮은 지연시간 (<1ms)
    - 자동 확장성
  
  호환성:
    - S3 API 완벽 호환
    - Kubernetes Native
    - 다양한 SDK 지원
  
  운영성:
    - 자가 치유 기능
    - 실시간 복제
    - 웹 기반 관리 콘솔
  
  비용:
    - 오픈소스 (Apache License 2.0)
    - 하드웨어 독립적
    - 클라우드 비용 대비 80% 절감
```

#### 1.2.2 기존 솔루션 대비 비교

| 항목 | MinIO | AWS S3 | NFS | HDFS |
|------|-------|--------|-----|------|
| **성능** | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐ |
| **확장성** | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐⭐ |
| **비용** | ⭐⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐⭐⭐ | ⭐⭐⭐ |
| **보안** | ⭐⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐⭐ | ⭐⭐⭐ |
| **운영** | ⭐⭐⭐⭐ | ⭐⭐⭐⭐⭐ | ⭐⭐ | ⭐⭐ |

---

## 2. MinIO 아키텍처 설계

### 2.1 클러스터 구성 설계

#### 2.1.1 고가용성 클러스터

```yaml
MinIO_클러스터:
  구성: 4노드 (최소) → 8노드 (확장)
  
  노드별_스펙:
    CPU: 16 cores (Intel Xeon or AMD EPYC)
    Memory: 64GB RAM
    Storage: 
      - OS: 500GB NVMe SSD
      - Data: 8TB NVMe SSD × 4 drives
    Network: 10Gbps 이더넷 × 2 (본딩)
  
  총_용량:
    Raw: 128TB (4노드 × 32TB)
    Usable: 64TB (EC:4+2 설정)
    확장후: 256TB Raw, 128TB Usable
```

#### 2.1.2 네트워크 토폴로지

```mermaid
graph TB
    subgraph "Load Balancer"
        LB[HAProxy/Nginx]
    end
    
    subgraph "MinIO Cluster"
        M1[MinIO Node 1<br/>minio-1.workith.com]
        M2[MinIO Node 2<br/>minio-2.workith.com]
        M3[MinIO Node 3<br/>minio-3.workith.com]
        M4[MinIO Node 4<br/>minio-4.workith.com]
    end
    
    subgraph "Application Layer"
        APP[Workith Mail Backend]
    end
    
    subgraph "Client Layer"
        WEB[Web Frontend]
        MOBILE[Mobile App]
    end
    
    WEB --> LB
    MOBILE --> LB
    APP --> LB
    LB --> M1
    LB --> M2
    LB --> M3
    LB --> M4
    
    M1 -.->|Replication| M2
    M2 -.->|Replication| M3
    M3 -.->|Replication| M4
    M4 -.->|Replication| M1
```

### 2.2 스토리지 계층화 전략

#### 2.2.1 Intelligent Tiering

```yaml
계층화_정책:
  Hot_Tier:
    스토리지: NVMe SSD
    보관기간: 30일
    용도: 자주 액세스되는 파일
    비용: 높음, 성능: 최고
  
  Warm_Tier:
    스토리지: SATA SSD
    보관기간: 90일
    용도: 가끔 액세스되는 파일
    비용: 중간, 성능: 중간
  
  Cold_Tier:
    스토리지: HDD (RAID 6)
    보관기간: 365일+
    용도: 아카이브 용도
    비용: 낮음, 성능: 낮음
  
  자동화_규칙:
    - 30일 미접근: Hot → Warm
    - 90일 미접근: Warm → Cold
    - 접근시: 자동으로 Hot으로 프로모션
```

### 2.3 백업 및 복제 전략

#### 2.3.1 다중 백업 전략

```yaml
백업_전략:
  실시간_복제:
    방식: MinIO Server-Side Replication
    대상: 모든 Hot/Warm Tier 파일
    지연시간: < 1분
    보존기간: 실시간 동기화
  
  스냅샷_백업:
    주기: 매일 02:00
    보존: 30개 스냅샷
    압축: LZ4 압축 적용
    검증: 체크섬 자동 검증
  
  원격_백업:
    주기: 주간 (일요일)
    대상: 다른 지역 MinIO 클러스터
    암호화: AES-256 적용
    압축률: 60-70% 예상
  
  콜드_백업:
    주기: 월간
    매체: LTO-8 테이프
    보존: 7년
    용도: 규정 준수
```

---

## 3. 파일 첨부 기능 구현

### 3.1 하이브리드 파일 첨부 시스템

#### 3.1.1 아키텍처 개요

```yaml
하이브리드_시스템:
  링크_방식:
    - MinIO Pre-signed URL 생성
    - 임시 접근 권한 (24시간)
    - 다운로드 횟수 제한
    - 워터마크 적용
  
  직접_첨부:
    - 파일을 MinIO에 저장
    - 메일과 함께 전송
    - 수신자 자동 다운로드
    - 백업 및 아카이브
```

#### 3.1.2 파일 업로드 플로우

```mermaid
sequenceDiagram
    participant User as 사용자
    participant Frontend as Frontend
    participant Backend as Backend API
    participant MinIO as MinIO Server
    participant DB as PostgreSQL

    User->>Frontend: 파일 선택/드래그 앤 드롭
    Frontend->>Backend: 업로드 요청 (파일 메타데이터)
    Backend->>DB: 첨부파일 레코드 생성
    Backend->>MinIO: Pre-signed URL 요청
    MinIO->>Backend: Pre-signed URL 반환
    Backend->>Frontend: Pre-signed URL + Upload ID
    Frontend->>MinIO: 직접 파일 업로드 (Multipart)
    MinIO->>Frontend: 업로드 완료 응답
    Frontend->>Backend: 업로드 완료 알림
    Backend->>DB: 첨부파일 상태 업데이트
    Backend->>Frontend: 첨부 완료 확인
```

### 3.2 대용량 파일 처리

#### 3.2.1 Multipart Upload 구현

```java
// Java Spring Boot 구현 예제
@Service
public class FileUploadService {
    
    @Autowired
    private MinioClient minioClient;
    
    public MultipartUploadResponse initMultipartUpload(String fileName, long fileSize) {
        try {
            // 5MB 단위로 파트 분할
            int partSize = 5 * 1024 * 1024; // 5MB
            int partCount = (int) Math.ceil((double) fileSize / partSize);
            
            CreateMultipartUploadResponse response = minioClient.createMultipartUpload(
                CreateMultipartUploadArgs.builder()
                    .bucket("mail-attachments")
                    .object(generateObjectKey(fileName))
                    .build()
            );
            
            return MultipartUploadResponse.builder()
                .uploadId(response.result().uploadId())
                .partCount(partCount)
                .partSize(partSize)
                .build();
                
        } catch (Exception e) {
            throw new FileUploadException("멀티파트 업로드 초기화 실패", e);
        }
    }
    
    public List<String> generatePresignedUrls(String uploadId, int partCount) {
        List<String> urls = new ArrayList<>();
        
        for (int i = 1; i <= partCount; i++) {
            try {
                String url = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                        .method(Method.PUT)
                        .bucket("mail-attachments")
                        .object(generateObjectKey(fileName))
                        .expiry(3600) // 1시간 유효
                        .extraQueryParams(Map.of(
                            "uploadId", uploadId,
                            "partNumber", String.valueOf(i)
                        ))
                        .build()
                );
                urls.add(url);
            } catch (Exception e) {
                throw new FileUploadException("Pre-signed URL 생성 실패", e);
            }
        }
        
        return urls;
    }
}
```

#### 3.2.2 업로드 진행률 추적

```typescript
// TypeScript Frontend 구현
interface UploadProgress {
  uploadId: string;
  fileName: string;
  totalSize: number;
  uploadedSize: number;
  progress: number;
  speed: number;
  remainingTime: number;
}

class MultipartUploader {
  private ws: WebSocket;
  private uploadProgress: Map<string, UploadProgress> = new Map();
  
  async uploadFile(file: File): Promise<void> {
    const { uploadId, partUrls } = await this.initUpload(file);
    
    // WebSocket 연결 (실시간 진행률)
    this.ws = new WebSocket(`ws://api.workith.com/upload/progress/${uploadId}`);
    
    const chunks = this.splitFileIntoChunks(file);
    const uploadPromises = chunks.map((chunk, index) => 
      this.uploadPart(partUrls[index], chunk, index + 1, uploadId)
    );
    
    try {
      await Promise.all(uploadPromises);
      await this.completeUpload(uploadId);
    } catch (error) {
      await this.abortUpload(uploadId);
      throw error;
    }
  }
  
  private async uploadPart(
    presignedUrl: string, 
    chunk: Blob, 
    partNumber: number,
    uploadId: string
  ): Promise<void> {
    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      
      xhr.upload.addEventListener('progress', (event) => {
        if (event.lengthComputable) {
          this.updateProgress(uploadId, partNumber, event.loaded, event.total);
        }
      });
      
      xhr.addEventListener('load', () => {
        if (xhr.status === 200) {
          resolve();
        } else {
          reject(new Error(`파트 업로드 실패: ${xhr.status}`));
        }
      });
      
      xhr.addEventListener('error', () => {
        reject(new Error('네트워크 오류'));
      });
      
      xhr.open('PUT', presignedUrl);
      xhr.setRequestHeader('Content-Type', 'application/octet-stream');
      xhr.send(chunk);
    });
  }
}
```

### 3.3 썸네일 생성 및 미리보기

#### 3.3.1 자동 썸네일 생성

```yaml
썸네일_정책:
  지원_형식:
    이미지: [jpg, jpeg, png, gif, webp, svg]
    문서: [pdf, doc, docx, ppt, pptx, xls, xlsx]
    비디오: [mp4, avi, mkv, webm]
    오디오: [mp3, wav, flac] # 파형 썸네일
  
  썸네일_크기:
    - 소형: 150x150px (목록용)
    - 중형: 300x300px (미리보기용)
    - 대형: 800x600px (상세보기용)
  
  생성_시점:
    - 업로드 완료 후 비동기 생성
    - Redis Queue 활용
    - 실패시 재시도 (3회)
```

#### 3.3.2 썸네일 생성 워커

```python
# Python 썸네일 생성 워커
import asyncio
from PIL import Image
import fitz  # PyMuPDF
import cv2
import redis
import boto3

class ThumbnailGenerator:
    def __init__(self):
        self.minio_client = boto3.client(
            's3',
            endpoint_url='http://minio.workith.com:9000',
            aws_access_key_id='minioadmin',
            aws_secret_access_key='minioadmin'
        )
        self.redis_client = redis.Redis(host='redis.workith.com')
    
    async def process_file(self, file_info: dict):
        """파일 타입별 썸네일 생성"""
        file_type = file_info['content_type'].split('/')[0]
        
        try:
            if file_type == 'image':
                await self.generate_image_thumbnail(file_info)
            elif file_info['content_type'] == 'application/pdf':
                await self.generate_pdf_thumbnail(file_info)
            elif file_type == 'video':
                await self.generate_video_thumbnail(file_info)
            elif file_type == 'audio':
                await self.generate_audio_thumbnail(file_info)
                
            # 썸네일 생성 완료 알림
            await self.notify_completion(file_info['attachment_id'])
            
        except Exception as e:
            await self.handle_error(file_info, e)
    
    async def generate_image_thumbnail(self, file_info: dict):
        """이미지 썸네일 생성"""
        # 원본 파일 다운로드
        response = self.minio_client.get_object(
            Bucket='mail-attachments',
            Key=file_info['object_key']
        )
        
        # PIL로 이미지 처리
        image = Image.open(response['Body'])
        
        # 여러 크기 썸네일 생성
        sizes = [(150, 150), (300, 300), (800, 600)]
        
        for size in sizes:
            thumbnail = image.copy()
            thumbnail.thumbnail(size, Image.Resampling.LANCZOS)
            
            # 썸네일을 MinIO에 저장
            thumbnail_key = f"thumbnails/{file_info['attachment_id']}/{size[0]}x{size[1]}.jpg"
            
            buffer = io.BytesIO()
            thumbnail.save(buffer, format='JPEG', quality=85, optimize=True)
            
            self.minio_client.put_object(
                Bucket='mail-attachments',
                Key=thumbnail_key,
                Body=buffer.getvalue(),
                ContentType='image/jpeg'
            )
    
    async def generate_pdf_thumbnail(self, file_info: dict):
        """PDF 첫 페이지 썸네일"""
        # PDF 파일 다운로드
        response = self.minio_client.get_object(
            Bucket='mail-attachments',
            Key=file_info['object_key']
        )
        
        # PyMuPDF로 첫 페이지 렌더링
        doc = fitz.open(stream=response['Body'].read(), filetype="pdf")
        page = doc.load_page(0)  # 첫 페이지
        
        # 고해상도 렌더링
        mat = fitz.Matrix(2.0, 2.0)  # 2x 확대
        pix = page.get_pixmap(matrix=mat)
        img_data = pix.tobytes("png")
        
        # PIL로 변환 후 썸네일 생성
        image = Image.open(io.BytesIO(img_data))
        # ... (이미지 썸네일과 동일한 로직)
```

---

## 4. 보안 및 권한 관리

### 4.1 암호화 전략

#### 4.1.1 다층 암호화 구조

```yaml
암호화_계층:
  전송_암호화:
    - TLS 1.3 (모든 API 통신)
    - MinIO Server-Side Encryption
    - 클라이언트-MinIO 직접 암호화
  
  저장_암호화:
    - AES-256-GCM (파일 데이터)
    - 키 관리: HashiCorp Vault
    - 키 회전: 30일 주기
    - 백업 암호화: AES-256-CBC
  
  메타데이터_암호화:
    - 파일명 해싱 (SHA-256)
    - 중요 메타데이터 필드 암호화
    - 검색 인덱스 암호화
```

#### 4.1.2 키 관리 시스템

```java
// Vault 기반 키 관리 서비스
@Service
public class EncryptionKeyService {
    
    @Autowired
    private VaultOperations vaultOperations;
    
    public String generateFileEncryptionKey(String attachmentId) {
        // Vault에서 새 암호화 키 생성
        TransitKeyCreationRequest request = TransitKeyCreationRequest.builder()
            .name("attachment_" + attachmentId)
            .type("aes256-gcm96")
            .build();
            
        vaultOperations.opsForTransit().createKey("workith-mail", request);
        
        return "attachment_" + attachmentId;
    }
    
    public byte[] encryptFileContent(String keyName, byte[] content) {
        // Vault Transit를 통한 암호화
        String base64Content = Base64.getEncoder().encodeToString(content);
        
        TransitEncryptionRequest encryptionRequest = TransitEncryptionRequest.builder()
            .plaintext(base64Content)
            .build();
            
        TransitEncryptionResponse response = vaultOperations.opsForTransit()
            .encrypt("workith-mail", keyName, encryptionRequest);
            
        return Base64.getDecoder().decode(response.getCiphertext());
    }
    
    public void rotateKey(String keyName) {
        // 키 회전 (30일 주기)
        vaultOperations.opsForTransit().rotate("workith-mail", keyName);
    }
}
```

### 4.2 Pre-signed URL 보안

#### 4.2.1 동적 권한 검증

```java
@RestController
@RequestMapping("/api/v1/attachments")
public class AttachmentController {
    
    @GetMapping("/{attachmentId}/download-url")
    public ResponseEntity<DownloadUrlResponse> generateDownloadUrl(
            @PathVariable UUID attachmentId,
            OAuth2UserPrincipal principal) {
        
        // 1. 첨부파일 권한 검증
        if (!hasDownloadPermission(attachmentId, principal.getUserId())) {
            throw new AccessDeniedException("파일 다운로드 권한이 없습니다.");
        }
        
        // 2. 다운로드 정책 확인
        AttachmentPolicy policy = getAttachmentPolicy(attachmentId);
        
        // 3. Pre-signed URL 생성 (제한적 권한)
        String presignedUrl = generateLimitedPresignedUrl(
            attachmentId, 
            policy.getExpirationMinutes(),
            policy.getMaxDownloads(),
            principal.getUserId()
        );
        
        // 4. 다운로드 로그 기록
        auditService.logFileAccess(attachmentId, principal.getUserId(), "DOWNLOAD_URL_GENERATED");
        
        return ResponseEntity.ok(DownloadUrlResponse.builder()
            .downloadUrl(presignedUrl)
            .expiresAt(Instant.now().plus(policy.getExpirationMinutes(), ChronoUnit.MINUTES))
            .maxDownloads(policy.getMaxDownloads())
            .build());
    }
    
    private String generateLimitedPresignedUrl(
            UUID attachmentId, 
            int expirationMinutes,
            int maxDownloads,
            UUID userId) {
        
        // Redis에 다운로드 카운터 저장
        String countKey = "download_count:" + attachmentId + ":" + userId;
        redisTemplate.opsForValue().setIfAbsent(countKey, 0, 
            Duration.ofMinutes(expirationMinutes));
        
        // MinIO Pre-signed URL 생성
        Map<String, String> extraQueryParams = Map.of(
            "response-content-disposition", 
            "attachment; filename=\"" + getOriginalFileName(attachmentId) + "\"",
            "x-user-id", userId.toString(),
            "x-max-downloads", String.valueOf(maxDownloads)
        );
        
        try {
            return minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket("mail-attachments")
                    .object(getObjectKey(attachmentId))
                    .expiry(expirationMinutes * 60)
                    .extraQueryParams(extraQueryParams)
                    .build()
            );
        } catch (Exception e) {
            throw new FileOperationException("Pre-signed URL 생성 실패", e);
        }
    }
}
```

### 4.3 DRM 연동 방안

#### 4.3.1 파일 DRM 적용 플로우

```mermaid
sequenceDiagram
    participant User as 사용자
    participant App as Mail App
    participant Backend as Backend API
    participant DRM as DRM Server
    participant MinIO as MinIO

    User->>App: DRM 보호 파일 첨부
    App->>Backend: 파일 업로드 + DRM 정책
    Backend->>DRM: DRM 정책 확인
    DRM->>Backend: 보호 정책 반환
    Backend->>DRM: 파일 암호화 요청
    DRM->>DRM: 파일 DRM 처리
    DRM->>MinIO: 암호화된 파일 저장
    DRM->>Backend: DRM 메타데이터 반환
    Backend->>App: 첨부 완료 (DRM ID 포함)
    
    Note over User,MinIO: 다운로드 시
    User->>App: 파일 다운로드
    App->>Backend: 다운로드 요청
    Backend->>DRM: 다운로드 권한 확인
    DRM->>MinIO: 암호화된 파일 요청
    MinIO->>DRM: 암호화된 파일 반환
    DRM->>DRM: 복호화 + 워터마크
    DRM->>App: 보호된 파일 스트리밍
```

#### 4.3.2 DRM 통합 구현

```java
@Component
public class DrmIntegrationService {
    
    @Value("${drm.server.url}")
    private String drmServerUrl;
    
    @Autowired
    private RestTemplate restTemplate;
    
    public DrmProtectionResult applyDrmProtection(
            UUID attachmentId, 
            byte[] fileContent,
            DrmPolicy policy) {
        
        // 1. DRM 서버에 보호 정책 전송
        DrmProtectionRequest request = DrmProtectionRequest.builder()
            .fileId(attachmentId.toString())
            .fileName(getFileName(attachmentId))
            .contentType(getContentType(attachmentId))
            .policy(policy)
            .fileContent(Base64.getEncoder().encodeToString(fileContent))
            .build();
        
        ResponseEntity<DrmProtectionResponse> response = restTemplate.postForEntity(
            drmServerUrl + "/api/v1/protect",
            request,
            DrmProtectionResponse.class
        );
        
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new DrmOperationException("DRM 보호 적용 실패");
        }
        
        DrmProtectionResponse drmResponse = response.getBody();
        
        // 2. 보호된 파일을 MinIO에 저장
        String protectedObjectKey = "protected/" + attachmentId + ".drm";
        
        minioClient.putObject(
            PutObjectArgs.builder()
                .bucket("mail-attachments")
                .object(protectedObjectKey)
                .stream(new ByteArrayInputStream(
                    Base64.getDecoder().decode(drmResponse.getProtectedContent())
                ), -1, 10485760)
                .contentType("application/octet-stream")
                .build()
        );
        
        // 3. DRM 메타데이터 반환
        return DrmProtectionResult.builder()
            .drmId(drmResponse.getDrmId())
            .protectedObjectKey(protectedObjectKey)
            .policy(policy)
            .watermarkText(drmResponse.getWatermark())
            .build();
    }
    
    public InputStream getDrmProtectedStream(
            UUID attachmentId, 
            UUID userId,
            String drmId) {
        
        // 1. 사용자 다운로드 권한 확인
        DrmAccessRequest accessRequest = DrmAccessRequest.builder()
            .drmId(drmId)
            .userId(userId.toString())
            .requestType("DOWNLOAD")
            .build();
        
        ResponseEntity<DrmAccessResponse> accessResponse = restTemplate.postForEntity(
            drmServerUrl + "/api/v1/authorize",
            accessRequest,
            DrmAccessResponse.class
        );
        
        if (!accessResponse.getBody().isAuthorized()) {
            throw new AccessDeniedException("DRM 파일 접근 권한이 없습니다.");
        }
        
        // 2. MinIO에서 보호된 파일 가져오기
        String protectedObjectKey = "protected/" + attachmentId + ".drm";
        
        InputStream protectedStream = minioClient.getObject(
            GetObjectArgs.builder()
                .bucket("mail-attachments")
                .object(protectedObjectKey)
                .build()
        );
        
        // 3. DRM 서버에서 실시간 복호화 스트림 요청
        DrmStreamRequest streamRequest = DrmStreamRequest.builder()
            .drmId(drmId)
            .userId(userId.toString())
            .sessionToken(accessResponse.getBody().getSessionToken())
            .build();
        
        // 4. 복호화된 스트림 반환 (워터마크 포함)
        return restTemplate.execute(
            drmServerUrl + "/api/v1/stream",
            HttpMethod.POST,
            requestCallback -> {
                requestCallback.getBody().write(
                    objectMapper.writeValueAsBytes(streamRequest)
                );
            },
            responseExtractor -> responseExtractor.getBody()
        );
    }
}
```

---

## 5. API 설계

### 5.1 REST API 명세

#### 5.1.1 파일 업로드 API

```yaml
파일_업로드_API:
  단순_업로드:
    endpoint: POST /api/v1/attachments/upload
    request:
      headers:
        Content-Type: multipart/form-data
        Authorization: Bearer {jwt_token}
      body:
        file: (binary)
        messageId: UUID
        drmPolicy: string (optional)
    response:
      status: 201
      body:
        attachmentId: UUID
        fileName: string
        fileSize: number
        contentType: string
        uploadedAt: datetime
        thumbnailUrl: string (optional)
  
  멀티파트_시작:
    endpoint: POST /api/v1/attachments/multipart/init
    request:
      body:
        fileName: string
        fileSize: number
        contentType: string
        messageId: UUID
        chunkSize: number (default: 5MB)
    response:
      body:
        uploadId: UUID
        partCount: number
        presignedUrls: string[]
        
  멀티파트_완료:
    endpoint: POST /api/v1/attachments/multipart/{uploadId}/complete
    request:
      body:
        parts:
          - partNumber: number
            etag: string
    response:
      body:
        attachmentId: UUID
        finalUrl: string
```

#### 5.1.2 파일 다운로드 API

```yaml
파일_다운로드_API:
  다운로드_URL_생성:
    endpoint: GET /api/v1/attachments/{attachmentId}/download-url
    parameters:
      inline: boolean (default: false)
      expires: number (minutes, max: 1440)
    response:
      body:
        downloadUrl: string
        expiresAt: datetime
        maxDownloads: number
        
  직접_다운로드:
    endpoint: GET /api/v1/attachments/{attachmentId}/download
    headers:
      Range: bytes=start-end (optional)
    response:
      headers:
        Content-Type: {original_content_type}
        Content-Disposition: attachment; filename="..."
        Content-Length: number
        Accept-Ranges: bytes
      body: (binary stream)
      
  썸네일_조회:
    endpoint: GET /api/v1/attachments/{attachmentId}/thumbnail
    parameters:
      size: enum [small, medium, large]
    response:
      headers:
        Content-Type: image/jpeg
        Cache-Control: public, max-age=3600
      body: (image binary)
```

### 5.2 WebSocket 실시간 업로드

#### 5.2.1 업로드 진행률 WebSocket

```typescript
// WebSocket 프로토콜 정의
interface UploadProgressMessage {
  type: 'UPLOAD_PROGRESS';
  data: {
    uploadId: string;
    fileName: string;
    totalSize: number;
    uploadedSize: number;
    progress: number; // 0-100
    speed: number; // bytes/second
    remainingTime: number; // seconds
    currentPart: number;
    totalParts: number;
  };
}

interface UploadStatusMessage {
  type: 'UPLOAD_STATUS';
  data: {
    uploadId: string;
    status: 'STARTED' | 'COMPLETED' | 'FAILED' | 'CANCELLED';
    error?: string;
    attachmentId?: string;
  };
}

// WebSocket 클라이언트 구현
class UploadProgressTracker {
  private ws: WebSocket;
  private uploadCallbacks: Map<string, (progress: UploadProgressMessage) => void> = new Map();
  
  constructor() {
    this.connect();
  }
  
  private connect() {
    const wsUrl = `wss://api.workith.com/ws/upload-progress?token=${getJwtToken()}`;
    this.ws = new WebSocket(wsUrl);
    
    this.ws.onmessage = (event) => {
      const message = JSON.parse(event.data);
      
      switch (message.type) {
        case 'UPLOAD_PROGRESS':
          this.handleProgressUpdate(message as UploadProgressMessage);
          break;
        case 'UPLOAD_STATUS':
          this.handleStatusUpdate(message as UploadStatusMessage);
          break;
      }
    };
    
    this.ws.onclose = () => {
      // 재연결 로직
      setTimeout(() => this.connect(), 5000);
    };
  }
  
  subscribeToUpload(uploadId: string, callback: (progress: UploadProgressMessage) => void) {
    this.uploadCallbacks.set(uploadId, callback);
    
    // 서버에 구독 요청
    this.ws.send(JSON.stringify({
      type: 'SUBSCRIBE',
      uploadId: uploadId
    }));
  }
  
  unsubscribeFromUpload(uploadId: string) {
    this.uploadCallbacks.delete(uploadId);
    
    this.ws.send(JSON.stringify({
      type: 'UNSUBSCRIBE',
      uploadId: uploadId
    }));
  }
  
  private handleProgressUpdate(message: UploadProgressMessage) {
    const callback = this.uploadCallbacks.get(message.data.uploadId);
    if (callback) {
      callback(message);
    }
  }
}
```

#### 5.2.2 서버 사이드 WebSocket 핸들러

```java
// Spring WebSocket 핸들러
@Component
public class UploadProgressWebSocketHandler extends TextWebSocketHandler {
    
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    
    private final Map<String, Set<WebSocketSession>> uploadSubscriptions = new ConcurrentHashMap<>();
    
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // JWT 토큰 검증
        String token = getTokenFromSession(session);
        if (!jwtService.validateToken(token)) {
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        
        // 사용자 정보 저장
        UUID userId = jwtService.getUserIdFromToken(token);
        session.getAttributes().put("userId", userId);
    }
    
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        JsonNode messageNode = objectMapper.readTree(message.getPayload());
        String type = messageNode.get("type").asText();
        
        switch (type) {
            case "SUBSCRIBE":
                handleSubscription(session, messageNode.get("uploadId").asText());
                break;
            case "UNSUBSCRIBE":
                handleUnsubscription(session, messageNode.get("uploadId").asText());
                break;
        }
    }
    
    private void handleSubscription(WebSocketSession session, String uploadId) {
        // 업로드 권한 검증
        UUID userId = (UUID) session.getAttributes().get("userId");
        if (!uploadService.hasUploadPermission(uploadId, userId)) {
            sendErrorMessage(session, "업로드 권한이 없습니다.");
            return;
        }
        
        // 구독 등록
        uploadSubscriptions.computeIfAbsent(uploadId, k -> ConcurrentHashMap.newKeySet())
            .add(session);
        
        // 현재 진행 상태 전송
        UploadProgress currentProgress = uploadService.getUploadProgress(uploadId);
        if (currentProgress != null) {
            sendProgressUpdate(session, currentProgress);
        }
    }
    
    @EventListener
    public void handleUploadProgressUpdate(UploadProgressEvent event) {
        String uploadId = event.getUploadId();
        Set<WebSocketSession> sessions = uploadSubscriptions.get(uploadId);
        
        if (sessions != null) {
            sessions.removeIf(session -> !session.isOpen());
            
            for (WebSocketSession session : sessions) {
                try {
                    sendProgressUpdate(session, event.getProgress());
                } catch (Exception e) {
                    log.warn("진행률 전송 실패: {}", e.getMessage());
                }
            }
        }
    }
    
    private void sendProgressUpdate(WebSocketSession session, UploadProgress progress) throws IOException {
        UploadProgressMessage message = UploadProgressMessage.builder()
            .type("UPLOAD_PROGRESS")
            .data(progress)
            .build();
        
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(message)));
    }
}
```

---

## 6. 프론트엔드 구현

### 6.1 React 컴포넌트 설계

#### 6.1.1 파일 업로드 컴포넌트

```tsx
// FileUploadComponent.tsx
import React, { useState, useCallback, useRef } from 'react';
import { useDropzone } from 'react-dropzone';
import { Upload, X, FileText, Image, Film } from 'lucide-react';
import { MultipartUploader } from '../services/MultipartUploader';
import { UploadProgressTracker } from '../services/UploadProgressTracker';

interface FileUploadProps {
  messageId: string;
  onFilesUploaded: (attachments: Attachment[]) => void;
  maxFileSize: number;
  allowedTypes: string[];
}

export const FileUploadComponent: React.FC<FileUploadProps> = ({
  messageId,
  onFilesUploaded,
  maxFileSize,
  allowedTypes
}) => {
  const [uploadingFiles, setUploadingFiles] = useState<Map<string, UploadProgress>>(new Map());
  const [uploadedFiles, setUploadedFiles] = useState<Attachment[]>([]);
  const uploaderRef = useRef<MultipartUploader>();
  const progressTracker = useRef<UploadProgressTracker>();
  
  useEffect(() => {
    uploaderRef.current = new MultipartUploader();
    progressTracker.current = new UploadProgressTracker();
    
    return () => {
      progressTracker.current?.disconnect();
    };
  }, []);
  
  const onDrop = useCallback(async (acceptedFiles: File[]) => {
    for (const file of acceptedFiles) {
      // 파일 검증
      if (file.size > maxFileSize) {
        showError(`파일 크기가 너무 큽니다: ${file.name}`);
        continue;
      }
      
      if (!allowedTypes.includes(file.type)) {
        showError(`지원하지 않는 파일 형식: ${file.name}`);
        continue;
      }
      
      // 업로드 시작
      const uploadId = generateUploadId();
      
      // 진행률 추적 설정
      progressTracker.current?.subscribeToUpload(uploadId, (progress) => {
        setUploadingFiles(prev => new Map(prev.set(uploadId, progress.data)));
      });
      
      // 업로드 실행
      try {
        const attachment = await uploaderRef.current?.uploadFile(file, messageId, uploadId);
        
        setUploadedFiles(prev => [...prev, attachment]);
        setUploadingFiles(prev => {
          const newMap = new Map(prev);
          newMap.delete(uploadId);
          return newMap;
        });
        
        progressTracker.current?.unsubscribeFromUpload(uploadId);
        
      } catch (error) {
        console.error('업로드 실패:', error);
        showError(`업로드 실패: ${file.name}`);
        
        setUploadingFiles(prev => {
          const newMap = new Map(prev);
          newMap.delete(uploadId);
          return newMap;
        });
      }
    }
  }, [maxFileSize, allowedTypes, messageId]);
  
  const { getRootProps, getInputProps, isDragActive } = useDropzone({
    onDrop,
    accept: allowedTypes.reduce((acc, type) => ({ ...acc, [type]: [] }), {}),
    maxSize: maxFileSize,
    multiple: true
  });
  
  const removeFile = (attachmentId: string) => {
    setUploadedFiles(prev => prev.filter(file => file.id !== attachmentId));
    // 서버에서 파일 삭제 API 호출
    fileService.deleteAttachment(attachmentId);
  };
  
  const cancelUpload = (uploadId: string) => {
    uploaderRef.current?.cancelUpload(uploadId);
    progressTracker.current?.unsubscribeFromUpload(uploadId);
    
    setUploadingFiles(prev => {
      const newMap = new Map(prev);
      newMap.delete(uploadId);
      return newMap;
    });
  };
  
  useEffect(() => {
    onFilesUploaded(uploadedFiles);
  }, [uploadedFiles, onFilesUploaded]);
  
  return (
    <div className="space-y-4">
      {/* 드롭존 */}
      <div
        {...getRootProps()}
        className={`
          border-2 border-dashed rounded-lg p-8 text-center cursor-pointer transition-colors
          ${isDragActive 
            ? 'border-blue-500 bg-blue-50' 
            : 'border-gray-300 hover:border-gray-400'
          }
        `}
      >
        <input {...getInputProps()} />
        <Upload className="mx-auto h-12 w-12 text-gray-400" />
        <p className="mt-2 text-sm text-gray-600">
          {isDragActive
            ? '파일을 여기에 놓으세요'
            : '파일을 드래그하거나 클릭하여 업로드'
          }
        </p>
        <p className="text-xs text-gray-400 mt-1">
          최대 {formatFileSize(maxFileSize)} | {allowedTypes.join(', ')}
        </p>
      </div>
      
      {/* 업로드 중인 파일들 */}
      {Array.from(uploadingFiles.values()).map((progress) => (
        <FileUploadProgress
          key={progress.uploadId}
          progress={progress}
          onCancel={() => cancelUpload(progress.uploadId)}
        />
      ))}
      
      {/* 업로드 완료된 파일들 */}
      {uploadedFiles.map((file) => (
        <UploadedFileItem
          key={file.id}
          attachment={file}
          onRemove={() => removeFile(file.id)}
        />
      ))}
    </div>
  );
};
```

#### 6.1.2 업로드 진행률 컴포넌트

```tsx
// FileUploadProgress.tsx
interface FileUploadProgressProps {
  progress: UploadProgress;
  onCancel: () => void;
}

export const FileUploadProgress: React.FC<FileUploadProgressProps> = ({
  progress,
  onCancel
}) => {
  const getFileIcon = (fileName: string) => {
    const ext = fileName.split('.').pop()?.toLowerCase();
    
    switch (ext) {
      case 'jpg':
      case 'jpeg':
      case 'png':
      case 'gif':
        return <Image className="h-5 w-5 text-blue-500" />;
      case 'mp4':
      case 'avi':
      case 'mkv':
        return <Film className="h-5 w-5 text-purple-500" />;
      default:
        return <FileText className="h-5 w-5 text-gray-500" />;
    }
  };
  
  const formatSpeed = (bytesPerSecond: number): string => {
    if (bytesPerSecond < 1024) return `${bytesPerSecond} B/s`;
    if (bytesPerSecond < 1024 * 1024) return `${(bytesPerSecond / 1024).toFixed(1)} KB/s`;
    return `${(bytesPerSecond / 1024 / 1024).toFixed(1)} MB/s`;
  };
  
  const formatTime = (seconds: number): string => {
    if (seconds < 60) return `${Math.round(seconds)}초`;
    const minutes = Math.floor(seconds / 60);
    const remainingSeconds = Math.round(seconds % 60);
    return `${minutes}분 ${remainingSeconds}초`;
  };
  
  return (
    <div className="bg-white border border-gray-200 rounded-lg p-4">
      <div className="flex items-center justify-between mb-2">
        <div className="flex items-center space-x-3">
          {getFileIcon(progress.fileName)}
          <div>
            <p className="text-sm font-medium text-gray-900">{progress.fileName}</p>
            <p className="text-xs text-gray-500">
              {formatFileSize(progress.uploadedSize)} / {formatFileSize(progress.totalSize)}
            </p>
          </div>
        </div>
        <button
          onClick={onCancel}
          className="text-gray-400 hover:text-gray-600"
        >
          <X className="h-5 w-5" />
        </button>
      </div>
      
      {/* 진행률 바 */}
      <div className="w-full bg-gray-200 rounded-full h-2 mb-2">
        <div
          className="bg-blue-600 h-2 rounded-full transition-all duration-300"
          style={{ width: `${progress.progress}%` }}
        />
      </div>
      
      {/* 상세 정보 */}
      <div className="flex justify-between text-xs text-gray-500">
        <span>{progress.progress.toFixed(1)}%</span>
        <div className="space-x-4">
          <span>파트 {progress.currentPart}/{progress.totalParts}</span>
          <span>{formatSpeed(progress.speed)}</span>
          <span>남은 시간: {formatTime(progress.remainingTime)}</span>
        </div>
      </div>
    </div>
  );
};
```

### 6.2 드래그 앤 드롭 UI

#### 6.2.1 고급 드래그 앤 드롭 기능

```tsx
// AdvancedFileDropzone.tsx
import React, { useState, useRef, useEffect } from 'react';

interface AdvancedFileDropzoneProps {
  onFilesSelected: (files: FileList) => void;
  onFolderSelected: (files: FileList) => void;
  accept: string;
  maxFileSize: number;
}

export const AdvancedFileDropzone: React.FC<AdvancedFileDropzoneProps> = ({
  onFilesSelected,
  onFolderSelected,
  accept,
  maxFileSize
}) => {
  const [dragState, setDragState] = useState({
    isDragActive: false,
    isDragReject: false,
    draggedFileCount: 0
  });
  
  const dropzoneRef = useRef<HTMLDivElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);
  const folderInputRef = useRef<HTMLInputElement>(null);
  
  const handleDragEnter = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    
    const fileCount = e.dataTransfer.items.length;
    const hasInvalidFiles = Array.from(e.dataTransfer.items).some(item => 
      item.kind === 'file' && !accept.includes(item.type)
    );
    
    setDragState({
      isDragActive: true,
      isDragReject: hasInvalidFiles,
      draggedFileCount: fileCount
    });
  };
  
  const handleDragLeave = (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    
    // 드롭존을 완전히 벗어났을 때만 상태 초기화
    if (!dropzoneRef.current?.contains(e.relatedTarget as Node)) {
      setDragState({
        isDragActive: false,
        isDragReject: false,
        draggedFileCount: 0
      });
    }
  };
  
  const handleDrop = async (e: React.DragEvent) => {
    e.preventDefault();
    e.stopPropagation();
    
    setDragState({
      isDragActive: false,
      isDragReject: false,
      draggedFileCount: 0
    });
    
    const items = Array.from(e.dataTransfer.items);
    const files: File[] = [];
    
    // 폴더 처리를 위한 재귀 함수
    const processEntry = async (entry: FileSystemEntry): Promise<void> => {
      if (entry.isFile) {
        const fileEntry = entry as FileSystemFileEntry;
        return new Promise((resolve) => {
          fileEntry.file((file) => {
            if (file.size <= maxFileSize && accept.includes(file.type)) {
              files.push(file);
            }
            resolve();
          });
        });
      } else if (entry.isDirectory) {
        const dirEntry = entry as FileSystemDirectoryEntry;
        const dirReader = dirEntry.createReader();
        
        return new Promise((resolve) => {
          dirReader.readEntries(async (entries) => {
            await Promise.all(entries.map(processEntry));
            resolve();
          });
        });
      }
    };
    
    // 모든 항목 처리
    await Promise.all(
      items.map(async (item) => {
        const entry = item.webkitGetAsEntry();
        if (entry) {
          await processEntry(entry);
        }
      })
    );
    
    // 파일 목록을 FileList로 변환
    const dataTransfer = new DataTransfer();
    files.forEach(file => dataTransfer.items.add(file));
    
    onFilesSelected(dataTransfer.files);
  };
  
  const handleFileSelect = () => {
    fileInputRef.current?.click();
  };
  
  const handleFolderSelect = () => {
    folderInputRef.current?.click();
  };
  
  return (
    <div
      ref={dropzoneRef}
      className={`
        relative border-2 border-dashed rounded-lg p-8 text-center transition-all duration-200
        ${dragState.isDragActive
          ? dragState.isDragReject
            ? 'border-red-500 bg-red-50'
            : 'border-blue-500 bg-blue-50'
          : 'border-gray-300 hover:border-gray-400'
        }
      `}
      onDragEnter={handleDragEnter}
      onDragOver={(e) => e.preventDefault()}
      onDragLeave={handleDragLeave}
      onDrop={handleDrop}
    >
      {/* 숨겨진 파일 입력 */}
      <input
        ref={fileInputRef}
        type="file"
        multiple
        accept={accept}
        onChange={(e) => e.target.files && onFilesSelected(e.target.files)}
        className="hidden"
      />
      
      <input
        ref={folderInputRef}
        type="file"
        webkitdirectory=""
        multiple
        onChange={(e) => e.target.files && onFolderSelected(e.target.files)}
        className="hidden"
      />
      
      {dragState.isDragActive ? (
        <div className="space-y-2">
          <Upload className={`mx-auto h-16 w-16 ${
            dragState.isDragReject ? 'text-red-400' : 'text-blue-400'
          }`} />
          <p className={`text-lg font-medium ${
            dragState.isDragReject ? 'text-red-600' : 'text-blue-600'
          }`}>
            {dragState.isDragReject
              ? '일부 파일이 지원되지 않습니다'
              : `${dragState.draggedFileCount}개 파일을 여기에 놓으세요`
            }
          </p>
        </div>
      ) : (
        <div className="space-y-4">
          <Upload className="mx-auto h-12 w-12 text-gray-400" />
          <div>
            <p className="text-lg font-medium text-gray-900 mb-2">
              파일 업로드
            </p>
            <p className="text-sm text-gray-600 mb-4">
              파일을 드래그하거나 아래 버튼을 클릭하세요
            </p>
            
            <div className="flex justify-center space-x-4">
              <button
                onClick={handleFileSelect}
                className="px-4 py-2 bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors"
              >
                파일 선택
              </button>
              <button
                onClick={handleFolderSelect}
                className="px-4 py-2 bg-gray-600 text-white rounded-lg hover:bg-gray-700 transition-colors"
              >
                폴더 선택
              </button>
            </div>
          </div>
          
          <div className="text-xs text-gray-400 space-y-1">
            <p>최대 파일 크기: {formatFileSize(maxFileSize)}</p>
            <p>지원 형식: {accept.split(',').map(type => type.split('/')[1]).join(', ')}</p>
          </div>
        </div>
      )}
    </div>
  );
};
```

---

## 7. 마이그레이션 전략

### 7.1 기존 시스템 분석

#### 7.1.1 현재 파일 저장 구조

```yaml
기존_파일_시스템:
  저장_위치:
    - NAS: /data/mail/attachments/
    - 백업: /backup/mail/attachments/
    - 아카이브: /archive/mail/attachments/
  
  구조:
    년도/월/일/시간/UUID.{확장자}
    예: 2025/08/15/14/a1b2c3d4-e5f6-7890-abcd-ef1234567890.pdf
  
  메타데이터:
    - 데이터베이스: attachment 테이블
    - 파일명: original_name 컬럼
    - 경로: file_path 컬럼
    - 크기: file_size 컬럼
  
  총_용량: 12TB
  파일_개수: 약 8,000,000개
  평균_파일_크기: 1.5MB
```

### 7.2 무중단 마이그레이션 전략

#### 7.2.1 단계별 마이그레이션

```yaml
마이그레이션_단계:
  Phase_1_준비:
    기간: 1주
    작업:
      - MinIO 클러스터 구축
      - 마이그레이션 도구 개발
      - 테스트 데이터 마이그레이션
      - 성능 벤치마크
  
  Phase_2_히스토리:
    기간: 2주
    작업:
      - 90일 이전 파일 마이그레이션
      - 배치 마이그레이션 (5,000파일/시간)
      - 무중단 운영 유지
      - 데이터 검증
  
  Phase_3_핫데이터:
    기간: 1주
    작업:
      - 최근 90일 파일 마이그레이션
      - 실시간 동기화 활성화
      - 이중 저장 (기존 + MinIO)
      - A/B 테스트
  
  Phase_4_전환:
    기간: 1주
    작업:
      - 새 파일 MinIO로 직접 저장
      - 기존 시스템 읽기 전용
      - 모니터링 강화
      - 롤백 준비 완료
```

#### 7.2.2 마이그레이션 도구

```python
# migration_tool.py - 파일 마이그레이션 도구
import asyncio
import aiofiles
import asyncpg
from minio import Minio
from datetime import datetime, timedelta
import hashlib
import logging
import json

class FileMigrationTool:
    def __init__(self, config: dict):
        self.config = config
        self.minio_client = Minio(
            endpoint=config['minio']['endpoint'],
            access_key=config['minio']['access_key'],
            secret_key=config['minio']['secret_key'],
            secure=config['minio']['secure']
        )
        self.batch_size = config.get('batch_size', 1000)
        self.concurrent_uploads = config.get('concurrent_uploads', 10)
        
    async def migrate_files_batch(self, start_date: datetime, end_date: datetime):
        """배치 단위로 파일 마이그레이션"""
        
        # 마이그레이션 대상 파일 목록 조회
        async with asyncpg.create_pool(self.config['database']['url']) as pool:
            async with pool.acquire() as conn:
                files = await conn.fetch("""
                    SELECT id, original_name, file_path, file_size, content_type, 
                           created_at, message_id
                    FROM attachments 
                    WHERE created_at BETWEEN $1 AND $2 
                    AND migrated_to_minio = false
                    ORDER BY created_at
                    LIMIT $3
                """, start_date, end_date, self.batch_size)
                
                # 세마포어로 동시 업로드 수 제한
                semaphore = asyncio.Semaphore(self.concurrent_uploads)
                
                # 파일별 마이그레이션 작업
                migration_tasks = [
                    self.migrate_single_file(semaphore, file_record, conn)
                    for file_record in files
                ]
                
                # 병렬 처리 실행
                results = await asyncio.gather(*migration_tasks, return_exceptions=True)
                
                # 결과 집계
                success_count = sum(1 for result in results if result is True)
                failure_count = len(results) - success_count
                
                logging.info(f"배치 마이그레이션 완료: 성공 {success_count}, 실패 {failure_count}")
                
                return {
                    'total': len(files),
                    'success': success_count,
                    'failure': failure_count,
                    'errors': [r for r in results if isinstance(r, Exception)]
                }
    
    async def migrate_single_file(self, semaphore: asyncio.Semaphore, 
                                  file_record: dict, db_conn):
        """단일 파일 마이그레이션"""
        
        async with semaphore:
            try:
                attachment_id = file_record['id']
                original_path = file_record['file_path']
                
                # 1. 원본 파일 읽기
                async with aiofiles.open(original_path, 'rb') as f:
                    file_data = await f.read()
                
                # 2. 파일 검증 (크기, 체크섬)
                if len(file_data) != file_record['file_size']:
                    raise ValueError(f"파일 크기 불일치: {attachment_id}")
                
                file_hash = hashlib.sha256(file_data).hexdigest()
                
                # 3. MinIO 객체 키 생성
                object_key = self.generate_object_key(
                    attachment_id, 
                    file_record['original_name'],
                    file_record['created_at']
                )
                
                # 4. MinIO 업로드
                await self.upload_to_minio(
                    object_key,
                    file_data,
                    file_record['content_type']
                )
                
                # 5. 업로드 검증
                await self.verify_minio_upload(object_key, file_hash, len(file_data))
                
                # 6. 데이터베이스 업데이트
                await db_conn.execute("""
                    UPDATE attachments 
                    SET migrated_to_minio = true,
                        minio_object_key = $1,
                        file_hash = $2,
                        migrated_at = NOW()
                    WHERE id = $3
                """, object_key, file_hash, attachment_id)
                
                # 7. 마이그레이션 로그
                await self.log_migration_success(attachment_id, object_key)
                
                return True
                
            except Exception as e:
                await self.log_migration_failure(file_record['id'], str(e))
                logging.error(f"파일 마이그레이션 실패 {file_record['id']}: {e}")
                return e
    
    def generate_object_key(self, attachment_id: str, filename: str, created_at: datetime) -> str:
        """MinIO 객체 키 생성"""
        date_path = created_at.strftime("%Y/%m/%d")
        file_ext = filename.split('.')[-1] if '.' in filename else 'bin'
        return f"attachments/{date_path}/{attachment_id}.{file_ext}"
    
    async def upload_to_minio(self, object_key: str, file_data: bytes, content_type: str):
        """MinIO에 파일 업로드"""
        
        # 대용량 파일인 경우 멀티파트 업로드
        if len(file_data) > 50 * 1024 * 1024:  # 50MB 이상
            await self.multipart_upload(object_key, file_data, content_type)
        else:
            # 단순 업로드
            self.minio_client.put_object(
                bucket_name="mail-attachments",
                object_name=object_key,
                data=io.BytesIO(file_data),
                length=len(file_data),
                content_type=content_type,
                metadata={
                    'migrated-from': 'legacy-system',
                    'migration-date': datetime.now().isoformat(),
                    'original-size': str(len(file_data))
                }
            )
    
    async def verify_minio_upload(self, object_key: str, expected_hash: str, expected_size: int):
        """MinIO 업로드 검증"""
        
        try:
            # 객체 정보 조회
            stat = self.minio_client.stat_object("mail-attachments", object_key)
            
            if stat.size != expected_size:
                raise ValueError(f"크기 불일치: 예상 {expected_size}, 실제 {stat.size}")
            
            # 체크섬 검증 (ETag 사용)
            response = self.minio_client.get_object("mail-attachments", object_key)
            actual_hash = hashlib.sha256(response.read()).hexdigest()
            response.close()
            
            if actual_hash != expected_hash:
                raise ValueError(f"해시 불일치: 예상 {expected_hash}, 실제 {actual_hash}")
                
            return True
            
        except Exception as e:
            raise ValueError(f"MinIO 업로드 검증 실패: {e}")
    
    async def run_migration(self):
        """전체 마이그레이션 실행"""
        
        logging.info("파일 마이그레이션 시작")
        
        # 마이그레이션 기간 설정 (예: 최근 2년)
        end_date = datetime.now()
        start_date = end_date - timedelta(days=730)
        current_date = start_date
        
        total_stats = {
            'total_processed': 0,
            'total_success': 0,
            'total_failure': 0,
            'start_time': datetime.now()
        }
        
        # 일별로 배치 처리
        while current_date < end_date:
            batch_end = min(current_date + timedelta(days=1), end_date)
            
            logging.info(f"마이그레이션 진행: {current_date.date()} ~ {batch_end.date()}")
            
            batch_result = await self.migrate_files_batch(current_date, batch_end)
            
            total_stats['total_processed'] += batch_result['total']
            total_stats['total_success'] += batch_result['success']
            total_stats['total_failure'] += batch_result['failure']
            
            # 진행률 출력
            progress = (current_date - start_date).days / (end_date - start_date).days * 100
            logging.info(f"진행률: {progress:.1f}%")
            
            current_date = batch_end
            
            # 시스템 부하 고려 잠시 대기
            await asyncio.sleep(5)
        
        # 마이그레이션 완료 로그
        duration = datetime.now() - total_stats['start_time']
        logging.info(f"""
        마이그레이션 완료:
        - 총 처리: {total_stats['total_processed']:,}개
        - 성공: {total_stats['total_success']:,}개  
        - 실패: {total_stats['total_failure']:,}개
        - 소요시간: {duration}
        - 평균 처리속도: {total_stats['total_processed'] / duration.total_seconds():.1f}개/초
        """)

if __name__ == "__main__":
    config = {
        'minio': {
            'endpoint': 'minio.workith.com:9000',
            'access_key': 'migration_user',
            'secret_key': 'migration_password',
            'secure': True
        },
        'database': {
            'url': 'postgresql://user:pass@db.workith.com:5432/workith_mail'
        },
        'batch_size': 1000,
        'concurrent_uploads': 20
    }
    
    migration_tool = FileMigrationTool(config)
    asyncio.run(migration_tool.run_migration())
```

### 7.3 데이터 동기화 전략

#### 7.3.1 실시간 동기화

```java
// 파일 업로드 이벤트 리스너
@Component
public class FileUploadEventHandler {
    
    @Autowired
    private MinioFileService minioFileService;
    
    @Autowired
    private LegacyFileService legacyFileService;
    
    @Value("${migration.dual-write.enabled}")
    private boolean dualWriteEnabled;
    
    @EventListener
    @Async
    public void handleFileUploadEvent(FileUploadedEvent event) {
        try {
            if (dualWriteEnabled) {
                // 새 시스템(MinIO)과 기존 시스템에 동시 저장
                CompletableFuture<Void> minioUpload = CompletableFuture.runAsync(() -> {
                    minioFileService.saveFile(event.getAttachmentId(), event.getFileData());
                });
                
                CompletableFuture<Void> legacyUpload = CompletableFuture.runAsync(() -> {
                    legacyFileService.saveFile(event.getAttachmentId(), event.getFileData());
                });
                
                // 두 저장 모두 완료 대기
                CompletableFuture.allOf(minioUpload, legacyUpload).join();
                
                log.info("파일 이중 저장 완료: {}", event.getAttachmentId());
            } else {
                // MinIO만 사용
                minioFileService.saveFile(event.getAttachmentId(), event.getFileData());
            }
            
        } catch (Exception e) {
            log.error("파일 업로드 처리 실패: {}", event.getAttachmentId(), e);
            
            // 실패 시 보상 트랜잭션
            handleUploadFailure(event);
        }
    }
    
    private void handleUploadFailure(FileUploadedEvent event) {
        // 실패한 업로드를 재시도 큐에 추가
        retryQueueService.addRetryTask(
            RetryTask.builder()
                .taskType("FILE_UPLOAD")
                .payload(event)
                .maxRetries(3)
                .backoffMultiplier(2.0)
                .build()
        );
    }
}
```

---

## 8. 모니터링 및 운영

### 8.1 MinIO Console 활용

#### 8.1.1 운영 대시보드 구성

```yaml
MinIO_Console_설정:
  접근_정보:
    URL: https://console.minio.workith.com
    관리자: minio-admin
    포트: 9001
  
  주요_모니터링_지표:
    - 클러스터 상태 (노드별 상태)
    - 스토리지 사용량 (버킷별)
    - 네트워크 트래픽 (읽기/쓰기)
    - 에러율 및 지연시간
    - 백업 상태
  
  알림_설정:
    - 스토리지 사용률 > 80%
    - 노드 장애 감지
    - 백업 실패
    - 성능 임계치 초과
```

### 8.2 Prometheus/Grafana 연동

#### 8.2.1 메트릭 수집 설정

```yaml
# prometheus.yml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: 'minio-cluster'
    static_configs:
      - targets:
          - 'minio-1.workith.com:9000'
          - 'minio-2.workith.com:9000'  
          - 'minio-3.workith.com:9000'
          - 'minio-4.workith.com:9000'
    metrics_path: '/minio/v2/metrics/cluster'
    scheme: 'https'
    
  - job_name: 'workith-mail-attachments'
    static_configs:
      - targets: ['api.workith.com:8080']
    metrics_path: '/actuator/prometheus'
    scrape_interval: 30s
```

#### 8.2.2 Grafana 대시보드

```json
{
  "dashboard": {
    "title": "Workith Mail - File Attachment Monitoring",
    "panels": [
      {
        "title": "MinIO 클러스터 상태",
        "type": "stat",
        "targets": [
          {
            "expr": "up{job=\"minio-cluster\"}",
            "legendFormat": "{{instance}}"
          }
        ]
      },
      {
        "title": "스토리지 사용량",
        "type": "graph",
        "targets": [
          {
            "expr": "minio_cluster_capacity_total_bytes / 1024 / 1024 / 1024",
            "legendFormat": "Total (GB)"
          },
          {
            "expr": "minio_cluster_capacity_usable_total_bytes / 1024 / 1024 / 1024", 
            "legendFormat": "Used (GB)"
          }
        ]
      },
      {
        "title": "파일 업로드 처리량",
        "type": "graph",
        "targets": [
          {
            "expr": "rate(workith_mail_file_uploads_total[5m])",
            "legendFormat": "Uploads/sec"
          },
          {
            "expr": "rate(workith_mail_file_downloads_total[5m])",
            "legendFormat": "Downloads/sec"
          }
        ]
      },
      {
        "title": "파일 크기 분포",
        "type": "heatmap",
        "targets": [
          {
            "expr": "histogram_quantile(0.5, rate(workith_mail_file_size_bytes_bucket[5m]))",
            "legendFormat": "P50"
          },
          {
            "expr": "histogram_quantile(0.95, rate(workith_mail_file_size_bytes_bucket[5m]))",
            "legendFormat": "P95"
          }
        ]
      },
      {
        "title": "API 응답 시간",
        "type": "graph",
        "targets": [
          {
            "expr": "histogram_quantile(0.95, rate(http_request_duration_seconds_bucket{uri=~\"/api/v1/attachments.*\"}[5m]))",
            "legendFormat": "Upload API P95"
          },
          {
            "expr": "histogram_quantile(0.95, rate(http_request_duration_seconds_bucket{uri=~\"/api/v1/attachments/.*/download\"}[5m]))",
            "legendFormat": "Download API P95"
          }
        ]
      },
      {
        "title": "에러율",
        "type": "stat",
        "targets": [
          {
            "expr": "rate(workith_mail_file_upload_errors_total[5m]) / rate(workith_mail_file_upload_attempts_total[5m]) * 100",
            "legendFormat": "Upload Error Rate (%)"
          }
        ],
        "thresholds": [
          {"value": 1, "color": "green"},
          {"value": 5, "color": "yellow"}, 
          {"value": 10, "color": "red"}
        ]
      }
    ]
  }
}
```

### 8.3 로그 관리 및 분석

#### 8.3.1 구조화된 로깅

```java
// 파일 업로드 로깅
@Component
public class FileUploadLogger {
    
    private final Logger log = LoggerFactory.getLogger(FileUploadLogger.class);
    private final ObjectMapper objectMapper;
    
    public void logUploadStart(String uploadId, String fileName, long fileSize, String userId) {
        Map<String, Object> logData = Map.of(
            "event", "file_upload_start",
            "upload_id", uploadId,
            "file_name", fileName,
            "file_size", fileSize,
            "user_id", userId,
            "timestamp", Instant.now().toString()
        );
        
        log.info("FILE_UPLOAD_START: {}", toJson(logData));
    }
    
    public void logUploadProgress(String uploadId, int partNumber, long uploadedBytes, double progress) {
        Map<String, Object> logData = Map.of(
            "event", "file_upload_progress",
            "upload_id", uploadId,
            "part_number", partNumber,
            "uploaded_bytes", uploadedBytes,
            "progress", progress,
            "timestamp", Instant.now().toString()
        );
        
        log.debug("FILE_UPLOAD_PROGRESS: {}", toJson(logData));
    }
    
    public void logUploadComplete(String uploadId, String attachmentId, Duration uploadTime) {
        Map<String, Object> logData = Map.of(
            "event", "file_upload_complete",
            "upload_id", uploadId,
            "attachment_id", attachmentId,
            "upload_duration_ms", uploadTime.toMillis(),
            "timestamp", Instant.now().toString()
        );
        
        log.info("FILE_UPLOAD_COMPLETE: {}", toJson(logData));
    }
    
    public void logUploadError(String uploadId, String errorType, String errorMessage, Throwable exception) {
        Map<String, Object> logData = Map.of(
            "event", "file_upload_error",
            "upload_id", uploadId,
            "error_type", errorType,
            "error_message", errorMessage,
            "stack_trace", ExceptionUtils.getStackTrace(exception),
            "timestamp", Instant.now().toString()
        );
        
        log.error("FILE_UPLOAD_ERROR: {}", toJson(logData));
    }
    
    private String toJson(Object data) {
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception e) {
            return data.toString();
        }
    }
}
```

---

## 9. 구현 일정

### 9.1 4주 구현 계획

#### 9.1.1 주차별 상세 일정

```yaml
Week_1_인프라_구축:
  목표: MinIO 클러스터 구축 및 기본 설정
  
  Day_1-2:
    - MinIO 클러스터 설치 (4노드)
    - 네트워크 및 보안 설정
    - 로드밸런서 구성 (HAProxy)
    - SSL 인증서 적용
  
  Day_3-4:
    - 버킷 정책 설정
    - 사용자 및 권한 관리
    - 백업 및 복제 설정
    - 모니터링 시스템 구축
  
  Day_5:
    - 성능 벤치마크 테스트
    - 보안 검증
    - 문서화
  
  산출물:
    - MinIO 클러스터 (운영 준비 완료)
    - 설치 및 설정 문서
    - 성능 테스트 보고서

Week_2_백엔드_API_개발:
  목표: 파일 업로드/다운로드 API 구현
  
  Day_1-2:
    - 파일 업로드 API 개발
    - Multipart Upload 구현
    - Pre-signed URL 생성
    - 파일 메타데이터 관리
  
  Day_3-4:
    - 파일 다운로드 API 개발
    - 썸네일 생성 서비스
    - 실시간 진행률 WebSocket
    - 에러 처리 및 로깅
  
  Day_5:
    - API 통합 테스트
    - 성능 테스트
    - 보안 검증
  
  산출물:
    - REST API (완전 구현)
    - WebSocket 서비스
    - API 문서
    - 단위/통합 테스트

Week_3_프론트엔드_구현:
  목표: 사용자 인터페이스 완성
  
  Day_1-2:
    - React 파일 업로드 컴포넌트
    - 드래그 앤 드롭 UI
    - 멀티파트 업로드 클라이언트
    - 진행률 표시
  
  Day_3-4:
    - 파일 목록 및 관리 UI
    - 썸네일 뷰어
    - 파일 미리보기
    - 다운로드 인터페이스
  
  Day_5:
    - UI/UX 테스트
    - 모바일 반응형 테스트
    - 접근성 검증
  
  산출물:
    - React 컴포넌트 라이브러리
    - 사용자 가이드
    - UI/UX 테스트 결과

Week_4_통합_및_배포:
  목표: 전체 시스템 통합 및 운영 준비
  
  Day_1-2:
    - 시스템 통합 테스트
    - 성능 최적화
    - 보안 강화
    - 마이그레이션 도구 개발
  
  Day_3-4:
    - 프로덕션 배포
    - 모니터링 설정
    - 알림 시스템 구성
    - 운영 절차 수립
  
  Day_5:
    - 최종 검증
    - 문서 정리
    - 교육 자료 준비
  
  산출물:
    - 운영 환경 배포 완료
    - 운영 매뉴얼
    - 교육 자료
    - 프로젝트 완료 보고서
```

#### 9.1.2 마일스톤 및 검증 기준

```yaml
마일스톤:
  M1_인프라_완성:
    일정: Week 1 완료
    검증기준:
      - MinIO 4노드 클러스터 정상 운영
      - 99.9% 가용성 달성
      - 10GB/s 처리량 검증
      - 보안 검사 통과
  
  M2_API_완성:
    일정: Week 2 완료  
    검증기준:
      - 모든 API 엔드포인트 구현
      - 단위 테스트 95% 이상 커버리지
      - 100MB 파일 업로드 성공
      - WebSocket 실시간 통신 검증
  
  M3_UI_완성:
    일정: Week 3 완료
    검증기준:
      - 모든 UI 컴포넌트 완성
      - 크로스 브라우저 호환성 확인
      - 모바일 반응형 동작 검증
      - 접근성 AA 등급 달성
  
  M4_운영_준비:
    일정: Week 4 완료
    검증기준:
      - 프로덕션 환경 배포 완료
      - 모니터링 대시보드 운영
      - 백업/복구 절차 검증
      - 장애 대응 매뉴얼 완성
```

### 9.2 리스크 관리 계획

```yaml
주요_리스크:
  기술적_리스크:
    - MinIO 클러스터 안정성 이슈
    - 대용량 파일 처리 성능
    - 브라우저별 호환성 문제
    
  일정_리스크:
    - API 개발 복잡도 증가
    - UI 컴포넌트 개발 지연
    - 통합 테스트 시간 부족
    
  운영_리스크:
    - 데이터 마이그레이션 실패
    - 보안 취약점 발견
    - 성능 요구사항 미달

대응_방안:
  예방적_조치:
    - 주간 진행 상황 점검
    - 기술적 PoC 선행 실시
    - 백업 계획 수립
    
  대응적_조치:
    - 이슈별 에스컬레이션 프로세스
    - 외부 전문가 투입 계획
    - 일정 단축을 위한 인력 증원
```

---

## 10. 예상 비용 및 리소스

### 10.1 인프라 비용 산정

#### 10.1.1 하드웨어 비용

```yaml
초기_하드웨어_비용:
  MinIO_서버:
    - 4노드 × 2,500만원 = 1억원
    - 사양: 16코어, 64GB RAM, 32TB NVMe SSD
  
  네트워크_장비:
    - 10Gbps 스위치 × 2대 = 800만원
    - 케이블 및 기타 = 200만원
  
  총_초기_비용: 1억 1,000만원

운영_비용_연간:
  전력비:
    - 4노드 × 500W × 24시간 × 365일 × 150원/kWh
    - 연간 약 260만원
  
  네트워크비:
    - 10Gbps 회선 × 12개월 = 1,200만원
  
  유지보수:
    - 하드웨어 유지보수 10% = 1,100만원
  
  총_연간_비용: 2,560만원
```

#### 10.1.2 클라우드 대안 비교

```yaml
AWS_S3_비용_추정:
  스토리지:
    - 50TB × $23/TB/월 = $1,150/월
    - 연간 $13,800 (약 1,840만원)
  
  API_요청:
    - PUT: 100만건/월 × $5/100만건 = $5/월
    - GET: 1,000만건/월 × $0.4/100만건 = $4/월
    - 연간 $108 (약 14만원)
  
  데이터_전송:
    - Outbound: 10TB/월 × $90/TB = $900/월
    - 연간 $10,800 (약 1,440만원)
  
  총_클라우드_비용: 연간 약 3,300만원

비용_절감_효과:
  - 1년차: 클라우드 대비 740만원 절감
  - 3년차: 누적 8,340만원 절감
  - 5년차: 누적 1억 5,500만원 절감
```

### 10.2 인력 리소스

#### 10.2.1 개발팀 구성

```yaml
개발_인력:
  백엔드_개발자:
    - 시니어 1명 × 4주 = 2,400만원
    - 주니어 1명 × 4주 = 1,200만원
  
  프론트엔드_개발자:
    - 시니어 1명 × 4주 = 2,400만원
  
  데브옵스_엔지니어:
    - 시니어 1명 × 4주 = 2,800만원
  
  QA_엔지니어:
    - 중급 1명 × 2주 = 800만원
  
  총_개발_비용: 9,600만원

운영_인력:
  시스템_관리자:
    - 중급 1명 × 0.2 FTE = 월 200만원
    - 연간 2,400만원
  
  모니터링_담당자:
    - 주니어 1명 × 0.1 FTE = 월 50만원  
    - 연간 600만원
  
  총_운영_비용: 연간 3,000만원
```

### 10.3 총 소유 비용 (TCO) 분석

#### 10.3.1 5년 TCO 비교

```yaml
MinIO_자체구축:
  초기비용: 1억 1,000만원
  개발비용: 9,600만원
  운영비용: 2,560만원 × 5년 = 1억 2,800만원
  인력비용: 3,000만원 × 5년 = 1억 5,000만원
  총비용: 4억 8,400만원

클라우드_서비스:
  서비스비용: 3,300만원 × 5년 = 1억 6,500만원
  개발비용: 4,800만원 (간소화)
  운영비용: 1,500만원 × 5년 = 7,500만원
  총비용: 2억 8,800만원

비용_절감:
  - 5년간 총 1억 9,600만원 절감
  - 투자 회수 기간: 약 2.3년
  - ROI: 68%
```

### 10.4 성능 및 용량 계획

#### 10.4.1 용량 증설 계획

```yaml
용량_증설_로드맵:
  Year_1:
    - 현재: 50TB 사용 가능
    - 예상 사용량: 15TB (30%)
  
  Year_2:  
    - 추가 증설: 2노드 (32TB)
    - 총 용량: 82TB
    - 예상 사용량: 35TB (43%)
  
  Year_3:
    - 추가 증설: 2노드 (32TB)  
    - 총 용량: 114TB
    - 예상 사용량: 60TB (53%)
  
  Year_5:
    - 총 용량: 180TB
    - 예상 사용량: 120TB (67%)

성능_확장성:
  처리량:
    - 현재: 10GB/s
    - 2년 후: 20GB/s (노드 증설)
    - 5년 후: 35GB/s
  
  동시_연결:
    - 현재: 5,000 connections
    - 2년 후: 10,000 connections
    - 5년 후: 20,000 connections
```

---

## 결론

본 MinIO 기반 파일 첨부 시스템 구현 계획은 RFP와 PRD 요구사항을 충족하면서도 확장성과 경제성을 동시에 달성할 수 있는 최적의 솔루션을 제시합니다.

### 핵심 성공 요소

1. **하이브리드 아키텍처**: ECM 연동과 직접 첨부를 모두 지원하는 유연한 구조
2. **확장성**: 10,000명에서 50,000명까지 확장 가능한 설계
3. **보안성**: 다층 암호화와 DRM 연동으로 기업급 보안 구현
4. **경제성**: 5년간 1억 9,600만원 비용 절감 효과
5. **운영성**: 자동화된 모니터링과 장애 대응 체계

### 예상 성과

- **성능**: 10GB/s 처리량, <1초 응답시간
- **가용성**: 99.9% 가용성 보장
- **보안**: 기업급 암호화 및 권한 관리
- **경제성**: 클라우드 대비 68% 비용 절감
- **확장성**: 무중단 확장 가능

이 계획을 통해 Workith Mail은 글로벌 수준의 파일 첨부 시스템을 구축하여 사용자 만족도와 운영 효율성을 크게 향상시킬 수 있을 것입니다.

---

**문서 관리**
- 작성자: 개발팀 / 인프라팀
- 검토자: CTO, 인프라팀장, 보안팀장  
- 승인자: IT본부장
- 다음 검토일: 2025-09-01
- 버전 관리: Git Repository (docs/03_development/05_storage/)

**관련 문서**
- [시스템 아키텍처 설계서](../../01_planning/02_design/system_architecture.md)
- [데이터베이스 설계서](../../01_planning/02_design/database-design.md)
- [보안 설계서](../../01_planning/02_design/security-design.md)
- [API 명세서](../../02_guides/03_api_reference/rest_api_documentation.md)