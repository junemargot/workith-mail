package com.workith.mail.repository;

import com.workith.mail.domain.entity.MailTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MailTemplateRepository extends JpaRepository<MailTemplate, UUID> {

    /**
     * 사용자별 템플릿 목록 조회 (페이징)
     */
    Page<MailTemplate> findByCreatedByOrderByCreatedAtDesc(UUID createdBy, Pageable pageable);

    /**
     * 카테고리별 템플릿 목록 조회
     */
    List<MailTemplate> findByCategoryIdAndCreatedByOrderByCreatedAtDesc(UUID categoryId, UUID createdBy);

    /**
     * 공유된 템플릿 목록 조회
     */
    @Query("SELECT mt FROM MailTemplate mt WHERE " +
           "(mt.createdBy = :userId) OR " +
           "(mt.isShared = true AND (mt.sharedWithOrganization = false OR mt.organizationId = :organizationId)) " +
           "ORDER BY mt.createdAt DESC")
    Page<MailTemplate> findAccessibleTemplates(@Param("userId") UUID userId, 
                                              @Param("organizationId") UUID organizationId, 
                                              Pageable pageable);

    /**
     * 템플릿명으로 검색
     */
    @Query("SELECT mt FROM MailTemplate mt WHERE " +
           "mt.createdBy = :userId AND " +
           "(LOWER(mt.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(mt.subject) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY mt.createdAt DESC")
    List<MailTemplate> searchByKeyword(@Param("userId") UUID userId, @Param("keyword") String keyword);

    /**
     * 인기 템플릿 조회 (사용 횟수 기준)
     */
    @Query("SELECT mt FROM MailTemplate mt WHERE " +
           "(mt.createdBy = :userId OR (mt.isShared = true AND (mt.sharedWithOrganization = false OR mt.organizationId = :organizationId))) " +
           "ORDER BY mt.usageCount DESC")
    List<MailTemplate> findPopularTemplates(@Param("userId") UUID userId, 
                                           @Param("organizationId") UUID organizationId, 
                                           Pageable pageable);

    /**
     * 사용자의 특정 템플릿 조회
     */
    Optional<MailTemplate> findByIdAndCreatedBy(UUID id, UUID createdBy);

    /**
     * 사용자가 접근 가능한 특정 템플릿 조회
     */
    @Query("SELECT mt FROM MailTemplate mt WHERE " +
           "mt.id = :templateId AND " +
           "(mt.createdBy = :userId OR " +
           "(mt.isShared = true AND (mt.sharedWithOrganization = false OR mt.organizationId = :organizationId)))")
    Optional<MailTemplate> findAccessibleTemplate(@Param("templateId") UUID templateId, 
                                                  @Param("userId") UUID userId, 
                                                  @Param("organizationId") UUID organizationId);

    /**
     * 조직 공유 템플릿 목록 조회
     */
    List<MailTemplate> findBySharedWithOrganizationTrueAndOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    
    /**
     * 카테고리별 템플릿 개수 조회
     */
    long countByCategoryId(UUID categoryId);
}