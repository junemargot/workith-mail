# Phase 1 MVP - MinIO 파일 첨부 시스템 구현 계획

## 문서 정보

- **작성일**: 2025-08-15
- **버전**: 1.0 (MVP)
- **구현 범위**: Phase 1 MVP (4주 개발)
- **목표**: 기본적인 파일 업로드/다운로드 기능 구현

## 1. MVP 범위 정의

### 1.1 포함 기능 ✅

```yaml
MVP_기능:
  파일_업로드:
    - 단일 파일 업로드 (최대 10MB)
    - 다중 파일 선택 (최대 5개)
    - 드래그 앤 드롭 UI
    - 업로드 진행률 표시
  
  파일_다운로드:
    - 직접 다운로드
    - Pre-signed URL (1시간 유효)
  
  파일_관리:
    - 파일 목록 조회
    - 파일 삭제
    - 기본 메타데이터 저장
```

### 1.2 제외 기능 ❌ (Phase 2로 연기)

```yaml
Phase2_연기:
  - 멀티파트 업로드 (대용량 파일)
  - 썸네일 자동 생성
  - DRM 연동
  - ECM 시스템 통합
  - 파일 버전 관리
  - 고급 검색 기능
  - WebSocket 실시간 진행률
  - 클러스터링 (단일 노드로 시작)
```

## 2. 간소화된 아키텍처

### 2.1 MVP 시스템 구성

```
┌─────────────────────────────────────────┐
│         React Frontend                  │
│   - 파일 업로드 컴포넌트                    │
│   - 파일 목록 뷰                          │
└─────────────────────────────────────────┘
                    │
                    ↓ REST API
┌─────────────────────────────────────────┐
│      Spring Boot Backend                │
│   - FileUploadController                │
│   - MinioService                        │
│   - AttachmentRepository               │
└─────────────────────────────────────────┘
                    │
        ┌───────────┴───────────┐
        ↓                       ↓
┌──────────────┐        ┌──────────────┐
│  PostgreSQL  │        │    MinIO     │
│              │        │ (Single Node)│
│ - attachment │        │ - bucket:    │
│   metadata   │        │   mail-files │
└──────────────┘        └──────────────┘
```

### 2.2 MinIO 단일 노드 구성

```yaml
MinIO_MVP_설정:
  노드: 1개 (개발/테스트용)
  포트: 9000 (API), 9001 (Console)
  버킷: mail-files
  용량: 100GB (로컬 볼륨)
  액세스: 
    - Access Key: minioadmin
    - Secret Key: minioadmin123
```

## 3. Docker Compose 설정

### 3.1 docker-compose.yml 추가

```yaml
version: '3.8'

services:
  # 기존 서비스들...
  
  minio:
    image: minio/minio:latest
    container_name: workith-mail-minio
    ports:
      - "9000:9000"
      - "9001:9001"
    environment:
      MINIO_ROOT_USER: minioadmin
      MINIO_ROOT_PASSWORD: minioadmin123
    volumes:
      - minio_data:/data
    command: server /data --console-address ":9001"
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:9000/minio/health/live"]
      interval: 30s
      timeout: 20s
      retries: 3
    networks:
      - workith-network

volumes:
  minio_data:
    driver: local

networks:
  workith-network:
    driver: bridge
```

## 4. 백엔드 구현

### 4.1 의존성 추가 (build.gradle)

```gradle
dependencies {
    // 기존 의존성...
    
    // MinIO
    implementation 'io.minio:minio:8.5.7'
    
    // 파일 업로드
    implementation 'commons-io:commons-io:2.15.1'
    implementation 'org.apache.tika:tika-core:2.9.1'
}
```

### 4.2 application.yml 설정

