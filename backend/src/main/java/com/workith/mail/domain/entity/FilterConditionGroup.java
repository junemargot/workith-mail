package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.GroupOperator;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 필터 조건 그룹 엔티티 (AND/OR 로직)
 */
@Entity
@Table(name = "filter_condition_groups")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FilterConditionGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "filter_id", nullable = false)
    private MailFilter filter;

    @Enumerated(EnumType.STRING)
    @Column(name = "group_operator", nullable = false, length = 5)
    private GroupOperator groupOperator = GroupOperator.AND;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_group_id")
    private FilterConditionGroup parentGroup;

    @OneToMany(mappedBy = "parentGroup", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FilterConditionGroup> childGroups = new ArrayList<>();

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FilterConditionGroupMember> members = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Builder
    public FilterConditionGroup(MailFilter filter, GroupOperator groupOperator, 
                               FilterConditionGroup parentGroup) {
        this.filter = filter;
        this.groupOperator = groupOperator != null ? groupOperator : GroupOperator.AND;
        this.parentGroup = parentGroup;
        this.createdAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // 그룹 연산자 변경
    public void updateOperator(GroupOperator operator) {
        this.groupOperator = operator;
    }

    // 조건 멤버 추가
    public void addMember(FilterConditionGroupMember member) {
        members.add(member);
    }

    // 자식 그룹 추가
    public void addChildGroup(FilterConditionGroup childGroup) {
        childGroups.add(childGroup);
    }
}