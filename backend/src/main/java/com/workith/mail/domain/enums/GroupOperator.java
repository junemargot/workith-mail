package com.workith.mail.domain.enums;

/**
 * 필터 조건 그룹 연산자 (AND/OR)
 */
public enum GroupOperator {
    AND("그리고"),
    OR("또는");

    private final String description;

    GroupOperator(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}