package com.workith.mail.domain.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 메일 필터 엔티티
 */
@Entity
@Table(name = "mail_filters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MailFilter extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    @Column(name = "priority", nullable = false)
    private Integer priority = 0;

    @Column(name = "apply_to_existing", nullable = false)
    private Boolean applyToExisting = false;

    @OneToMany(mappedBy = "filter", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FilterCondition> conditions = new ArrayList<>();

    @OneToMany(mappedBy = "filter", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FilterAction> actions = new ArrayList<>();

    @OneToMany(mappedBy = "filter", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FilterConditionGroup> conditionGroups = new ArrayList<>();

    @OneToMany(mappedBy = "filter", cascade = CascadeType.ALL)
    private List<FilterExecutionLog> executionLogs = new ArrayList<>();

    @Builder
    public MailFilter(User user, String name, String description, Boolean isActive, 
                     Integer priority, Boolean applyToExisting) {
        this.user = user;
        this.name = name;
        this.description = description;
        this.isActive = isActive != null ? isActive : true;
        this.priority = priority != null ? priority : 0;
        this.applyToExisting = applyToExisting != null ? applyToExisting : false;
    }

    // 필터 활성화/비활성화
    public void toggleActive() {
        this.isActive = !this.isActive;
    }

    // 우선순위 변경
    public void updatePriority(Integer newPriority) {
        this.priority = newPriority;
    }

    // 필터 정보 업데이트
    public void updateInfo(String name, String description) {
        this.name = name;
        this.description = description;
    }

    // 조건 추가
    public void addCondition(FilterCondition condition) {
        conditions.add(condition);
    }

    // 액션 추가
    public void addAction(FilterAction action) {
        actions.add(action);
    }

    // 조건 그룹 추가
    public void addConditionGroup(FilterConditionGroup group) {
        conditionGroups.add(group);
    }
}