```yaml
# application.yml
spring:
  servlet:
    multipart:
      enabled: true
      max-file-size: 10MB
      max-request-size: 50MB

minio:
  endpoint: http://localhost:9000
  access-key: minioadmin
  secret-key: minioadmin123
  bucket-name: mail-files
  secure: false

file:
  upload:
    max-size: 10485760  # 10MB
    allowed-types:
      - application/pdf
      - image/jpeg
      - image/png
      - image/gif
      - application/msword
      - application/vnd.openxmlformats-officedocument.wordprocessingml.document
      - application/vnd.ms-excel
      - application/vnd.openxmlformats-officedocument.spreadsheetml.sheet
```

### 4.3 MinIO Configuration

```java
// MinioConfig.java
package com.workith.mail.config;

import io.minio.MinioClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MinioConfig {
    
    @Value("${minio.endpoint}")
    private String endpoint;
    
    @Value("${minio.access-key}")
    private String accessKey;
    
    @Value("${minio.secret-key}")
    private String secretKey;
    
    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
```

### 4.4 파일 업로드 서비스

```java
// FileUploadService.java
package com.workith.mail.service;

import com.workith.mail.entity.Attachment;
import com.workith.mail.repository.AttachmentRepository;
import io.minio.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {
    
    private final MinioClient minioClient;
    private final AttachmentRepository attachmentRepository;
    
    @Value("${minio.bucket-name}")
    private String bucketName;
    
    @Value("${file.upload.max-size}")
    private long maxFileSize;
    
    @PostConstruct
    public void init() {
        try {
            // 버킷이 없으면 생성
            boolean exists = minioClient.bucketExists(
                BucketExistsArgs.builder()
                    .bucket(bucketName)
                    .build()
            );
            
            if (!exists) {
                minioClient.makeBucket(
                    MakeBucketArgs.builder()
                        .bucket(bucketName)
                        .build()
                );
                log.info("버킷 생성 완료: {}", bucketName);
            }
        } catch (Exception e) {
            log.error("MinIO 초기화 실패", e);
            throw new RuntimeException("MinIO 초기화 실패", e);
        }
    }
    
    @Transactional
    public Attachment uploadFile(MultipartFile file, UUID messageId, UUID userId) {
        try {
            // 1. 파일 검증
            validateFile(file);
            
            // 2. 파일 메타데이터 준비
            String fileName = file.getOriginalFilename();
            String objectKey = generateObjectKey(fileName);
            
            // 3. MinIO에 파일 업로드
            minioClient.putObject(
                PutObjectArgs.builder()
                    .bucket(bucketName)
                    .object(objectKey)
                    .stream(file.getInputStream(), file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build()
            );
            
            // 4. DB에 메타데이터 저장
            Attachment attachment = Attachment.builder()
                    .id(UUID.randomUUID())
                    .messageId(messageId)
                    .fileName(fileName)
                    .originalName(fileName)
                    .contentType(file.getContentType())
                    .size(file.getSize())
                    .minioObjectKey(objectKey)
                    .minioBucket(bucketName)
                    .uploadedBy(userId)
                    .uploadedAt(LocalDateTime.now())
                    .build();
            
            return attachmentRepository.save(attachment);
            
        } catch (Exception e) {
            log.error("파일 업로드 실패: {}", file.getOriginalFilename(), e);
            throw new FileUploadException("파일 업로드 실패", e);
        }
    }
    
    public String getDownloadUrl(UUID attachmentId) {
        try {
            Attachment attachment = attachmentRepository.findById(attachmentId)
                    .orElseThrow(() -> new NotFoundException("첨부파일을 찾을 수 없습니다"));
            
            // Pre-signed URL 생성 (1시간 유효)
            String url = minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucketName)
                    .object(attachment.getMinioObjectKey())
                    .expiry(3600)
                    .build()
            );
            
            return url;
            
        } catch (Exception e) {
            log.error("다운로드 URL 생성 실패: {}", attachmentId, e);
            throw new FileOperationException("다운로드 URL 생성 실패", e);
        }
    }
    
    @Transactional
    public void deleteFile(UUID attachmentId, UUID userId) {
        try {
            Attachment attachment = attachmentRepository.findById(attachmentId)
                    .orElseThrow(() -> new NotFoundException("첨부파일을 찾을 수 없습니다"));
            
            // MinIO에서 파일 삭제
            minioClient.removeObject(
                RemoveObjectArgs.builder()
                    .bucket(bucketName)
                    .object(attachment.getMinioObjectKey())
                    .build()
            );
            
            // DB에서 메타데이터 삭제
            attachmentRepository.delete(attachment);
            
            log.info("파일 삭제 완료: {}", attachmentId);
            
        } catch (Exception e) {
            log.error("파일 삭제 실패: {}", attachmentId, e);
            throw new FileOperationException("파일 삭제 실패", e);
        }
    }
    
    private void validateFile(MultipartFile file) {
        if (file.isEmpty()) {
            throw new ValidationException("빈 파일은 업로드할 수 없습니다");
        }
        
        if (file.getSize() > maxFileSize) {
            throw new ValidationException("파일 크기가 10MB를 초과합니다");
        }
        
        // 파일 타입 검증 (추가 구현 필요)
    }
    
    private String generateObjectKey(String fileName) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String uuid = UUID.randomUUID().toString();
        String extension = fileName.substring(fileName.lastIndexOf("."));
        return String.format("%s/%s%s", timestamp, uuid, extension);
    }
}
```

