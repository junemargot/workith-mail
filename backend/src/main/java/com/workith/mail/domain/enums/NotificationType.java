package com.workith.mail.domain.enums;

public enum NotificationType {
    NEW_MESSAGE("새 메일"),
    MESSAGE_READ("메일 읽음"),
    MESSAGE_MOVED("메일 이동"),
    MESSAGE_DELETED("메일 삭제"),
    FILTER_EXECUTED("필터 실행"),
    SYSTEM_ALERT("시스템 알림");

    private final String description;

    NotificationType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}