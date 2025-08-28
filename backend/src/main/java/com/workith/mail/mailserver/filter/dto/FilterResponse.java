package com.workith.mail.mailserver.filter.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Content Filter 응답 DTO
 * Postfix로 반환되는 필터링 결과
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FilterResponse {
    
    /**
     * 필터 액션 열거형
     */
    public enum FilterAction {
        ACCEPT,      // 메일 승인
        REJECT,      // 메일 거부
        QUARANTINE,  // 격리 (스팸 폴더로 이동)
        DISCARD,     // 조용히 폐기
        DEFER,       // 나중에 재시도
        MODIFY       // 메일 수정 후 전달
    }
    
    /**
     * 필터 액션
     */
    private FilterAction action;
    
    /**
     * 추가할 메일 헤더
     */
    private Map<String, String> headers;
    
    /**
     * 메시지 ID (내부 추적용)
     */
    private Long messageId;
    
    /**
     * 스팸 점수
     */
    private Double spamScore;
    
    /**
     * 거부 사유 (REJECT 액션 시)
     */
    private String rejectReason;
    
    /**
     * 수정된 메시지 내용 (MODIFY 액션 시)
     */
    private byte[] modifiedMessage;
    
    /**
     * 처리 시간 (밀리초)
     */
    private Long processingTime;
    
    /**
     * 추가 메타데이터
     */
    private Map<String, Object> metadata;
}