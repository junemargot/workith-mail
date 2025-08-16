package com.workith.mail.domain.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * 필터 조건 그룹 멤버 엔티티
 */
@Entity
@Table(name = "filter_condition_group_members", 
       uniqueConstraints = @UniqueConstraint(columnNames = {"group_id", "condition_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FilterConditionGroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private FilterConditionGroup group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "condition_id", nullable = false)
    private FilterCondition condition;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Builder
    public FilterConditionGroupMember(FilterConditionGroup group, FilterCondition condition, 
                                     Integer sortOrder) {
        this.group = group;
        this.condition = condition;
        this.sortOrder = sortOrder != null ? sortOrder : 0;
    }

    // 정렬 순서 업데이트
    public void updateSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}