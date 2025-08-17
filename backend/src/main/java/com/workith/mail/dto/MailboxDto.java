package com.workith.mail.dto;

import com.workith.mail.domain.enums.MailboxType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class MailboxDto {

    public static class Request {
        @NotBlank
        @Size(max = 100)
        private String name;

        private MailboxType type = MailboxType.CUSTOM;
        private UUID parentId;
        private Integer sortOrder = 0;

        // Constructors
        public Request() {}

        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public MailboxType getType() { return type; }
        public void setType(MailboxType type) { this.type = type; }

        public UUID getParentId() { return parentId; }
        public void setParentId(UUID parentId) { this.parentId = parentId; }

        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    }

    public static class Response {
        private UUID id;
        private UUID userId;
        private String name;
        private MailboxType type;
        private UUID parentId;
        private Integer totalCount;
        private Integer unreadCount;
        private Integer sortOrder;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<Response> children;

        // Constructors
        public Response() {}

        // Getters and Setters
        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }

        public UUID getUserId() { return userId; }
        public void setUserId(UUID userId) { this.userId = userId; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public MailboxType getType() { return type; }
        public void setType(MailboxType type) { this.type = type; }

        public UUID getParentId() { return parentId; }
        public void setParentId(UUID parentId) { this.parentId = parentId; }

        public Integer getTotalCount() { return totalCount; }
        public void setTotalCount(Integer totalCount) { 
            this.totalCount = totalCount;
        }

        public Integer getUnreadCount() { return unreadCount; }
        public void setUnreadCount(Integer unreadCount) { this.unreadCount = unreadCount; }

        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

        public List<Response> getChildren() { return children; }
        public void setChildren(List<Response> children) { this.children = children; }
    }

    public static class UpdateRequest {
        @Size(max = 100)
        private String name;

        private UUID parentId;
        private Integer sortOrder;

        // Constructors
        public UpdateRequest() {}

        // Getters and Setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public UUID getParentId() { return parentId; }
        public void setParentId(UUID parentId) { this.parentId = parentId; }

        public Integer getSortOrder() { return sortOrder; }
        public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    }
}