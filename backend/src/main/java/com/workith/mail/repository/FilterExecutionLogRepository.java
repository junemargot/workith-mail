package com.workith.mail.repository;

import com.workith.mail.domain.entity.FilterExecutionLog;
import com.workith.mail.domain.entity.MailFilter;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 필터 실행 로그 Repository
 */
@Repository
public interface FilterExecutionLogRepository extends JpaRepository<FilterExecutionLog, UUID> {

    /**
     * 필터별 실행 로그 조회 (최신순)
     */
    Page<FilterExecutionLog> findByFilterOrderByExecutedAtDesc(MailFilter filter, Pageable pageable);

    /**
     * 메시지별 실행 로그 조회
     */
    List<FilterExecutionLog> findByMessageOrderByExecutedAtDesc(Message message);

    /**
     * 사용자별 필터 실행 로그 조회
     */
    @Query("SELECT fel FROM FilterExecutionLog fel WHERE fel.filter.user = :user ORDER BY fel.executedAt DESC")
    Page<FilterExecutionLog> findByUserOrderByExecutedAtDesc(@Param("user") User user, Pageable pageable);

    /**
     * 기간별 실행 로그 조회
     */
    @Query("SELECT fel FROM FilterExecutionLog fel WHERE fel.executedAt BETWEEN :startDate AND :endDate ORDER BY fel.executedAt DESC")
    List<FilterExecutionLog> findByExecutedAtBetween(@Param("startDate") LocalDateTime startDate, 
                                                     @Param("endDate") LocalDateTime endDate);

    /**
     * 필터별 실행 횟수
     */
    long countByFilter(MailFilter filter);

    /**
     * 필터별 기간 실행 횟수
     */
    @Query("SELECT COUNT(fel) FROM FilterExecutionLog fel WHERE fel.filter = :filter AND fel.executedAt >= :since")
    long countByFilterSince(@Param("filter") MailFilter filter, @Param("since") LocalDateTime since);

    /**
     * 평균 실행 시간 조회
     */
    @Query("SELECT AVG(fel.executionTimeMs) FROM FilterExecutionLog fel WHERE fel.filter = :filter")
    Double getAverageExecutionTime(@Param("filter") MailFilter filter);

    /**
     * 최근 실행 로그 조회
     */
    @Query("SELECT fel FROM FilterExecutionLog fel WHERE fel.filter.user = :user ORDER BY fel.executedAt DESC")
    List<FilterExecutionLog> findRecentByUser(@Param("user") User user, Pageable pageable);

    /**
     * 실행 시간이 긴 로그 조회 (성능 모니터링)
     */
    @Query("SELECT fel FROM FilterExecutionLog fel WHERE fel.executionTimeMs > :threshold ORDER BY fel.executionTimeMs DESC")
    List<FilterExecutionLog> findSlowExecutions(@Param("threshold") Integer threshold, Pageable pageable);

    /**
     * 오래된 로그 삭제용 조회
     */
    @Query("SELECT fel.id FROM FilterExecutionLog fel WHERE fel.executedAt < :cutoffDate")
    List<UUID> findIdsOlderThan(@Param("cutoffDate") LocalDateTime cutoffDate);

    /**
     * 필터 실행 통계
     */
    @Query("""
        SELECT 
            f.name as filterName,
            COUNT(fel) as executionCount,
            AVG(fel.executionTimeMs) as avgExecutionTime,
            MAX(fel.executedAt) as lastExecuted
        FROM FilterExecutionLog fel 
        JOIN fel.filter f 
        WHERE f.user = :user 
        AND fel.executedAt >= :since
        GROUP BY f.id, f.name
        ORDER BY executionCount DESC
        """)
    List<Object[]> getFilterExecutionStats(@Param("user") User user, @Param("since") LocalDateTime since);
}