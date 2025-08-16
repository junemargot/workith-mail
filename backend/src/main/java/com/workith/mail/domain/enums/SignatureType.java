package com.workith.mail.domain.enums;

/**
 * 서명 타입 열거형
 */
public enum SignatureType {
    PERSONAL("개인"),
    BUSINESS("비즈니스");

    private final String description;

    SignatureType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}