package com.workith.mail.mailserver.filter.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 메일 메타데이터 DTO
 * 메일 메시지에서 추출한 메타데이터 정보
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageMetadata {
    
    /**
     * 메시지 ID (Message-ID 헤더)
     */
    private String messageId;
    
    /**
     * 제목
     */
    private String subject;
    
    /**
     * 발신자 이메일
     */
    private String from;
    
    /**
     * 발신자 이름
     */
    private String fromName;
    
    /**
     * 수신자 목록 (TO)
     */
    private List<String> to;
    
    /**
     * 참조 목록 (CC)
     */
    private List<String> cc;
    
    /**
     * 숨은 참조 목록 (BCC)
     */
    private List<String> bcc;
    
    /**
     * 답장 주소 (Reply-To)
     */
    private String replyTo;
    
    /**
     * 발송 일시
     */
    private Date sentDate;
    
    /**
     * 수신 일시
     */
    private Date receivedDate;
    
    /**
     * 메시지 크기 (bytes)
     */
    private Long size;
    
    /**
     * Content-Type
     */
    private String contentType;
    
    /**
     * 메일 본문 (텍스트)
     */
    private String textContent;
    
    /**
     * 메일 본문 (HTML)
     */
    private String htmlContent;
    
    /**
     * 첨부파일 개수
     */
    private Integer attachmentCount;
    
    /**
     * 첨부파일 목록
     */
    private List<AttachmentInfo> attachments;
    
    /**
     * 메일 헤더 전체
     */
    private Map<String, String> headers;
    
    /**
     * SPF 검증 결과
     */
    private String spfResult;
    
    /**
     * DKIM 검증 결과
     */
    private String dkimResult;
    
    /**
     * DMARC 검증 결과
     */
    private String dmarcResult;
    
    /**
     * 발신 IP 주소
     */
    private String senderIp;
    
    /**
     * 중요도 (Priority/Importance 헤더)
     */
    private String priority;
    
    /**
     * 첨부파일 정보 내부 클래스
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttachmentInfo {
        private String fileName;
        private String contentType;
        private Long size;
        private String contentId;
        private boolean inline;
    }
}