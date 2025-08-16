package com.workith.mail.repository;

import com.workith.mail.domain.entity.TemplateUsageLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface TemplateUsageLogRepository extends JpaRepository<TemplateUsageLog, UUID> {

    /**
     * 템플릿별 사용 로그 조회
     */
    Page<TemplateUsageLog> findByTemplateIdOrderByUsedAtDesc(UUID templateId, Pageable pageable);

    /**
     * 사용자별 템플릿 사용 로그 조회
     */
    Page<TemplateUsageLog> findByUserIdOrderByUsedAtDesc(UUID userId, Pageable pageable);

    /**
     * 특정 기간 내 템플릿 사용 통계
     */
    @Query("SELECT tul.templateId, COUNT(tul) as usageCount FROM TemplateUsageLog tul " +
           "WHERE tul.usedAt BETWEEN :startDate AND :endDate " +
           "GROUP BY tul.templateId ORDER BY usageCount DESC")
    List<Object[]> getTemplateUsageStatistics(@Param("startDate") LocalDateTime startDate, 
                                             @Param("endDate") LocalDateTime endDate);

    /**
     * 특정 템플릿의 사용 횟수 조회
     */
    long countByTemplateId(UUID templateId);

    /**
     * 사용자의 템플릿 사용 횟수 조회
     */
    long countByUserId(UUID userId);

    /**
     * 특정 기간 내 사용자별 템플릿 사용 통계
     */
    @Query("SELECT tul.userId, COUNT(tul) as usageCount FROM TemplateUsageLog tul " +
           "WHERE tul.usedAt BETWEEN :startDate AND :endDate " +
           "GROUP BY tul.userId ORDER BY usageCount DESC")
    List<Object[]> getUserTemplateUsageStatistics(@Param("startDate") LocalDateTime startDate, 
                                                 @Param("endDate") LocalDateTime endDate);
}