### 4.5 컨트롤러 구현

```java
// AttachmentController.java
package com.workith.mail.controller;

import com.workith.mail.dto.ApiResponse;
import com.workith.mail.dto.AttachmentDto;
import com.workith.mail.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/attachments")
@RequiredArgsConstructor
public class AttachmentController {
    
    private final FileUploadService fileUploadService;
    
    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<AttachmentDto>> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam("messageId") UUID messageId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        Attachment attachment = fileUploadService.uploadFile(
            file, 
            messageId, 
            UUID.fromString(principal.getUserId())
        );
        
        return ResponseEntity.ok(ApiResponse.success(
            AttachmentDto.from(attachment)
        ));
    }
    
    @PostMapping("/upload-multiple")
    public ResponseEntity<ApiResponse<List<AttachmentDto>>> uploadMultipleFiles(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam("messageId") UUID messageId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (files.size() > 5) {
            throw new ValidationException("한 번에 최대 5개 파일만 업로드 가능합니다");
        }
        
        List<Attachment> attachments = files.stream()
            .map(file -> fileUploadService.uploadFile(
                file, 
                messageId, 
                UUID.fromString(principal.getUserId())
            ))
            .collect(Collectors.toList());
        
        return ResponseEntity.ok(ApiResponse.success(
            attachments.stream()
                .map(AttachmentDto::from)
                .collect(Collectors.toList())
        ));
    }
    
    @GetMapping("/{attachmentId}/download-url")
    public ResponseEntity<ApiResponse<DownloadUrlDto>> getDownloadUrl(
            @PathVariable UUID attachmentId) {
        
        String url = fileUploadService.getDownloadUrl(attachmentId);
        
        return ResponseEntity.ok(ApiResponse.success(
            new DownloadUrlDto(url, LocalDateTime.now().plusHours(1))
        ));
    }
    
    @DeleteMapping("/{attachmentId}")
    public ResponseEntity<ApiResponse<Void>> deleteFile(
            @PathVariable UUID attachmentId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        fileUploadService.deleteFile(
            attachmentId, 
            UUID.fromString(principal.getUserId())
        );
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }
}
```

### 4.6 엔티티 및 DTO

