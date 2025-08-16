package com.workith.mail.domain.enums;

/**
 * 필터 액션 유형
 */
public enum FilterActionType {
    MOVE_TO_FOLDER("폴더로 이동"),
    ADD_LABEL("라벨 추가"),
    MARK_READ("읽음으로 표시"),
    MARK_STARRED("별표 표시"),
    DELETE("삭제"),
    FORWARD("전달"),
    AUTO_REPLY("자동 답장"),
    MARK_SPAM("스팸으로 표시"),
    SKIP_INBOX("받은메일함 건너뛰기");

    private final String description;

    FilterActionType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}