package com.workith.mail.repository;

import com.workith.mail.domain.entity.FilterCondition;
import com.workith.mail.domain.entity.MailFilter;
import com.workith.mail.domain.enums.FilterConditionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * 필터 조건 Repository
 */
@Repository
public interface FilterConditionRepository extends JpaRepository<FilterCondition, UUID> {

    /**
     * 필터별 조건 목록 조회
     */
    List<FilterCondition> findByFilter(MailFilter filter);

    /**
     * 필터별 조건 개수
     */
    long countByFilter(MailFilter filter);

    /**
     * 특정 조건 타입으로 필터링
     */
    List<FilterCondition> findByFilterAndConditionType(MailFilter filter, FilterConditionType conditionType);

    /**
     * 조건 값으로 검색
     */
    @Query("SELECT fc FROM FilterCondition fc WHERE fc.filter = :filter AND LOWER(fc.value) LIKE LOWER(CONCAT('%', :value, '%'))")
    List<FilterCondition> findByFilterAndValueContaining(@Param("filter") MailFilter filter, 
                                                         @Param("value") String value);

    /**
     * 필터에 특정 조건 타입이 있는지 확인
     */
    boolean existsByFilterAndConditionType(MailFilter filter, FilterConditionType conditionType);

    /**
     * 여러 필터의 조건들을 한번에 조회
     */
    @Query("SELECT fc FROM FilterCondition fc WHERE fc.filter IN :filters")
    List<FilterCondition> findByFilters(@Param("filters") List<MailFilter> filters);
}