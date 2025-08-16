package com.workith.mail.domain.enums;

/**
 * 필터 조건 연산자
 */
public enum FilterOperator {
    EQUALS("같음"),
    NOT_EQUALS("다름"),
    CONTAINS("포함"),
    NOT_CONTAINS("포함하지 않음"),
    STARTS_WITH("시작"),
    ENDS_WITH("끝남"),
    GREATER_THAN("보다 큼"),
    LESS_THAN("보다 작음"),
    EXISTS("존재함");

    private final String description;

    FilterOperator(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}