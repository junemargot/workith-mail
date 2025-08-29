package com.workith.mail.mail.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 이메일 발송 요청 DTO
 * 
 * 이메일 발송에 필요한 모든 정보를 담는 데이터 전송 객체입니다.
 * 다양한 이메일 발송 시나리오를 지원합니다.
 * 
 * @author Workith Mail Team
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailRequest {

    /**
     * 발신자 이메일 주소
     */
    @NotBlank(message = "{email.validation.fromEmailRequired}")
    @Email(message = "{email.validation.invalidEmailFormat}")
    private String fromEmail;

    /**
     * 발신자 이름
     */
    private String fromName;

    /**
     * 수신자 이메일 주소 목록
     */
    @NotEmpty(message = "{email.validation.recipientsRequired}")
    private List<@Email(message = "{email.validation.invalidEmailFormat}") String> toEmails;

    /**
     * 참조(CC) 이메일 주소 목록
     */
    private List<@Email(message = "{email.validation.invalidEmailFormat}") String> ccEmails;

    /**
     * 숨은참조(BCC) 이메일 주소 목록
     */
    private List<@Email(message = "{email.validation.invalidEmailFormat}") String> bccEmails;

    /**
     * 이메일 제목
     */
    @NotBlank(message = "{email.validation.subjectRequired}")
    private String subject;

    /**
     * 텍스트 본문
     */
    private String textBody;

    /**
     * HTML 본문
     */
    private String htmlBody;

    /**
     * 회신 주소
     */
    @Email(message = "{email.validation.invalidEmailFormat}")
    private String replyTo;

    /**
     * 우선순위 (1: 높음, 3: 보통, 5: 낮음)
     */
    @Builder.Default
    private Integer priority = 3;

    /**
     * 첨부파일 정보 목록
     */
    private List<AttachmentInfo> attachments;

    /**
     * 사용자 정의 헤더
     */
    private Map<String, String> customHeaders;

    /**
     * 추적 활성화 여부
     */
    @Builder.Default
    private Boolean trackingEnabled = false;

    /**
     * 읽음 확인 요청 여부
     */
    @Builder.Default
    private Boolean readReceiptRequested = false;

    /**
     * 예약 발송 시간
     */
    private LocalDateTime scheduledSendTime;

    /**
     * 태그 (분류용)
     */
    private List<String> tags;

    /**
     * 메시지 ID (선택사항, 자동 생성됨)
     */
    private String messageId;

    /**
     * 첨부파일 정보 내부 클래스
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AttachmentInfo {
        
        /**
         * 첨부파일 이름
         */
        @NotBlank(message = "{email.validation.attachmentNameRequired}")
        private String filename;

        /**
         * 파일 내용 (Base64 인코딩)
         */
        private String content;

        /**
         * 파일 URL (MinIO 등의 저장소 URL)
         */
        private String url;

        /**
         * MIME 타입
         */
        private String mimeType;

        /**
         * 파일 크기 (바이트)
         */
        private Long size;

        /**
         * 인라인 첨부 여부 (이미지 등)
         */
        @Builder.Default
        private Boolean inline = false;

        /**
         * Content-ID (인라인 첨부용)
         */
        private String contentId;
    }

    /**
     * 편의 메서드: getTo() - 수신자 목록 반환
     */
    public List<String> getTo() {
        return this.toEmails;
    }

    /**
     * 편의 메서드: getFrom() - 발신자 이메일 반환
     */
    public String getFrom() {
        return this.fromEmail;
    }

    /**
     * 편의 메서드: getCc() - 참조 목록 반환
     */
    public List<String> getCc() {
        return this.ccEmails;
    }

    /**
     * 편의 메서드: getBcc() - 숨은참조 목록 반환
     */
    public List<String> getBcc() {
        return this.bccEmails;
    }

    /**
     * 편의 메서드: getBody() - HTML 본문이 있으면 HTML, 없으면 텍스트 본문 반환
     */
    public String getBody() {
        return htmlBody != null ? htmlBody : textBody;
    }

    /**
     * 편의 메서드: isHtml() - HTML 본문이 있는지 확인
     */
    public boolean isHtml() {
        return htmlBody != null && !htmlBody.trim().isEmpty();
    }

    /**
     * 편의 메서드: getPriority() - 우선순위 반환 (기본값 3)
     */
    public Integer getPriority() {
        return priority != null ? priority : 3;
    }

    /**
     * 빌더 패턴 편의 메서드들
     */
    public static class EmailRequestBuilder {
        
        public EmailRequestBuilder from(String email) {
            this.fromEmail = email;
            return this;
        }
        
        public EmailRequestBuilder to(String email) {
            if (this.toEmails == null) {
                this.toEmails = new java.util.ArrayList<>();
            }
            this.toEmails.add(email);
            return this;
        }

        public EmailRequestBuilder cc(String email) {
            if (this.ccEmails == null) {
                this.ccEmails = new java.util.ArrayList<>();
            }
            this.ccEmails.add(email);
            return this;
        }

        public EmailRequestBuilder bcc(String email) {
            if (this.bccEmails == null) {
                this.bccEmails = new java.util.ArrayList<>();
            }
            this.bccEmails.add(email);
            return this;
        }

        public EmailRequestBuilder attachment(AttachmentInfo attachment) {
            if (this.attachments == null) {
                this.attachments = new java.util.ArrayList<>();
            }
            this.attachments.add(attachment);
            return this;
        }

        public EmailRequestBuilder tag(String tag) {
            if (this.tags == null) {
                this.tags = new java.util.ArrayList<>();
            }
            this.tags.add(tag);
            return this;
        }

        public EmailRequestBuilder header(String key, String value) {
            if (this.customHeaders == null) {
                this.customHeaders = new java.util.HashMap<>();
            }
            this.customHeaders.put(key, value);
            return this;
        }
    }
}