package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.FilterActionType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 필터 액션 엔티티
 */
@Entity
@Table(name = "filter_actions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FilterAction {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filter_id", nullable = false)
    private MailFilter filter;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 50)
    private FilterActionType actionType;

    @Column(name = "action_value", length = 1000)
    private String actionValue;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public FilterAction(MailFilter filter, FilterActionType actionType, 
                       String actionValue, Integer sortOrder) {
        this.filter = filter;
        this.actionType = actionType;
        this.actionValue = actionValue;
        this.sortOrder = sortOrder != null ? sortOrder : 0;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // 액션 업데이트
    public void updateAction(FilterActionType actionType, String actionValue) {
        this.actionType = actionType;
        this.actionValue = actionValue;
    }

    // 정렬 순서 업데이트
    public void updateSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}