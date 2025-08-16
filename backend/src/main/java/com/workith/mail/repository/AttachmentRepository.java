package com.workith.mail.repository;

import com.workith.mail.domain.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    List<Attachment> findByMessageIdOrderByFilename(UUID messageId);

    @Query("SELECT a FROM Attachment a WHERE a.message.user.id = :userId ORDER BY a.createdAt DESC")
    List<Attachment> findByUserId(@Param("userId") UUID userId);

    @Query("SELECT SUM(a.sizeBytes) FROM Attachment a WHERE a.message.user.id = :userId")
    Long getTotalSizeByUserId(@Param("userId") UUID userId);

    List<Attachment> findByContentTypeStartingWith(String contentTypePrefix);

    boolean existsByMessageIdAndFilename(UUID messageId, String filename);

    @Query("SELECT COUNT(a) FROM Attachment a WHERE a.message.id = :messageId")
    long countByMessageId(@Param("messageId") UUID messageId);
    
    List<Attachment> findByMessageIdOrderByCreatedAtDesc(UUID messageId);
    
    // MinIO 관련 쿼리 메소드들 - Phase 1 MVP
    
    /**
     * 버킷 이름으로 첨부파일 검색
     * Phase 1에서는 단일 버킷 사용하지만 확장성을 위해 제공
     * 
     * @param bucketName 버킷 이름
     * @return 해당 버킷의 첨부파일 목록
     */
    List<Attachment> findByBucketName(String bucketName);
    
    /**
     * 객체 이름으로 첨부파일 검색
     * MinIO 내부 객체 이름을 기준으로 검색
     * 
     * @param objectName MinIO 객체 이름
     * @return 첨부파일 엔티티 (Optional)
     */
    @Query("SELECT a FROM Attachment a WHERE a.objectName = :objectName")
    List<Attachment> findByObjectName(@Param("objectName") String objectName);
    
    /**
     * ETag로 첨부파일 검색
     * 파일 무결성 검증 및 중복 파일 확인용
     * 
     * @param etag MinIO ETag 값
     * @return 해당 ETag를 가진 첨부파일 목록
     */
    List<Attachment> findByEtag(String etag);
    
    /**
     * 사용자별 총 저장소 사용량 계산 (MinIO 기준)
     * Phase 1에서는 간단한 계산, Phase 2에서 확장 예정
     * 
     * @param userId 사용자 ID
     * @return 사용자의 총 파일 크기 (바이트)
     */
    @Query("SELECT COALESCE(SUM(a.sizeBytes), 0) FROM Attachment a WHERE a.message.user.id = :userId")
    Long calculateUserStorageUsage(@Param("userId") UUID userId);
    
    /**
     * Phase 1 크기 제한 초과 파일 검색
     * 10MB를 초과하는 파일 목록 (관리용)
     * 
     * @return 크기 제한을 초과하는 첨부파일 목록
     */
    @Query("SELECT a FROM Attachment a WHERE a.sizeBytes > 10485760 ORDER BY a.sizeBytes DESC")
    List<Attachment> findOversizedFiles();
    
    /**
     * 무결성 정보가 없는 파일 검색
     * checksum과 etag가 모두 없는 파일들 (정리 대상)
     * 
     * @return 무결성 정보가 없는 첨부파일 목록
     */
    @Query("SELECT a FROM Attachment a WHERE (a.checksum IS NULL OR a.checksum = '') AND (a.etag IS NULL OR a.etag = '')")
    List<Attachment> findFilesWithoutIntegrity();
    
    /**
     * 특정 기간 이후 생성된 첨부파일 검색
     * 정리 작업이나 통계 생성 시 사용
     * 
     * @param timestamp 기준 시점
     * @return 해당 시점 이후 생성된 첨부파일 목록
     */
    @Query("SELECT a FROM Attachment a WHERE a.createdAt >= :timestamp ORDER BY a.createdAt DESC")
    List<Attachment> findFilesCreatedAfter(@Param("timestamp") java.time.LocalDateTime timestamp);
}