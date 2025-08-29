package com.workith.mail.domain.entity;

import com.workith.mail.domain.converter.StringListConverter;
import com.workith.mail.domain.enums.MessageImportance;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Message extends BaseEntity {

    @Column(name = "message_id", unique = true, nullable = false, length = 255)
    private String messageId; // RFC 5322 Message-ID

    @Column(name = "thread_id")
    private UUID threadId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
    
    // Content Filter용 임시 필드 (실제로는 User의 ID를 사용)
    @Transient
    private UUID userId;
    
    @Transient
    private Long mailboxId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mailbox_id", nullable = false)
    private Mailbox mailbox;

    @Column(name = "subject", nullable = false, length = 998)
    private String subject;

    @Column(name = "from_address", nullable = false, length = 255)
    private String fromAddress;

    @Column(name = "from_name", length = 255)
    private String fromName;

    @Convert(converter = StringListConverter.class)
    @Column(name = "to_addresses", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private List<String> toAddresses = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(name = "cc_addresses", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> ccAddresses = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(name = "bcc_addresses", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> bccAddresses = new ArrayList<>();

    @Column(name = "reply_to", length = 255)
    private String replyTo;

    @Column(name = "body_text", columnDefinition = "TEXT")
    private String bodyText;

    @Column(name = "body_html", columnDefinition = "TEXT")
    private String bodyHtml;

    @Column(name = "priority")
    @Builder.Default
    private Integer priority = 3; // 1=highest, 5=lowest

    @Enumerated(EnumType.STRING)
    @Column(name = "importance")
    @Builder.Default
    private MessageImportance importance = MessageImportance.NORMAL;

    @Convert(converter = StringListConverter.class)
    @Column(name = "flags", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> flags = new ArrayList<>();

    @Convert(converter = StringListConverter.class)
    @Column(name = "labels", columnDefinition = "TEXT")
    @Builder.Default
    private List<String> labels = new ArrayList<>();

    @Column(name = "size_bytes")
    @Builder.Default
    private Integer sizeBytes = 0;

    @Column(name = "has_attachments", nullable = false)
    @Builder.Default
    private Boolean hasAttachments = false;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private Boolean isRead = false;

    @Column(name = "is_starred", nullable = false)
    @Builder.Default
    private Boolean isStarred = false;

    @Column(name = "is_spam", nullable = false)
    @Builder.Default
    private Boolean isSpam = false;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "received_at")
    private LocalDateTime receivedAt;

    // AWS SES and S3 related fields for incoming emails
    @Column(name = "s3_bucket", length = 255)
    private String s3Bucket;

    @Column(name = "s3_key", length = 500)
    private String s3Key;

    @Column(name = "ses_message_id", length = 255)
    private String sesMessageId;

    @Column(name = "raw_headers", columnDefinition = "TEXT")
    private String rawHeaders;

    @Column(name = "spam_score")
    private Double spamScore;

    @Column(name = "spam_status", length = 50)
    private String spamStatus;

    @Column(name = "dkim_verified")
    @Builder.Default
    private Boolean dkimVerified = false;

    @Column(name = "spf_verified")
    @Builder.Default
    private Boolean spfVerified = false;

    // Relationships
    @OneToMany(mappedBy = "message", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Attachment> attachments = new ArrayList<>();

    // Helper methods
    public void markAsRead() {
        this.isRead = true;
    }

    public void markAsUnread() {
        this.isRead = false;
    }

    public void toggleStar() {
        this.isStarred = !this.isStarred;
    }

    public void addFlag(String flag) {
        if (!this.flags.contains(flag)) {
            this.flags.add(flag);
        }
    }

    public void removeFlag(String flag) {
        this.flags.remove(flag);
    }

    public void addLabel(String label) {
        if (!this.labels.contains(label)) {
            this.labels.add(label);
        }
    }

    public void removeLabel(String label) {
        this.labels.remove(label);
    }

    public boolean hasFlag(String flag) {
        return this.flags.contains(flag);
    }

    public boolean hasLabel(String label) {
        return this.labels.contains(label);
    }

    public String getDisplayFrom() {
        if (fromName != null && !fromName.trim().isEmpty()) {
            return fromName;
        }
        return fromAddress;
    }

    public String getDisplaySubject() {
        if (subject == null || subject.trim().isEmpty()) {
            return "(제목 없음)";
        }
        return subject;
    }

    public String getPreviewText() {
        String text = bodyText != null ? bodyText : bodyHtml;
        if (text == null || text.trim().isEmpty()) {
            return "(내용 없음)";
        }
        
        // HTML 태그 제거 및 줄바꿈 정리
        text = text.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
        
        return text.length() > 100 ? text.substring(0, 100) + "..." : text;
    }

    // Filter-related methods
    public void markAsSpam() {
        this.isSpam = true;
    }

    public void unmarkAsSpam() {
        this.isSpam = false;
    }

    public void moveToMailbox(Mailbox targetMailbox) {
        this.mailbox = targetMailbox;
    }

    public void updateLabels(List<String> newLabels) {
        this.labels = new ArrayList<>(newLabels);
    }

    public void star() {
        this.isStarred = true;
    }

    public void unstar() {
        this.isStarred = false;
    }

    /**
     * 편의 메서드: getToAddress() - 첫 번째 수신자 주소 반환
     */
    public String getToAddress() {
        return toAddresses != null && !toAddresses.isEmpty() ? toAddresses.get(0) : null;
    }

    /**
     * 편의 메서드: getContentType() - 콘텐츠 타입 반환
     */
    public String getContentType() {
        if (bodyHtml != null && !bodyHtml.trim().isEmpty()) {
            return "text/html; charset=UTF-8";
        } else if (bodyText != null && !bodyText.trim().isEmpty()) {
            return "text/plain; charset=UTF-8";
        }
        return "text/plain; charset=UTF-8";
    }

    /**
     * 편의 메서드: getBody() - HTML 본문이 있으면 HTML, 없으면 텍스트 본문 반환
     */
    public String getBody() {
        return bodyHtml != null && !bodyHtml.trim().isEmpty() ? bodyHtml : bodyText;
    }

    /**
     * 편의 메서드: getBodyText() - 텍스트 본문 반환
     */
    public String getBodyText() {
        return bodyText;
    }

    /**
     * 편의 메서드: getBodyHtml() - HTML 본문 반환
     */
    public String getBodyHtml() {
        return bodyHtml;
    }

    /**
     * 편의 메서드: getSender() - 발신자 주소 반환 (fromAddress와 동일)
     */
    public String getSender() {
        return fromAddress;
    }

    /**
     * 편의 메서드: getRecipient() - 첫 번째 수신자 주소 반환 (getToAddress와 동일)
     */
    public String getRecipient() {
        return getToAddress();
    }
}