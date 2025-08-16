package com.workith.mail.domain.enums;

/**
 * 필터 조건 유형
 */
public enum FilterConditionType {
    FROM("발신자"),
    TO("수신자"),
    CC("참조"),
    BCC("숨은참조"),
    SUBJECT("제목"),
    BODY("본문"),
    ATTACHMENT("첨부파일명"),
    SIZE("메일 크기"),
    IMPORTANCE("중요도"),
    HAS_ATTACHMENT("첨부파일 유무");

    private final String description;

    FilterConditionType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}