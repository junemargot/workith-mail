package com.workith.mail.dto;

import com.workith.mail.domain.enums.MessageImportance;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class MessageDto {

    public static class Request {
        @NotBlank
        @Size(max = 998)
        private String subject;

        @NotNull
        private List<String> toAddresses;

        private List<String> ccAddresses;
        private List<String> bccAddresses;

        private String replyTo;

        private String bodyText;
        private String bodyHtml;

        private Integer priority = 3;
        private MessageImportance importance = MessageImportance.NORMAL;

        private List<String> labels;
        
        // 첨부파일 UUID 목록 - MinIO에 업로드된 파일들과 메시지 연결용
        private List<UUID> attachmentIds;

        // Constructors
        public Request() {}

        // Getters and Setters
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }

        public List<String> getToAddresses() { return toAddresses; }
        public void setToAddresses(List<String> toAddresses) { this.toAddresses = toAddresses; }

        public List<String> getCcAddresses() { return ccAddresses; }
        public void setCcAddresses(List<String> ccAddresses) { this.ccAddresses = ccAddresses; }

        public List<String> getBccAddresses() { return bccAddresses; }
        public void setBccAddresses(List<String> bccAddresses) { this.bccAddresses = bccAddresses; }

        public String getReplyTo() { return replyTo; }
        public void setReplyTo(String replyTo) { this.replyTo = replyTo; }

        public String getBodyText() { return bodyText; }
        public void setBodyText(String bodyText) { this.bodyText = bodyText; }

        public String getBodyHtml() { return bodyHtml; }
        public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }

        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }

        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }

        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public List<UUID> getAttachmentIds() { return attachmentIds; }
        public void setAttachmentIds(List<UUID> attachmentIds) { this.attachmentIds = attachmentIds; }
    }

    public static class Response {
        private UUID id;
        private String messageId;
        private UUID threadId;
        private UUID userId;
        private UUID mailboxId;
        private String subject;
        private String fromAddress;
        private String fromName;
        private List<String> toAddresses;
        private List<String> ccAddresses;
        private List<String> bccAddresses;
        private String replyTo;
        private String bodyText;
        private String bodyHtml;
        private Integer priority;
        private MessageImportance importance;
        private List<String> flags;
        private List<String> labels;
        private Long sizeBytes;
        private Boolean hasAttachments;
        private Boolean isRead;
        private Boolean isStarred;
        private Boolean isSpam;
        private LocalDateTime sentAt;
        private LocalDateTime receivedAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        
        // 첨부파일 관련 정보 - Response용
        private List<UUID> attachmentIds;
        private Integer attachmentCount;
        private List<AttachmentDto.Info> attachments;

        // Constructors
        public Response() {}

        // Getters and Setters
        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }

        public String getMessageId() { return messageId; }
        public void setMessageId(String messageId) { this.messageId = messageId; }

        public UUID getThreadId() { return threadId; }
        public void setThreadId(UUID threadId) { this.threadId = threadId; }

        public UUID getUserId() { return userId; }
        public void setUserId(UUID userId) { this.userId = userId; }

        public UUID getMailboxId() { return mailboxId; }
        public void setMailboxId(UUID mailboxId) { this.mailboxId = mailboxId; }

        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }

        public String getFromAddress() { return fromAddress; }
        public void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }

        public String getFromName() { return fromName; }
        public void setFromName(String fromName) { this.fromName = fromName; }

        public List<String> getToAddresses() { return toAddresses; }
        public void setToAddresses(List<String> toAddresses) { this.toAddresses = toAddresses; }

        public List<String> getCcAddresses() { return ccAddresses; }
        public void setCcAddresses(List<String> ccAddresses) { this.ccAddresses = ccAddresses; }

        public List<String> getBccAddresses() { return bccAddresses; }
        public void setBccAddresses(List<String> bccAddresses) { this.bccAddresses = bccAddresses; }

        public String getReplyTo() { return replyTo; }
        public void setReplyTo(String replyTo) { this.replyTo = replyTo; }

        public String getBodyText() { return bodyText; }
        public void setBodyText(String bodyText) { this.bodyText = bodyText; }

        public String getBodyHtml() { return bodyHtml; }
        public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }

        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }

        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }

        public List<String> getFlags() { return flags; }
        public void setFlags(List<String> flags) { this.flags = flags; }

        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }

        public Long getSizeBytes() { return sizeBytes; }
        public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }

        public Boolean getHasAttachments() { return hasAttachments; }
        public void setHasAttachments(Boolean hasAttachments) { this.hasAttachments = hasAttachments; }

        public Boolean getIsRead() { return isRead; }
        public void setIsRead(Boolean isRead) { this.isRead = isRead; }

        public Boolean getIsStarred() { return isStarred; }
        public void setIsStarred(Boolean isStarred) { this.isStarred = isStarred; }

        public Boolean getIsSpam() { return isSpam; }
        public void setIsSpam(Boolean isSpam) { this.isSpam = isSpam; }

        public LocalDateTime getSentAt() { return sentAt; }
        public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

        public LocalDateTime getReceivedAt() { return receivedAt; }
        public void setReceivedAt(LocalDateTime receivedAt) { this.receivedAt = receivedAt; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
        
        public List<UUID> getAttachmentIds() { return attachmentIds; }
        public void setAttachmentIds(List<UUID> attachmentIds) { this.attachmentIds = attachmentIds; }
        
        public Integer getAttachmentCount() { return attachmentCount; }
        public void setAttachmentCount(Integer attachmentCount) { this.attachmentCount = attachmentCount; }
        
        public List<AttachmentDto.Info> getAttachments() { return attachments; }
        public void setAttachments(List<AttachmentDto.Info> attachments) { this.attachments = attachments; }
    }

    public static class SearchRequest {
        private String keyword;
        private LocalDateTime startDate;
        private LocalDateTime endDate;
        private Boolean hasAttachments;
        private Boolean isRead;
        private Boolean isStarred;
        private List<String> labels;
        private MessageImportance importance;

        // Constructors
        public SearchRequest() {}

        // Getters and Setters
        public String getKeyword() { return keyword; }
        public void setKeyword(String keyword) { this.keyword = keyword; }

        public LocalDateTime getStartDate() { return startDate; }
        public void setStartDate(LocalDateTime startDate) { this.startDate = startDate; }

        public LocalDateTime getEndDate() { return endDate; }
        public void setEndDate(LocalDateTime endDate) { this.endDate = endDate; }

        public Boolean getHasAttachments() { return hasAttachments; }
        public void setHasAttachments(Boolean hasAttachments) { this.hasAttachments = hasAttachments; }

        public Boolean getIsRead() { return isRead; }
        public void setIsRead(Boolean isRead) { this.isRead = isRead; }

        public Boolean getIsStarred() { return isStarred; }
        public void setIsStarred(Boolean isStarred) { this.isStarred = isStarred; }

        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }

        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }
    }

    // Reply DTO
    public static class ReplyRequest {
        @NotNull
        private UUID originalMessageId;
        
        @NotBlank
        @Size(max = 998)
        private String subject;
        
        private String bodyText;
        private String bodyHtml;
        
        private Integer priority = 3;
        private MessageImportance importance = MessageImportance.NORMAL;
        
        private List<String> labels;
        
        // 첨부파일 UUID 목록 - 답장 시 첨부파일 추가용
        private List<UUID> attachmentIds;
        
        // Constructors
        public ReplyRequest() {}
        
        // Getters and Setters
        public UUID getOriginalMessageId() { return originalMessageId; }
        public void setOriginalMessageId(UUID originalMessageId) { this.originalMessageId = originalMessageId; }
        
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        
        public String getBodyText() { return bodyText; }
        public void setBodyText(String bodyText) { this.bodyText = bodyText; }
        
        public String getBodyHtml() { return bodyHtml; }
        public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }
        
        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }
        
        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }
        
        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public List<UUID> getAttachmentIds() { return attachmentIds; }
        public void setAttachmentIds(List<UUID> attachmentIds) { this.attachmentIds = attachmentIds; }
    }

    // Forward DTO
    public static class ForwardRequest {
        @NotNull
        private UUID originalMessageId;
        
        @NotNull
        private List<String> toAddresses;
        
        private List<String> ccAddresses;
        private List<String> bccAddresses;
        
        @NotBlank
        @Size(max = 998)
        private String subject;
        
        private String bodyText;
        private String bodyHtml;
        
        private Integer priority = 3;
        private MessageImportance importance = MessageImportance.NORMAL;
        
        private List<String> labels;
        
        // 첨부파일 UUID 목록 - 전달 시 첨부파일 추가용
        private List<UUID> attachmentIds;
        
        // Constructors
        public ForwardRequest() {}
        
        // Getters and Setters
        public UUID getOriginalMessageId() { return originalMessageId; }
        public void setOriginalMessageId(UUID originalMessageId) { this.originalMessageId = originalMessageId; }
        
        public List<String> getToAddresses() { return toAddresses; }
        public void setToAddresses(List<String> toAddresses) { this.toAddresses = toAddresses; }
        
        public List<String> getCcAddresses() { return ccAddresses; }
        public void setCcAddresses(List<String> ccAddresses) { this.ccAddresses = ccAddresses; }
        
        public List<String> getBccAddresses() { return bccAddresses; }
        public void setBccAddresses(List<String> bccAddresses) { this.bccAddresses = bccAddresses; }
        
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        
        public String getBodyText() { return bodyText; }
        public void setBodyText(String bodyText) { this.bodyText = bodyText; }
        
        public String getBodyHtml() { return bodyHtml; }
        public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }
        
        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }
        
        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }
        
        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public List<UUID> getAttachmentIds() { return attachmentIds; }
        public void setAttachmentIds(List<UUID> attachmentIds) { this.attachmentIds = attachmentIds; }
    }

    // Receive DTO (for incoming mail processing)
    public static class ReceiveRequest {
        @NotBlank
        private String messageId;
        
        private UUID threadId;
        
        @NotBlank
        private String toAddress; // 수신자 이메일
        
        @NotBlank
        @Size(max = 998)
        private String subject;
        
        @NotBlank
        private String fromAddress;
        
        private String fromName;
        
        @NotNull
        private List<String> toAddresses;
        
        private List<String> ccAddresses;
        private List<String> bccAddresses;
        
        private String replyTo;
        
        private String bodyText;
        private String bodyHtml;
        
        private Integer priority = 3;
        private MessageImportance importance = MessageImportance.NORMAL;
        
        private List<String> flags;
        private List<String> labels;
        
        private Integer sizeBytes = 0;
        private Boolean hasAttachments = false;
        
        private LocalDateTime sentAt;
        
        // Constructors
        public ReceiveRequest() {}
        
        // Getters and Setters
        public String getMessageId() { return messageId; }
        public void setMessageId(String messageId) { this.messageId = messageId; }
        
        public UUID getThreadId() { return threadId; }
        public void setThreadId(UUID threadId) { this.threadId = threadId; }
        
        public String getToAddress() { return toAddress; }
        public void setToAddress(String toAddress) { this.toAddress = toAddress; }
        
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        
        public String getFromAddress() { return fromAddress; }
        public void setFromAddress(String fromAddress) { this.fromAddress = fromAddress; }
        
        public String getFromName() { return fromName; }
        public void setFromName(String fromName) { this.fromName = fromName; }
        
        public List<String> getToAddresses() { return toAddresses; }
        public void setToAddresses(List<String> toAddresses) { this.toAddresses = toAddresses; }
        
        public List<String> getCcAddresses() { return ccAddresses; }
        public void setCcAddresses(List<String> ccAddresses) { this.ccAddresses = ccAddresses; }
        
        public List<String> getBccAddresses() { return bccAddresses; }
        public void setBccAddresses(List<String> bccAddresses) { this.bccAddresses = bccAddresses; }
        
        public String getReplyTo() { return replyTo; }
        public void setReplyTo(String replyTo) { this.replyTo = replyTo; }
        
        public String getBodyText() { return bodyText; }
        public void setBodyText(String bodyText) { this.bodyText = bodyText; }
        
        public String getBodyHtml() { return bodyHtml; }
        public void setBodyHtml(String bodyHtml) { this.bodyHtml = bodyHtml; }
        
        public Integer getPriority() { return priority; }
        public void setPriority(Integer priority) { this.priority = priority; }
        
        public MessageImportance getImportance() { return importance; }
        public void setImportance(MessageImportance importance) { this.importance = importance; }
        
        public List<String> getFlags() { return flags; }
        public void setFlags(List<String> flags) { this.flags = flags; }
        
        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public Integer getSizeBytes() { return sizeBytes; }
        public void setSizeBytes(Integer sizeBytes) { this.sizeBytes = sizeBytes; }
        
        public Boolean getHasAttachments() { return hasAttachments; }
        public void setHasAttachments(Boolean hasAttachments) { this.hasAttachments = hasAttachments; }
        
        public LocalDateTime getSentAt() { return sentAt; }
        public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }
    }
}