```java
// Attachment.java
package com.workith.mail.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "attachments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Attachment extends BaseEntity {
    
    @Id
    @GeneratedValue(generator = "uuid-v7")
    @GenericGenerator(name = "uuid-v7", strategy = "com.workith.mail.common.util.UUIDv7Generator")
    private UUID id;
    
    @Column(name = "message_id")
    private UUID messageId;
    
    @Column(name = "file_name", nullable = false)
    private String fileName;
    
    @Column(name = "original_name", nullable = false)
    private String originalName;
    
    @Column(name = "content_type")
    private String contentType;
    
    @Column(name = "size")
    private Long size;
    
    @Column(name = "minio_object_key", nullable = false)
    private String minioObjectKey;
    
    @Column(name = "minio_bucket", nullable = false)
    private String minioBucket;
    
    @Column(name = "uploaded_by")
    private UUID uploadedBy;
    
    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt;
}
```

## 5. 프론트엔드 구현

### 5.1 파일 업로드 컴포넌트

```tsx
// FileUpload.tsx
import React, { useState, useCallback } from 'react';
import { useDropzone } from 'react-dropzone';
import { Upload, X, File, CheckCircle, AlertCircle } from 'lucide-react';
import { attachmentApi } from '../../services/api/attachmentApi';

interface FileUploadProps {
  messageId: string;
  onFilesUploaded: (attachments: Attachment[]) => void;
}

interface UploadFile {
  file: File;
  id: string;
  status: 'pending' | 'uploading' | 'success' | 'error';
  progress: number;
  error?: string;
}

export const FileUpload: React.FC<FileUploadProps> = ({ 
  messageId, 
  onFilesUploaded 
}) => {
  const [uploadFiles, setUploadFiles] = useState<UploadFile[]>([]);
  const [uploadedAttachments, setUploadedAttachments] = useState<Attachment[]>([]);

  const onDrop = useCallback((acceptedFiles: File[]) => {
    // 파일 개수 제한
    if (acceptedFiles.length > 5) {
      alert('한 번에 최대 5개 파일만 업로드 가능합니다');
      return;
    }

    // 파일 크기 검증
    const oversizedFiles = acceptedFiles.filter(file => file.size > 10 * 1024 * 1024);
    if (oversizedFiles.length > 0) {
      alert('파일 크기는 10MB를 초과할 수 없습니다');
      return;
    }

    // 업로드 파일 목록에 추가
    const newFiles = acceptedFiles.map(file => ({
      file,
      id: Math.random().toString(36).substr(2, 9),
      status: 'pending' as const,
      progress: 0
    }));

    setUploadFiles(prev => [...prev, ...newFiles]);

    // 각 파일 업로드 시작
    newFiles.forEach(uploadFile => {
      uploadSingleFile(uploadFile);
    });
  }, [messageId]);

  const uploadSingleFile = async (uploadFile: UploadFile) => {
    try {
      // 상태를 'uploading'으로 변경
      setUploadFiles(prev => 
        prev.map(f => 
          f.id === uploadFile.id 
            ? { ...f, status: 'uploading', progress: 30 } 
            : f
        )
      );

      // FormData 생성
      const formData = new FormData();
      formData.append('file', uploadFile.file);
      formData.append('messageId', messageId);

      // 파일 업로드
      const response = await attachmentApi.uploadFile(formData, {
        onUploadProgress: (progressEvent) => {
          const progress = Math.round((progressEvent.loaded * 100) / progressEvent.total!);
          setUploadFiles(prev => 
            prev.map(f => 
              f.id === uploadFile.id 
                ? { ...f, progress } 
                : f
            )
          );
        }
      });

      // 성공 처리
      setUploadFiles(prev => 
        prev.map(f => 
          f.id === uploadFile.id 
            ? { ...f, status: 'success', progress: 100 } 
            : f
        )
      );

      setUploadedAttachments(prev => [...prev, response.data]);

    } catch (error) {
      // 에러 처리
      setUploadFiles(prev => 
        prev.map(f => 
          f.id === uploadFile.id 
            ? { ...f, status: 'error', error: '업로드 실패' } 
            : f
        )
      );
    }
  };

  const removeFile = (id: string) => {
    setUploadFiles(prev => prev.filter(f => f.id !== id));
  };

  const { getRootProps, getInputProps, isDragActive } = useDropzone({
    onDrop,
    accept: {
      'image/*': ['.jpeg', '.jpg', '.png', '.gif'],
      'application/pdf': ['.pdf'],
      'application/msword': ['.doc'],
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document': ['.docx'],
    },
    maxSize: 10 * 1024 * 1024, // 10MB
    maxFiles: 5
  });

  return (
    <div className="space-y-4">
      {/* 드롭존 */}
      <div
        {...getRootProps()}
        className={`
          border-2 border-dashed rounded-lg p-6 text-center cursor-pointer transition-colors
          ${isDragActive ? 'border-blue-500 bg-blue-50' : 'border-gray-300 hover:border-gray-400'}
        `}
      >
        <input {...getInputProps()} />
        <Upload className="mx-auto h-8 w-8 text-gray-400 mb-2" />
        <p className="text-sm text-gray-600">
          {isDragActive
            ? '파일을 여기에 놓으세요'
            : '파일을 드래그하거나 클릭하여 업로드'
          }
        </p>
        <p className="text-xs text-gray-400 mt-1">
          최대 5개 파일, 파일당 10MB 제한
        </p>
      </div>

      {/* 업로드 파일 목록 */}
      {uploadFiles.length > 0 && (
        <div className="space-y-2">
          {uploadFiles.map((uploadFile) => (
            <div
              key={uploadFile.id}
              className="flex items-center justify-between p-3 bg-white border rounded-lg"
            >
              <div className="flex items-center space-x-3">
                <File className="h-5 w-5 text-gray-400" />
                <div>
                  <p className="text-sm font-medium text-gray-900">
                    {uploadFile.file.name}
                  </p>
                  <p className="text-xs text-gray-500">
                    {(uploadFile.file.size / 1024 / 1024).toFixed(2)} MB
                  </p>
                </div>
              </div>

              <div className="flex items-center space-x-2">
                {uploadFile.status === 'uploading' && (
                  <div className="w-24 h-2 bg-gray-200 rounded-full">
                    <div
                      className="h-full bg-blue-500 rounded-full transition-all"
                      style={{ width: `${uploadFile.progress}%` }}
                    />
                  </div>
                )}

                {uploadFile.status === 'success' && (
                  <CheckCircle className="h-5 w-5 text-green-500" />
                )}

                {uploadFile.status === 'error' && (
                  <AlertCircle className="h-5 w-5 text-red-500" />
                )}

                <button
                  onClick={() => removeFile(uploadFile.id)}
                  className="text-gray-400 hover:text-gray-600"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
};
```

