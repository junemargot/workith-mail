package com.workith.mail.service;

import com.workith.mail.config.MinioConfig;
import com.workith.mail.domain.entity.Attachment;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.dto.AttachmentDto;
import com.workith.mail.exception.FileUploadException;
import com.workith.mail.repository.AttachmentRepository;
import com.workith.mail.repository.MessageRepository;
import com.workith.mail.common.util.UUIDv7Generator;
import io.minio.*;
import io.minio.errors.*;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 파일 업로드 서비스
 * Phase 1 MVP MinIO 기반 파일 업로드/다운로드/관리 서비스
 * 
 * 주요 기능:
 * - 파일 업로드 (MultipartFile → MinIO)
 * - Pre-signed URL 생성 (임시 다운로드 링크)
 * - 파일 삭제 및 정리
 * - 사용자별 저장소 사용량 관리
 * - 파일 무결성 검증
 * 
 * Phase 1 제약사항:
 * - 파일 크기 10MB 제한
 * - 단일 버킷 사용 (mail-files)
 * - 멀티파트 업로드 미지원
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.minio.enabled", havingValue = "true", matchIfMissing = false)
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FileUploadService {

    private final MinioClient minioClient;
    private final MinioConfig.MinioProperties minioProperties;
    private final AttachmentRepository attachmentRepository;
    private final MessageRepository messageRepository;
    
    // Phase 1 상수들
    private static final long PHASE1_MAX_FILE_SIZE = 10 * 1024 * 1024; // 10MB
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            // 이미지
            "image/jpeg", "image/png", "image/gif", "image/webp", "image/bmp",
            // 문서
            "application/pdf", "text/plain", "text/html",
            "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            // 압축 파일
            "application/zip", "application/x-rar-compressed", "application/x-7z-compressed"
    );
    
    /**
     * 서비스 초기화
     * 애플리케이션 시작 시 MinIO 버킷 존재 확인 및 생성
     */
    @jakarta.annotation.PostConstruct
    public void initializeService() {
        log.info("FileUploadService 초기화 시작");
        
        CompletableFuture.runAsync(() -> {
            try {
                ensureBucketExists();
                log.info("FileUploadService 초기화 완료 - 버킷: {}", minioProperties.getBucketName());
            } catch (Exception e) {
                log.error("FileUploadService 초기화 실패", e);
            }
        });
    }
    
    /**
     * 파일 업로드
     * MultipartFile을 MinIO에 업로드하고 데이터베이스에 메타데이터 저장
     * 
     * @param file 업로드할 파일
     * @param request 업로드 요청 정보
     * @return 업로드 완료 응답 DTO
     * @throws FileUploadException 업로드 실패 시
     */
    @Transactional
    public AttachmentDto.UploadResponse uploadFile(MultipartFile file, AttachmentDto.UploadRequest request) {
        log.info("파일 업로드 시작 - 파일명: {}, 크기: {}", file.getOriginalFilename(), file.getSize());
        
        // 1. 기본 검증
        validateFile(file, request);
        
        // 2. MinIO에 파일 업로드
        String objectName = generateObjectName(file.getOriginalFilename());
        ObjectWriteResponse uploadResponse = uploadToMinio(file, objectName);
        
        // 3. 데이터베이스에 메타데이터 저장
        Attachment attachment = createAttachmentEntity(file, request, objectName, uploadResponse);
        Attachment savedAttachment = attachmentRepository.save(attachment);
        
        // 4. 응답 DTO 생성
        AttachmentDto.UploadResponse response = buildUploadResponse(savedAttachment);
        
        log.info("파일 업로드 완료 - ID: {}, 객체명: {}", savedAttachment.getId(), objectName);
        return response;
    }
    
    /**
     * Pre-signed URL 생성
     * 임시 다운로드 링크 생성 (브라우저에서 직접 MinIO 접근 가능)
     * 
     * @param request Pre-signed URL 요청 정보
     * @return Pre-signed URL 응답 DTO
     * @throws FileUploadException URL 생성 실패 시
     */
    public AttachmentDto.PreSignedUrlResponse generatePreSignedUrl(AttachmentDto.PreSignedUrlRequest request) {
        log.debug("Pre-signed URL 생성 시작 - 첨부파일 ID: {}", request.getAttachmentId());
        
        // 1. 첨부파일 조회
        Attachment attachment = attachmentRepository.findById(request.getAttachmentId())
                .orElseThrow(() -> FileUploadException.fileNotFound("첨부파일 ID: " + request.getAttachmentId()));
        
        try {
            // 2. Pre-signed URL 생성
            Map<String, String> extraHeaders = new HashMap<>();
            if (request.getDownloadFilename() != null) {
                extraHeaders.put("Content-Disposition", 
                        "attachment; filename=\"" + request.getDownloadFilename() + "\"");
            }
            
            String preSignedUrl = minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(attachment.getBucketName())
                            .object(attachment.getObjectName())
                            .expiry(request.getExpirySeconds(), TimeUnit.SECONDS)
                            .extraHeaders(extraHeaders)
                            .build()
            );
            
            // 3. 응답 DTO 생성
            LocalDateTime expiryTime = LocalDateTime.now().plusSeconds(request.getExpirySeconds());
            AttachmentDto.Info fileInfo = buildFileInfo(attachment);
            
            AttachmentDto.PreSignedUrlResponse response = AttachmentDto.PreSignedUrlResponse.builder()
                    .url(preSignedUrl)
                    .expiryTime(expiryTime)
                    .fileInfo(fileInfo)
                    .build();
            
            log.debug("Pre-signed URL 생성 완료 - 만료시간: {}", expiryTime);
            return response;
            
        } catch (Exception e) {
            log.error("Pre-signed URL 생성 실패 - 첨부파일 ID: {}", request.getAttachmentId(), e);
            throw new FileUploadException(FileUploadException.ErrorType.MINIO_DOWNLOAD_FAILED, 
                    attachment.getOriginalFilename(), null, e);
        }
    }
    
    /**
     * 파일 삭제
     * MinIO에서 파일을 삭제하고 데이터베이스에서 메타데이터 제거
     * 
     * @param request 삭제 요청 정보
     * @throws FileUploadException 삭제 실패 시
     */
    @Transactional
    public void deleteFile(AttachmentDto.DeleteRequest request) {
        log.info("파일 삭제 시작 - 첨부파일 ID: {}", request.getAttachmentId());
        
        // 1. 첨부파일 조회
        Attachment attachment = attachmentRepository.findById(request.getAttachmentId())
                .orElseThrow(() -> FileUploadException.fileNotFound("첨부파일 ID: " + request.getAttachmentId()));
        
        // 2. 메시지 연결 확인 (강제 삭제가 아닌 경우)
        if (!request.getForceDelete() && attachment.getMessage() != null) {
            throw new FileUploadException(FileUploadException.ErrorType.ACCESS_DENIED,
                    "메시지에 연결된 파일은 삭제할 수 없습니다. 강제 삭제를 사용하세요.");
        }
        
        try {
            // 3. MinIO에서 파일 삭제
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(attachment.getBucketName())
                            .object(attachment.getObjectName())
                            .build()
            );
            
            // 4. 데이터베이스에서 메타데이터 삭제
            attachmentRepository.delete(attachment);
            
            log.info("파일 삭제 완료 - 객체명: {}", attachment.getObjectName());
            
        } catch (Exception e) {
            log.error("파일 삭제 실패 - 첨부파일 ID: {}", request.getAttachmentId(), e);
            throw new FileUploadException(FileUploadException.ErrorType.MINIO_DELETE_FAILED,
                    attachment.getOriginalFilename(), null, e);
        }
    }
    
    /**
     * 사용자별 저장소 사용량 조회
     * 
     * @param userId 사용자 ID
     * @return 저장소 사용량 정보
     */
    public AttachmentDto.StorageUsage getUserStorageUsage(UUID userId) {
        log.debug("사용자 저장소 사용량 조회 - 사용자 ID: {}", userId);
        
        // 사용자의 총 파일 수와 용량 계산
        List<Attachment> userAttachments = attachmentRepository.findByUserId(userId);
        long totalFiles = userAttachments.size();
        long totalSizeBytes = attachmentRepository.calculateUserStorageUsage(userId);
        
        // Phase 1 가정: 사용자당 1GB 제한
        final long PHASE1_USER_QUOTA = 1024 * 1024 * 1024L; // 1GB
        double usagePercentage = (double) totalSizeBytes / PHASE1_USER_QUOTA * 100;
        
        return AttachmentDto.StorageUsage.builder()
                .userId(userId)
                .totalFiles(totalFiles)
                .totalSizeBytes(totalSizeBytes)
                .formattedTotalSize(formatFileSize(totalSizeBytes))
                .usagePercentage(Math.min(usagePercentage, 100.0))
                .lastUpdated(LocalDateTime.now())
                .build();
    }
    
    /**
     * 첨부파일 목록 조회
     * 
     * @param messageId 메시지 ID (선택사항)
     * @return 첨부파일 정보 목록
     */
    public List<AttachmentDto.Info> getAttachments(UUID messageId) {
        log.debug("첨부파일 목록 조회 - 메시지 ID: {}", messageId);
        
        List<Attachment> attachments;
        if (messageId != null) {
            attachments = attachmentRepository.findByMessageIdOrderByCreatedAtDesc(messageId);
        } else {
            attachments = attachmentRepository.findAll();
        }
        
        return attachments.stream()
                .map(this::buildFileInfo)
                .toList();
    }
    
    // === Private Helper 메소드들 ===
    
    /**
     * 파일 검증
     * Phase 1 제약사항에 따른 파일 유효성 검사
     */
    private void validateFile(MultipartFile file, AttachmentDto.UploadRequest request) {
        // 파일 존재 확인
        if (file == null || file.isEmpty()) {
            throw new FileUploadException(FileUploadException.ErrorType.FILE_EMPTY);
        }
        
        // 파일 크기 확인
        if (file.getSize() > PHASE1_MAX_FILE_SIZE) {
            throw FileUploadException.fileTooLarge(
                    file.getOriginalFilename(), 
                    file.getSize(), 
                    PHASE1_MAX_FILE_SIZE
            );
        }
        
        // 파일명 확인
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.trim().isEmpty()) {
            throw new FileUploadException(FileUploadException.ErrorType.INVALID_FILENAME);
        }
        
        // 콘텐츠 타입 확인 (Phase 1에서는 제한적 지원)
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            log.warn("지원하지 않는 파일 형식 시도 - 파일: {}, 타입: {}", originalFilename, contentType);
            throw new FileUploadException(FileUploadException.ErrorType.INVALID_FILE_TYPE,
                    "지원하지 않는 파일 형식입니다: " + contentType);
        }
        
        // 요청 DTO 검증
        if (request != null && !request.isValid()) {
            throw new FileUploadException(FileUploadException.ErrorType.INVALID_FILENAME,
                    "유효하지 않은 업로드 요청입니다.");
        }
    }
    
    /**
     * MinIO 객체 이름 생성
     * UUIDv7 기반 고유한 객체 이름 생성
     */
    private String generateObjectName(String originalFilename) {
        String uuid = UUIDv7Generator.generate().toString();
        String extension = getFileExtension(originalFilename);
        
        // Phase 1에서는 날짜 기반 폴더 구조 사용
        LocalDateTime now = LocalDateTime.now();
        String dateFolder = String.format("%04d/%02d/%02d", 
                now.getYear(), now.getMonthValue(), now.getDayOfMonth());
        
        return extension.isEmpty() ? 
                String.format("%s/%s", dateFolder, uuid) :
                String.format("%s/%s.%s", dateFolder, uuid, extension);
    }
    
    /**
     * 파일 확장자 추출
     */
    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }
    
    /**
     * MinIO에 파일 업로드
     */
    private ObjectWriteResponse uploadToMinio(MultipartFile file, String objectName) {
        try (InputStream inputStream = file.getInputStream()) {
            
            return minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(minioProperties.getBucketName())
                            .object(objectName)
                            .stream(inputStream, file.getSize(), -1)
                            .contentType(file.getContentType())
                            .build()
            );
            
        } catch (Exception e) {
            log.error("MinIO 파일 업로드 실패 - 객체명: {}", objectName, e);
            throw new FileUploadException(FileUploadException.ErrorType.MINIO_UPLOAD_FAILED,
                    file.getOriginalFilename(), file.getSize(), e);
        }
    }
    
    /**
     * Attachment 엔티티 생성
     */
    private Attachment createAttachmentEntity(MultipartFile file, AttachmentDto.UploadRequest request, 
                                            String objectName, ObjectWriteResponse uploadResponse) {
        
        Attachment.AttachmentBuilder builder = Attachment.builder()
                .filename(generateSafeFilename(file.getOriginalFilename()))
                .originalFilename(file.getOriginalFilename())
                .contentType(file.getContentType())
                .sizeBytes(Math.toIntExact(file.getSize()))
                .filePath("minio://" + minioProperties.getBucketName() + "/" + objectName)
                .bucketName(minioProperties.getBucketName())
                .objectName(objectName)
                .etag(uploadResponse.etag())
                .isInline(request != null ? request.getIsInline() : false);
        
        // 메시지 연결 (요청에 메시지 ID가 있는 경우)
        if (request != null && request.getMessageId() != null) {
            Message message = messageRepository.findById(request.getMessageId())
                    .orElse(null);
            builder.message(message);
        }
        
        // 콘텐츠 ID 설정 (인라인 이미지용)
        if (request != null && request.getContentId() != null) {
            builder.contentId(request.getContentId());
        }
        
        return builder.build();
    }
    
    /**
     * 파일 다운로드
     * MinIO에서 파일을 직접 다운로드하여 반환
     * 
     * @param attachmentId 첨부파일 ID
     * @return 파일 바이너리 데이터를 포함한 ResponseEntity
     * @throws FileUploadException 다운로드 실패 시
     */
    public ResponseEntity<byte[]> downloadFile(UUID attachmentId) throws FileUploadException {
        log.info("파일 다운로드 시작 - 첨부파일 ID: {}", attachmentId);
        
        // 첨부파일 조회
        Attachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new FileUploadException(
                        FileUploadException.ErrorType.FILE_NOT_FOUND,
                        "첨부파일을 찾을 수 없습니다: " + attachmentId
                ));
        
        try {
            // MinIO에서 파일 가져오기
            GetObjectArgs getObjectArgs = GetObjectArgs.builder()
                    .bucket(attachment.getBucketName())
                    .object(attachment.getObjectName())
                    .build();
            
            GetObjectResponse objectResponse = minioClient.getObject(getObjectArgs);
            
            // 파일 데이터 읽기
            byte[] fileData = objectResponse.readAllBytes();
            objectResponse.close();
            
            // HTTP 헤더 설정
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(attachment.getContentType()));
            headers.setContentLength(fileData.length);
            headers.setContentDisposition(ContentDisposition.attachment()
                    .filename(attachment.getOriginalFilename(), StandardCharsets.UTF_8)
                    .build());
            
            log.info("파일 다운로드 완료 - 파일명: {}, 크기: {} bytes", 
                    attachment.getOriginalFilename(), fileData.length);
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(fileData);
                    
        } catch (Exception e) {
            log.error("파일 다운로드 실패 - 첨부파일 ID: {}", attachmentId, e);
            throw new FileUploadException(
                    FileUploadException.ErrorType.DOWNLOAD_FAILED,
                    "파일 다운로드에 실패했습니다: " + e.getMessage()
            );
        }
    }
    
    /**
     * 안전한 파일명 생성
     */
    private String generateSafeFilename(String originalFilename) {
        if (originalFilename == null) return "unnamed_file";
        
        return originalFilename
                .replaceAll("[^a-zA-Z0-9가-힣._-]", "_")
                .replaceAll("_{2,}", "_")
                .replaceAll("^_+|_+$", "");
    }
    
    /**
     * 업로드 응답 DTO 생성
     */
    private AttachmentDto.UploadResponse buildUploadResponse(Attachment attachment) {
        return AttachmentDto.UploadResponse.builder()
                .id(attachment.getId())
                .originalFilename(attachment.getOriginalFilename())
                .contentType(attachment.getContentType())
                .sizeBytes(attachment.getSizeBytes())
                .formattedSize(attachment.getFormattedSize())
                .bucketName(attachment.getBucketName())
                .objectName(attachment.getObjectName())
                .downloadUrl("/api/v1/attachments/" + attachment.getId() + "/download")
                .etag(attachment.getEtag())
                .createdAt(attachment.getCreatedAt())
                .isInline(attachment.getIsInline())
                .contentId(attachment.getContentId())
                .build();
    }
    
    /**
     * 파일 정보 DTO 생성
     */
    private AttachmentDto.Info buildFileInfo(Attachment attachment) {
        String fileType = "other";
        if (attachment.isImage()) fileType = "image";
        else if (attachment.isPdf()) fileType = "pdf";
        else if (attachment.isDocument()) fileType = "document";
        
        return AttachmentDto.Info.builder()
                .id(attachment.getId())
                .displayName(attachment.getDisplayName())
                .contentType(attachment.getContentType())
                .formattedSize(attachment.getFormattedSize())
                .downloadUrl("/api/v1/attachments/" + attachment.getId() + "/download")
                .fileType(fileType)
                .createdAt(attachment.getCreatedAt())
                .isInline(attachment.getIsInline())
                .build();
    }
    
    /**
     * 버킷 존재 확인 및 생성
     */
    private void ensureBucketExists() {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder()
                            .bucket(minioProperties.getBucketName())
                            .build()
            );
            
            if (!exists) {
                log.info("MinIO 버킷 생성 - 버킷명: {}", minioProperties.getBucketName());
                minioClient.makeBucket(
                        MakeBucketArgs.builder()
                                .bucket(minioProperties.getBucketName())
                                .build()
                );
                log.info("MinIO 버킷 생성 완료");
            } else {
                log.debug("MinIO 버킷 이미 존재 - 버킷명: {}", minioProperties.getBucketName());
            }
            
        } catch (Exception e) {
            log.error("MinIO 버킷 확인/생성 실패", e);
            throw new FileUploadException(FileUploadException.ErrorType.MINIO_CONNECTION_FAILED, e);
        }
    }
    
    /**
     * 파일 크기 형식화
     */
    private String formatFileSize(long sizeBytes) {
        if (sizeBytes == 0) return "0 B";
        
        double size = sizeBytes;
        String[] units = {"B", "KB", "MB", "GB"};
        int unitIndex = 0;
        
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        
        return String.format("%.1f %s", size, units[unitIndex]);
    }
}