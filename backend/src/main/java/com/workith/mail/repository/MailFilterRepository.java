package com.workith.mail.repository;

import com.workith.mail.domain.entity.MailFilter;
import com.workith.mail.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 메일 필터 Repository
 */
@Repository
public interface MailFilterRepository extends JpaRepository<MailFilter, UUID> {

    /**
     * 사용자별 필터 목록 조회 (우선순위순)
     */
    List<MailFilter> findByUserOrderByPriorityAscCreatedAtAsc(User user);

    /**
     * 사용자별 활성 필터 목록 조회 (우선순위순)
     */
    List<MailFilter> findByUserAndIsActiveTrueOrderByPriorityAscCreatedAtAsc(User user);

    /**
     * 사용자별 필터 목록 조회 (페이징)
     */
    Page<MailFilter> findByUserOrderByPriorityAscCreatedAtAsc(User user, Pageable pageable);

    /**
     * 사용자별 필터 개수
     */
    long countByUser(User user);

    /**
     * 사용자별 활성 필터 개수
     */
    long countByUserAndIsActiveTrue(User user);

    /**
     * 필터명으로 검색
     */
    List<MailFilter> findByUserAndNameContainingIgnoreCaseOrderByPriorityAsc(User user, String name);

    /**
     * 우선순위 범위 조회
     */
    @Query("SELECT f FROM MailFilter f WHERE f.user = :user AND f.priority BETWEEN :minPriority AND :maxPriority ORDER BY f.priority ASC")
    List<MailFilter> findByUserAndPriorityBetween(@Param("user") User user, 
                                                  @Param("minPriority") Integer minPriority, 
                                                  @Param("maxPriority") Integer maxPriority);

    /**
     * 우선순위 업데이트
     */
    @Modifying
    @Query("UPDATE MailFilter f SET f.priority = :newPriority WHERE f.id = :filterId")
    int updatePriority(@Param("filterId") UUID filterId, @Param("newPriority") Integer newPriority);

    /**
     * 우선순위를 한칸씩 밀어내기 (새 필터 삽입시 사용)
     */
    @Modifying
    @Query("UPDATE MailFilter f SET f.priority = f.priority + 1 WHERE f.user = :user AND f.priority >= :startPriority")
    int incrementPriorityFrom(@Param("user") User user, @Param("startPriority") Integer startPriority);

    /**
     * 다음 사용 가능한 우선순위 조회
     */
    @Query("SELECT COALESCE(MAX(f.priority), 0) + 100 FROM MailFilter f WHERE f.user = :user")
    Integer getNextPriority(@Param("user") User user);

    /**
     * 필터 활성화/비활성화 일괄 처리
     */
    @Modifying
    @Query("UPDATE MailFilter f SET f.isActive = :isActive WHERE f.user = :user AND f.id IN :filterIds")
    int updateActiveStatus(@Param("user") User user, 
                          @Param("filterIds") List<UUID> filterIds, 
                          @Param("isActive") Boolean isActive);

    /**
     * 기존 메일에 적용 가능한 필터 조회
     */
    List<MailFilter> findByUserAndIsActiveTrueAndApplyToExistingTrueOrderByPriorityAsc(User user);
}