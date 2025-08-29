package com.workith.mail.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "attachments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Attachment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @Column(name = "filename", nullable = false, length = 255)
    private String filename;

    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private Integer sizeBytes;

    @Column(name = "file_path", nullable = false, length = 1000)
    private String filePath;

    @Column(name = "checksum", length = 64)
    private String checksum;
    
    // MinIO 관련 필드들 - Phase 1 MVP
    @Column(name = "bucket_name", nullable = false, length = 100)
    @Builder.Default
    private String bucketName = "mail-files";  // Phase 1에서는 단일 버킷 사용
    
    @Column(name = "object_name", nullable = false, length = 500)
    private String objectName;  // MinIO 내부 객체 이름 (UUID 기반)
    
    @Column(name = "etag", length = 100)
    private String etag;  // MinIO에서 반환하는 ETag (파일 무결성 검증용)

    @Column(name = "is_inline", nullable = false)
    @Builder.Default
    private Boolean isInline = false;

    @Column(name = "content_id", length = 255)
    private String contentId; // For inline images

    // Helper methods
    public String getDisplayName() {
        return originalFilename != null ? originalFilename : filename;
    }

    public String getFormattedSize() {
        if (sizeBytes == null) return "0 B";
        
        double size = sizeBytes.doubleValue();
        String[] units = {"B", "KB", "MB", "GB"};
        int unitIndex = 0;
        
        while (size >= 1024 && unitIndex < units.length - 1) {
            size /= 1024;
            unitIndex++;
        }
        
        return String.format("%.1f %s", size, units[unitIndex]);
    }

    public boolean isImage() {
        return contentType != null && contentType.startsWith("image/");
    }

    public boolean isPdf() {
        return "application/pdf".equals(contentType);
    }

    public boolean isDocument() {
        if (contentType == null) return false;
        
        return contentType.contains("document") ||
               contentType.contains("word") ||
               contentType.contains("excel") ||
               contentType.contains("powerpoint") ||
               contentType.contains("text");
    }
    
    // MinIO 관련 Helper 메소드들 - Phase 1 MVP
    
    /**
     * MinIO 객체 경로 반환
     * 버킷 이름과 객체 이름을 조합한 전체 경로
     * 
     * @return MinIO 내 파일의 전체 경로
     */
    public String getMinioObjectPath() {
        return bucketName + "/" + objectName;
    }
    
    /**
     * Phase 1 파일 크기 제한 확인
     * Phase 1에서는 10MB 제한
     * 
     * @return 파일이 Phase 1 제한을 준수하는지 여부
     */
    public boolean isWithinPhase1SizeLimit() {
        final long PHASE1_MAX_SIZE = 10 * 1024 * 1024; // 10MB
        return sizeBytes != null && sizeBytes <= PHASE1_MAX_SIZE;
    }
    
    /**
     * 편의 메서드: getSize() - 파일 크기 반환 (sizeBytes와 동일)
     */
    public Integer getSize() {
        return sizeBytes;
    }

    /**
     * 파일 무결성 검증 가능 여부 확인
     * checksum 또는 etag가 있으면 무결성 검증 가능
     * 
     * @return 무결성 검증 가능 여부
     */
    public boolean hasIntegrityInfo() {
        return (checksum != null && !checksum.trim().isEmpty()) ||
               (etag != null && !etag.trim().isEmpty());
    }
    
    /**
     * 안전한 파일명 생성
     * 업로드 시 사용할 안전한 파일명 반환
     * 
     * @return 특수문자가 제거된 안전한 파일명
     */
    public String getSafeFilename() {
        if (originalFilename == null) return filename;
        
        // Phase 1에서는 간단한 치환만 수행
        return originalFilename
                .replaceAll("[^a-zA-Z0-9가-힣.-]", "_")  // 한글, 영문, 숫자, 점, 하이픈만 허용
                .replaceAll("_{2,}", "_")                // 연속 언더스코어 제거
                .replaceAll("^_+|_+$", "");             // 시작/끝 언더스코어 제거
    }
}