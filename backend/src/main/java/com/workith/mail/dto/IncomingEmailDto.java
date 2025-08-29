package com.workith.mail.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Lambda에서 전송하는 수신 이메일 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncomingEmailDto {
    
    @NotBlank(message = "Message ID는 필수입니다")
    private String messageId;
    
    @NotBlank(message = "발신자 주소는 필수입니다")
    private String from;
    
    @NotBlank(message = "수신자 주소는 필수입니다")
    private String to;
    
    private String cc;
    
    private String bcc;
    
    @NotBlank(message = "제목은 필수입니다")
    private String subject;
    
    @NotNull(message = "날짜는 필수입니다")
    private String date;
    
    private String inReplyTo;
    
    private String references;
    
    @NotNull(message = "타임스탬프는 필수입니다")
    private String timestamp;
    
    @NotBlank(message = "S3 버킷은 필수입니다")
    private String s3Bucket;
    
    @NotBlank(message = "S3 키는 필수입니다")
    private String s3Key;
    
    private String bodyPlain;
    
    private String bodyHtml;
    
    private List<AttachmentDto> attachments;
    
    @JsonProperty("workithRecipients")
    private List<String> workithRecipients;
    
    /**
     * 첨부파일 DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttachmentDto {
        private String filename;
        private String contentType;
        private Long size;
        private String s3Key;
    }
}