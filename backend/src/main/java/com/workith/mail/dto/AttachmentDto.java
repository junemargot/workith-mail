package com.workith.mail.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 첨부파일 데이터 전송 객체 (DTO)
 * Phase 1 MVP용 MinIO 파일 업로드 서비스
 * 
 * 클라이언트와 서버 간 첨부파일 정보를 전송하기 위한 DTO
 * MinIO 저장소 관련 정보와 메타데이터를 포함
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
public class AttachmentDto {

    /**
     * 첨부파일 업로드 요청 DTO
     * 클라이언트에서 파일 업로드 시 전송하는 데이터
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UploadRequest {
        
        /**
         * 연결할 메시지 ID (선택사항)
         * 메시지 작성 중일 때는 null일 수 있음
         */
        private UUID messageId;
        
        /**
         * 원본 파일명
         * 사용자가 업로드한 실제 파일명
         */
        private String originalFilename;
        
        /**
         * 파일 콘텐츠 타입
         * MIME 타입 (예: image/jpeg, application/pdf)
         */
        private String contentType;
        
        /**
         * 파일 크기 (바이트 단위)
         * Phase 1에서는 10MB 제한
         */
        private Integer sizeBytes;
        
        /**
         * 인라인 표시 여부
         * 이메일 본문에 직접 표시할지 여부
         */
        @Builder.Default
        private Boolean isInline = false;
        
        /**
         * 콘텐츠 ID (인라인 이미지용)
         * HTML 이메일에서 참조할 때 사용
         */
        private String contentId;
        
        /**
         * Phase 1 파일 크기 제한 검증
         * 
         * @return 파일이 Phase 1 제한을 준수하는지 여부
         */
        public boolean isValidSize() {
            final long PHASE1_MAX_SIZE = 10 * 1024 * 1024; // 10MB
            return sizeBytes != null && sizeBytes > 0 && sizeBytes <= PHASE1_MAX_SIZE;
        }
        
        /**
         * 필수 필드 검증
         * 
         * @return 필수 필드가 모두 존재하는지 여부
         */
        public boolean isValid() {
            return originalFilename != null && !originalFilename.trim().isEmpty() &&
                   contentType != null && !contentType.trim().isEmpty() &&
                   isValidSize();
        }
    }

    /**
     * 첨부파일 업로드 응답 DTO
     * 파일 업로드 완료 후 클라이언트에게 반환하는 데이터
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UploadResponse {
        
        /**
         * 첨부파일 ID
         * 데이터베이스에 저장된 첨부파일의 고유 식별자
         */
        private UUID id;
        
        /**
         * 원본 파일명
         * 사용자가 업로드한 실제 파일명
         */
        private String originalFilename;
        
        /**
         * 파일 콘텐츠 타입
         */
        private String contentType;
        
        /**
         * 파일 크기 (바이트 단위)
         */
        private Integer sizeBytes;
        
        /**
         * 형식화된 파일 크기 (예: "1.5 MB")
         */
        private String formattedSize;
        
        /**
         * MinIO 버킷 이름
         */
        private String bucketName;
        
        /**
         * MinIO 객체 이름 (내부 식별자)
         */
        private String objectName;
        
        /**
         * 다운로드 URL
         * Pre-signed URL 또는 다운로드 엔드포인트
         */
        private String downloadUrl;
        
        /**
         * 파일 무결성 검증 정보 (ETag)
         */
        private String etag;
        
        /**
         * 업로드 완료 시간
         */
        private LocalDateTime createdAt;
        
        /**
         * 인라인 표시 여부
         */
        private Boolean isInline;
        
        /**
         * 콘텐츠 ID (인라인 이미지용)
         */
        private String contentId;
    }

    /**
     * 첨부파일 정보 DTO
     * 첨부파일 목록 조회 시 사용하는 간소화된 데이터
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Info {
        
        /**
         * 첨부파일 ID
         */
        private UUID id;
        
        /**
         * 표시용 파일명
         * 원본 파일명 또는 안전한 파일명
         */
        private String displayName;
        
        /**
         * 파일 콘텐츠 타입
         */
        private String contentType;
        
        /**
         * 형식화된 파일 크기
         */
        private String formattedSize;
        
        /**
         * 다운로드 URL
         */
        private String downloadUrl;
        
        /**
         * 파일 타입 분류
         * image, document, pdf 등
         */
        private String fileType;
        
        /**
         * 생성일시
         */
        private LocalDateTime createdAt;
        
        /**
         * 인라인 표시 여부
         */
        private Boolean isInline;
    }

    /**
     * Pre-signed URL 요청 DTO
     * 임시 다운로드 URL 생성 요청
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PreSignedUrlRequest {
        
        /**
         * 첨부파일 ID
         */
        private UUID attachmentId;
        
        /**
         * URL 만료 시간 (초 단위)
         * 기본값: 3600 (1시간)
         */
        @Builder.Default
        private Integer expirySeconds = 3600;
        
        /**
         * 다운로드 파일명 지정 (선택사항)
         * Content-Disposition 헤더에 사용
         */
        private String downloadFilename;
    }

    /**
     * Pre-signed URL 응답 DTO
     * 임시 다운로드 URL 생성 결과
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class PreSignedUrlResponse {
        
        /**
         * Pre-signed URL
         * 임시 접근 가능한 다운로드 URL
         */
        private String url;
        
        /**
         * URL 만료 시간
         */
        private LocalDateTime expiryTime;
        
        /**
         * 파일 정보
         */
        private Info fileInfo;
    }

    /**
     * 파일 삭제 요청 DTO
     * Phase 1에서는 기본적인 삭제만 지원
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DeleteRequest {
        
        /**
         * 삭제할 첨부파일 ID
         */
        private UUID attachmentId;
        
        /**
         * 강제 삭제 여부
         * true일 경우 메시지에 연결되어 있어도 삭제
         */
        @Builder.Default
        private Boolean forceDelete = false;
    }

    /**
     * 저장소 사용량 정보 DTO
     * 사용자별 파일 저장소 사용 현황
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class StorageUsage {
        
        /**
         * 사용자 ID
         */
        private UUID userId;
        
        /**
         * 총 파일 개수
         */
        private Long totalFiles;
        
        /**
         * 총 사용 용량 (바이트)
         */
        private Long totalSizeBytes;
        
        /**
         * 형식화된 총 사용 용량 (예: "150.5 MB")
         */
        private String formattedTotalSize;
        
        /**
         * Phase 1 제한 용량 대비 사용률 (%)
         * Phase 1에서는 사용자당 1GB 제한 가정
         */
        private Double usagePercentage;
        
        /**
         * 마지막 업데이트 시간
         */
        private LocalDateTime lastUpdated;
    }
}