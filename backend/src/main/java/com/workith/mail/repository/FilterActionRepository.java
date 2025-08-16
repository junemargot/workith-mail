package com.workith.mail.repository;

import com.workith.mail.domain.entity.FilterAction;
import com.workith.mail.domain.entity.MailFilter;
import com.workith.mail.domain.enums.FilterActionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 필터 액션 Repository
 */
@Repository
public interface FilterActionRepository extends JpaRepository<FilterAction, UUID> {

    /**
     * 필터별 액션 목록 조회 (정렬순)
     */
    List<FilterAction> findByFilterOrderBySortOrderAsc(MailFilter filter);

    /**
     * 필터별 액션 개수
     */
    long countByFilter(MailFilter filter);

    /**
     * 특정 액션 타입으로 필터링
     */
    List<FilterAction> findByFilterAndActionType(MailFilter filter, FilterActionType actionType);

    /**
     * 액션 값으로 검색
     */
    @Query("SELECT fa FROM FilterAction fa WHERE fa.filter = :filter AND LOWER(fa.actionValue) LIKE LOWER(CONCAT('%', :value, '%'))")
    List<FilterAction> findByFilterAndActionValueContaining(@Param("filter") MailFilter filter, 
                                                           @Param("value") String value);

    /**
     * 필터에 특정 액션 타입이 있는지 확인
     */
    boolean existsByFilterAndActionType(MailFilter filter, FilterActionType actionType);

    /**
     * 여러 필터의 액션들을 한번에 조회
     */
    @Query("SELECT fa FROM FilterAction fa WHERE fa.filter IN :filters ORDER BY fa.sortOrder ASC")
    List<FilterAction> findByFiltersOrderBySortOrder(@Param("filters") List<MailFilter> filters);

    /**
     * 특정 메일함으로 이동하는 액션들 조회
     */
    @Query("SELECT fa FROM FilterAction fa WHERE fa.actionType = 'MOVE_TO_FOLDER' AND fa.actionValue = :mailboxId")
    List<FilterAction> findMoveToFolderActions(@Param("mailboxId") String mailboxId);

    /**
     * 특정 라벨을 추가하는 액션들 조회
     */
    @Query("SELECT fa FROM FilterAction fa WHERE fa.actionType = 'ADD_LABEL' AND fa.actionValue = :label")
    List<FilterAction> findAddLabelActions(@Param("label") String label);
}