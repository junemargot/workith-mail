package com.workith.mail.dto;

import com.workith.mail.domain.entity.Notification;
import com.workith.mail.domain.enums.NotificationType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.UUID;

public class NotificationDto {

    @Getter
    @Builder
    public static class Response {
        private UUID id;
        private NotificationType type;
        private String title;
        private String content;
        private String referenceId;
        private String referenceType;
        private Boolean isRead;
        private LocalDateTime readAt;
        private LocalDateTime createdAt;

        public static Response from(Notification notification) {
            return Response.builder()
                    .id(notification.getId())
                    .type(notification.getType())
                    .title(notification.getTitle())
                    .content(notification.getContent())
                    .referenceId(notification.getReferenceId())
                    .referenceType(notification.getReferenceType())
                    .isRead(notification.getIsRead())
                    .readAt(notification.getReadAt())
                    .createdAt(notification.getCreatedAt())
                    .build();
        }
    }

    @Getter
    @Builder
    public static class WebSocketMessage {
        private String type;
        private String title;
        private String content;
        private Object data;
        private LocalDateTime timestamp;

        public static WebSocketMessage newMessage(String title, String content, Object data) {
            return WebSocketMessage.builder()
                    .type("NEW_MESSAGE")
                    .title(title)
                    .content(content)
                    .data(data)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        public static WebSocketMessage messageStatusUpdate(String title, String content, Object data) {
            return WebSocketMessage.builder()
                    .type("MESSAGE_STATUS_UPDATE")
                    .title(title)
                    .content(content)
                    .data(data)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        public static WebSocketMessage mailboxUpdate(String title, String content, Object data) {
            return WebSocketMessage.builder()
                    .type("MAILBOX_UPDATE")
                    .title(title)
                    .content(content)
                    .data(data)
                    .timestamp(LocalDateTime.now())
                    .build();
        }

        public static WebSocketMessage systemAlert(String title, String content) {
            return WebSocketMessage.builder()
                    .type("SYSTEM_ALERT")
                    .title(title)
                    .content(content)
                    .timestamp(LocalDateTime.now())
                    .build();
        }
    }

    @Getter
    @Builder
    public static class Create {
        private NotificationType type;
        private String title;
        private String content;
        private String referenceId;
        private String referenceType;
    }

    @Getter
    @Builder
    public static class UnreadCount {
        private Long count;

        public static UnreadCount of(Long count) {
            return UnreadCount.builder()
                    .count(count)
                    .build();
        }
    }
}