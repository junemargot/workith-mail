package com.workith.mail.mailserver.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 메일 로그 엔티티
 * 
 * 메일 발송/수신 로그를 관리합니다.
 * PostgreSQL의 mail_logs 테이블과 매핑됩니다.
 */
@Entity
@Table(name = "mail_logs", indexes = {
    @Index(name = "idx_mail_logs_created", columnList = "created_at"),
    @Index(name = "idx_mail_logs_message_id", columnList = "message_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MailLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id")
    private String messageId;

    @Column(name = "from_address")
    private String fromAddress;

    @Column(name = "to_address", columnDefinition = "TEXT")
    private String toAddress;

    @Column(columnDefinition = "TEXT")
    private String subject;

    private String status; // SENT, FAILED, RECEIVED, BOUNCED

    private Integer size;

    @Column(name = "relay_info", columnDefinition = "TEXT")
    private String relayInfo;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    /**
     * 로그 레벨 Enum
     */
    public enum LogLevel {
        TRACE, DEBUG, INFO, WARN, ERROR, FATAL
    }

    /**
     * 메일 상태 Enum
     */
    public enum MailStatus {
        PENDING("대기"),
        SENT("발송"),
        DELIVERED("전달"),
        FAILED("실패"),
        BOUNCED("반송"),
        RECEIVED("수신"),
        PROCESSING("처리중"),
        REJECTED("거부"),
        SUCCESS("성공");

        private final String description;

        MailStatus(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 메일 액션 Enum
     */
    public enum MailAction {
        SEND("발송"),
        RECEIVE("수신"),
        FORWARD("전달"),
        REPLY("답장"),
        DELETE("삭제"),
        BOUNCE("반송"),
        FILTER("필터링"),
        SPAM_CHECK("스팸검사");

        private final String description;

        MailAction(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 빌더 클래스 확장
     */
    public static class MailLogBuilder {
        
        /**
         * timestamp 메서드 - createdAt 설정을 위한 편의 메서드
         */
        public MailLogBuilder timestamp(LocalDateTime timestamp) {
            this.createdAt = timestamp;
            return this;
        }

        /**
         * sender 메서드 - fromAddress 설정을 위한 편의 메서드
         */
        public MailLogBuilder sender(String sender) {
            this.fromAddress = sender;
            return this;
        }

        /**
         * recipient 메서드 - toAddress 설정을 위한 편의 메서드
         */
        public MailLogBuilder recipient(String recipient) {
            this.toAddress = recipient;
            return this;
        }

        /**
         * action 메서드 - 편의 메서드 (현재는 status로 처리)
         */
        public MailLogBuilder action(MailAction action) {
            this.status = action.name();
            return this;
        }

        /**
         * messageSize 메서드 - size 설정을 위한 편의 메서드
         */
        public MailLogBuilder messageSize(Integer messageSize) {
            this.size = messageSize;
            return this;
        }

        /**
         * protocol 메서드 - relayInfo 설정을 위한 편의 메서드
         */
        public MailLogBuilder protocol(String protocol) {
            this.relayInfo = "Protocol: " + protocol;
            return this;
        }

        /**
         * logLevel 메서드 - 편의 메서드 (현재는 사용하지 않음)
         */
        public MailLogBuilder logLevel(LogLevel logLevel) {
            // 현재 MailLog 엔티티에 logLevel 필드가 없으므로 무시
            return this;
        }
    }
}