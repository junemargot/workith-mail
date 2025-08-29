package com.workith.mail.service;

import com.workith.mail.domain.entity.Notification;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.NotificationType;
import com.workith.mail.dto.NotificationDto;
import com.workith.mail.repository.NotificationRepository;
import com.workith.mail.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 사용자의 알림 목록 조회
     */
    public Page<NotificationDto.Response> getNotifications(String userEmail, Pageable pageable) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        return notificationRepository.findByUserOrderByCreatedAtDesc(user, pageable)
                .map(NotificationDto.Response::from);
    }

    /**
     * 읽지 않은 알림 개수 조회
     */
    public NotificationDto.UnreadCount getUnreadCount(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        Long count = notificationRepository.countUnreadByUser(user);
        return NotificationDto.UnreadCount.of(count);
    }

    /**
     * 알림 읽음 처리
     */
    @Transactional
    public void markAsRead(String userEmail, UUID notificationId) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("알림을 찾을 수 없습니다."));

        if (!notification.getUser().getId().equals(user.getId())) {
            throw new IllegalArgumentException("해당 알림에 대한 권한이 없습니다.");
        }

        notification.markAsRead();
        notificationRepository.save(notification);
    }

    /**
     * 알림 생성 및 WebSocket으로 실시간 전송
     */
    @Transactional
    public void createAndSendNotification(String userEmail, NotificationType type, String title, 
                                        String content, String referenceId, String referenceType) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));

        // 알림 저장
        Notification notification = Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .content(content)
                .referenceId(referenceId)
                .referenceType(referenceType)
                .build();

        notificationRepository.save(notification);

        // WebSocket으로 실시간 전송
        sendWebSocketNotification(userEmail, type, title, content, NotificationDto.Response.from(notification));

        log.info("알림 생성 및 전송 완료: {} - {}", userEmail, title);
    }

    /**
     * WebSocket을 통한 실시간 알림 전송
     */
    public void sendWebSocketNotification(String userEmail, NotificationType type, String title, 
                                        String content, Object data) {
        try {
            NotificationDto.WebSocketMessage message = switch (type) {
                case NEW_MESSAGE -> NotificationDto.WebSocketMessage.newMessage(title, content, data);
                case MESSAGE_READ, MESSAGE_MOVED, MESSAGE_DELETED -> 
                    NotificationDto.WebSocketMessage.messageStatusUpdate(title, content, data);
                case FILTER_EXECUTED -> 
                    NotificationDto.WebSocketMessage.mailboxUpdate(title, content, data);
                case SYSTEM_ALERT -> 
                    NotificationDto.WebSocketMessage.systemAlert(title, content);
            };

            // 사용자별 개인 큐로 메시지 전송
            messagingTemplate.convertAndSendToUser(userEmail, "/queue/notifications", message);
            log.debug("WebSocket 알림 전송: {} - {}", userEmail, title);
        } catch (Exception e) {
            log.error("WebSocket 알림 전송 실패: {} - {}", userEmail, e.getMessage(), e);
        }
    }

    /**
     * 새 메일 알림
     */
    @Transactional
    public void notifyNewMessage(String userEmail, String senderName, String subject, UUID messageId) {
        String title = "새 메일 도착";
        String content = String.format("%s님으로부터 메일이 도착했습니다: %s", senderName, subject);
        
        createAndSendNotification(userEmail, NotificationType.NEW_MESSAGE, title, content, messageId.toString(), "MESSAGE");
    }

    /**
     * 메일 상태 변경 알림
     */
    @Transactional
    public void notifyMessageStatusChange(String userEmail, String action, String subject, UUID messageId) {
        String title = "메일 상태 변경";
        String content = String.format("메일이 %s되었습니다: %s", action, subject);
        
        createAndSendNotification(userEmail, NotificationType.MESSAGE_READ, title, content, messageId.toString(), "MESSAGE");
    }

    /**
     * 필터 실행 알림
     */
    @Transactional
    public void notifyFilterExecution(String userEmail, String filterName, int affectedCount) {
        String title = "필터 실행 완료";
        String content = String.format("필터 '%s'가 실행되어 %d개의 메일이 처리되었습니다", filterName, affectedCount);
        
        createAndSendNotification(userEmail, NotificationType.FILTER_EXECUTED, title, content, null, "FILTER");
    }

    /**
     * 시스템 알림
     */
    @Transactional
    public void notifySystemAlert(String userEmail, String title, String content) {
        createAndSendNotification(userEmail, NotificationType.SYSTEM_ALERT, title, content, null, "SYSTEM");
    }

    /**
     * 메일함 업데이트 알림 (실시간으로만 전송, DB 저장 안함)
     */
    public void notifyMailboxUpdate(String userEmail, String mailboxName, long unreadCount, long totalCount) {
        String title = "메일함 업데이트";
        String content = String.format("%s: 새 메일 %d개, 전체 %d개", mailboxName, unreadCount, totalCount);
        
        final long finalUnreadCount = unreadCount;
        final long finalTotalCount = totalCount;
        
        Object data = new Object() {
            public final String mailbox = mailboxName;
            public final long newCount = finalUnreadCount;
            public final long totalCount = finalTotalCount;
        };

        sendWebSocketNotification(userEmail, NotificationType.MESSAGE_MOVED, title, content, data);
    }
    
    /**
     * 새 메일 알림 (Content Filter에서 사용)
     * @param userId 사용자 ID
     * @param messageId 메시지 ID (문자열 형태의 UUID 또는 빈 문자열)
     */
    @Transactional
    public void sendNewMailNotification(UUID userId, String messageId) {
        try {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
            
            String title = "새 메일 도착";
            String content = "새로운 메일이 도착했습니다.";
            
            // messageId가 비어있지 않으면 UUID로 변환
            UUID msgId = null;
            if (messageId != null && !messageId.isEmpty()) {
                try {
                    msgId = UUID.fromString(messageId);
                } catch (IllegalArgumentException e) {
                    log.warn("Invalid message ID format: {}", messageId);
                }
            }
            
            if (msgId != null) {
                createAndSendNotification(user.getEmail(), NotificationType.NEW_MESSAGE, 
                        title, content, msgId.toString(), "MESSAGE");
            } else {
                // messageId 없이 일반 알림
                createAndSendNotification(user.getEmail(), NotificationType.NEW_MESSAGE, 
                        title, content, null, "MESSAGE");
            }
            
            log.info("새 메일 알림 전송: userId={}, messageId={}", userId, messageId);
        } catch (Exception e) {
            log.error("새 메일 알림 전송 실패: userId={}, error={}", userId, e.getMessage(), e);
        }
    }
}