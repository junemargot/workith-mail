package com.workith.mail.repository;

import com.workith.mail.domain.entity.TemplateCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TemplateCategoryRepository extends JpaRepository<TemplateCategory, UUID> {

    /**
     * 사용자별 카테고리 목록 조회
     */
    List<TemplateCategory> findByCreatedByOrderByName(UUID createdBy);

    /**
     * 조직별 카테고리 목록 조회
     */
    List<TemplateCategory> findByOrganizationIdOrderByName(UUID organizationId);

    /**
     * 사용자 및 조직 카테고리 목록 조회
     */
    @Query("SELECT tc FROM TemplateCategory tc WHERE tc.createdBy = :userId OR tc.organizationId = :organizationId ORDER BY tc.name")
    List<TemplateCategory> findByUserOrOrganization(@Param("userId") UUID userId, @Param("organizationId") UUID organizationId);

    /**
     * 카테고리명으로 중복 체크
     */
    boolean existsByNameAndCreatedBy(String name, UUID createdBy);

    /**
     * 사용자의 특정 카테고리 조회
     */
    Optional<TemplateCategory> findByIdAndCreatedBy(UUID id, UUID createdBy);
}