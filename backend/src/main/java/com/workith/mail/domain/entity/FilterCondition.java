package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.FilterConditionType;
import com.workith.mail.domain.enums.FilterOperator;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 필터 조건 엔티티
 */
@Entity
@Table(name = "filter_conditions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FilterCondition {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filter_id", nullable = false)
    private MailFilter filter;

    @Enumerated(EnumType.STRING)
    @Column(name = "condition_type", nullable = false, length = 50)
    private FilterConditionType conditionType;

    @Enumerated(EnumType.STRING)
    @Column(name = "operator", nullable = false, length = 20)
    private FilterOperator operator;

    @Column(name = "value", length = 1000)
    private String value;

    @Column(name = "case_sensitive", nullable = false)
    private Boolean caseSensitive = false;

    @Column(name = "is_regex", nullable = false)
    private Boolean isRegex = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public FilterCondition(MailFilter filter, FilterConditionType conditionType, 
                          FilterOperator operator, String value, Boolean caseSensitive, 
                          Boolean isRegex) {
        this.filter = filter;
        this.conditionType = conditionType;
        this.operator = operator;
        this.value = value;
        this.caseSensitive = caseSensitive != null ? caseSensitive : false;
        this.isRegex = isRegex != null ? isRegex : false;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // 조건 값 업데이트
    public void updateCondition(FilterConditionType conditionType, FilterOperator operator, 
                               String value, Boolean caseSensitive, Boolean isRegex) {
        this.conditionType = conditionType;
        this.operator = operator;
        this.value = value;
        this.caseSensitive = caseSensitive != null ? caseSensitive : false;
        this.isRegex = isRegex != null ? isRegex : false;
    }
}