### 5.2 API 클라이언트

```typescript
// attachmentApi.ts
import { apiClient } from '../apiClient';

export interface Attachment {
  attachmentId: string;
  fileName: string;
  originalName: string;
  contentType: string;
  size: number;
  uploadedAt: string;
  downloadUrl?: string;
}

export interface DownloadUrlResponse {
  downloadUrl: string;
  expiresAt: string;
}

export const attachmentApi = {
  uploadFile: (formData: FormData, config?: any) => {
    return apiClient.post<Attachment>('/attachments/upload', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
      ...config
    });
  },

  uploadMultipleFiles: (formData: FormData) => {
    return apiClient.post<Attachment[]>('/attachments/upload-multiple', formData, {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    });
  },

  getDownloadUrl: (attachmentId: string) => {
    return apiClient.get<DownloadUrlResponse>(`/attachments/${attachmentId}/download-url`);
  },

  deleteFile: (attachmentId: string) => {
    return apiClient.delete(`/attachments/${attachmentId}`);
  },

  getAttachmentsByMessage: (messageId: string) => {
    return apiClient.get<Attachment[]>(`/messages/${messageId}/attachments`);
  }
};
```

## 6. 데이터베이스 마이그레이션

### 6.1 Flyway 마이그레이션 스크립트

```sql
-- V1.4__create_attachments_table.sql
CREATE TABLE IF NOT EXISTS attachments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID REFERENCES messages(id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100),
    size BIGINT,
    minio_object_key VARCHAR(500) NOT NULL,
    minio_bucket VARCHAR(100) NOT NULL,
    uploaded_by UUID REFERENCES users(id),
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 인덱스 생성
CREATE INDEX idx_attachments_message_id ON attachments(message_id);
CREATE INDEX idx_attachments_uploaded_by ON attachments(uploaded_by);
CREATE INDEX idx_attachments_uploaded_at ON attachments(uploaded_at DESC);
```

