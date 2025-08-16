package com.workith.mail.domain.enums;

public enum MailboxType {
    INBOX("받은메일함"),
    SENT("보낸메일함"),
    DRAFTS("임시보관함"),
    TRASH("휴지통"),
    CUSTOM("사용자 정의");

    private final String description;

    MailboxType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public boolean isSystemType() {
        return this != CUSTOM;
    }
}