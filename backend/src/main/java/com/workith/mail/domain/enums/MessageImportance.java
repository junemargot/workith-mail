package com.workith.mail.domain.enums;

public enum MessageImportance {
    LOW("낮음"),
    NORMAL("보통"),
    HIGH("높음");

    private final String description;

    MessageImportance(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}