## 7. 테스트 환경 설정

### 7.1 통합 테스트

```java
// FileUploadServiceTest.java
@SpringBootTest
@AutoConfigureMockMvc
@TestContainers
class FileUploadServiceTest {
    
    @Container
    static GenericContainer<?> minioContainer = new GenericContainer<>("minio/minio:latest")
            .withExposedPorts(9000)
            .withEnv("MINIO_ROOT_USER", "minioadmin")
            .withEnv("MINIO_ROOT_PASSWORD", "minioadmin123")
            .withCommand("server /data");
    
    @Autowired
    private FileUploadService fileUploadService;
    
    @Test
    void 파일_업로드_성공() throws Exception {
        // Given
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "test.pdf",
            "application/pdf",
            "Test content".getBytes()
        );
        
        UUID messageId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        
        // When
        Attachment attachment = fileUploadService.uploadFile(file, messageId, userId);
        
        // Then
        assertThat(attachment).isNotNull();
        assertThat(attachment.getFileName()).isEqualTo("test.pdf");
        assertThat(attachment.getSize()).isEqualTo(12L);
    }
}
```

## 8. 배포 및 운영

### 8.1 개발 환경 실행

```bash
# 1. Docker 컨테이너 시작
docker-compose up -d postgres redis minio

# 2. MinIO 초기 설정 확인
# 브라우저에서 http://localhost:9001 접속
# ID: minioadmin / PW: minioadmin123

# 3. 백엔드 실행
./gradlew bootRun

# 4. 프론트엔드 실행
cd frontend
pnpm install
pnpm run dev
```

### 8.2 모니터링

```yaml
모니터링_항목:
  MinIO_Console:
    URL: http://localhost:9001
    메트릭:
      - 스토리지 사용량
      - API 요청 수
      - 네트워크 트래픽
  
  Application_Logs:
    - 업로드 성공/실패율
    - 평균 업로드 시간
    - 파일 크기 분포
```

## 9. 제한사항 및 향후 계획

### 9.1 MVP 제한사항

```yaml
제한사항:
  - 파일 크기: 10MB 제한
  - 동시 업로드: 5개 파일
  - 썸네일: 미지원
  - 버전 관리: 미지원
  - 고가용성: 단일 노드
```

### 9.2 Phase 2 계획

```yaml
Phase2_확장:
  Week_1-2:
    - 멀티파트 업로드 (100MB 지원)
    - 썸네일 자동 생성
    - WebSocket 실시간 진행률
  
  Week_3-4:
    - MinIO 클러스터링 (4노드)
    - ECM 시스템 연동
    - DRM 보호 기능
    - 파일 버전 관리
```

## 10. 성과 지표

### 10.1 MVP 목표

```yaml
성능_목표:
  - 업로드 성공률: > 99%
  - 평균 업로드 시간: < 3초 (10MB 기준)
  - 동시 사용자: 100명
  - 일일 업로드: 1,000개 파일
  
사용성_목표:
  - 드래그 앤 드롭 지원
  - 진행률 표시
  - 에러 처리 및 재시도
```

---

## 결론

Phase 1 MVP는 핵심 파일 업로드/다운로드 기능에 집중하여 4주 내 구현 가능한 현실적인 범위로 설정되었습니다. MinIO 단일 노드로 시작하여 안정성을 확보한 후, Phase 2에서 고급 기능과 확장성을 추가할 예정입니다.