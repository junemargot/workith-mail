package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.dto.NotificationDto;
import com.workith.mail.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.context.SecurityContextHolder;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * REST API: 알림 목록 조회
     */
    @GetMapping
    public ResponseEntity<ApiResponse<Page<NotificationDto.Response>>> getNotifications(
            @PageableDefault(size = 20) Pageable pageable) {
        
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        OAuth2UserPrincipal principal = (OAuth2UserPrincipal) authentication.getPrincipal();
        String userEmail = principal.getEmail();
        Page<NotificationDto.Response> notifications = notificationService.getNotifications(userEmail, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(notifications));
    }

    /**
     * REST API: 읽지 않은 알림 개수 조회
     */
    @GetMapping("/unread-count")
    public ResponseEntity<ApiResponse<NotificationDto.UnreadCount>> getUnreadCount() {
        
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        OAuth2UserPrincipal principal = (OAuth2UserPrincipal) authentication.getPrincipal();
        String userEmail = principal.getEmail();
        NotificationDto.UnreadCount count = notificationService.getUnreadCount(userEmail);
        
        return ResponseEntity.ok(ApiResponse.success(count));
    }

    /**
     * REST API: 알림 읽음 처리
     */
    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markAsRead(
            @PathVariable UUID notificationId) {
        
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getPrincipal() == null) {
            return ResponseEntity.status(401).body(ApiResponse.error("인증이 필요합니다"));
        }
        
        OAuth2UserPrincipal principal = (OAuth2UserPrincipal) authentication.getPrincipal();
        String userEmail = principal.getEmail();
        notificationService.markAsRead(userEmail, notificationId);
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    /**
     * WebSocket: 연결 확인 메시지
     */
    @MessageMapping("/connect")
    @SendToUser("/queue/notifications")
    public NotificationDto.WebSocketMessage handleConnect(Principal principal) {
        log.info("WebSocket 연결 확인: {}", principal.getName());
        return NotificationDto.WebSocketMessage.systemAlert(
            "연결 완료", 
            "실시간 알림이 활성화되었습니다."
        );
    }

    /**
     * WebSocket: 테스트 알림 전송 (개발용)
     */
    @MessageMapping("/test")
    @SendToUser("/queue/notifications")
    public NotificationDto.WebSocketMessage handleTestNotification(
            Principal principal, 
            @Payload String message) {
        
        log.info("테스트 알림 요청: {} - {}", principal.getName(), message);
        return NotificationDto.WebSocketMessage.systemAlert(
            "테스트 알림", 
            "테스트 메시지: " + message
        );
    }

    /**
     * REST API: 테스트 알림 발송 (개발용)
     */
    @PostMapping("/test")
    @ResponseBody
    public ResponseEntity<ApiResponse<Void>> sendTestNotification(
            Authentication authentication,
            @RequestBody TestNotificationRequest request) {
        
        String userEmail = authentication.getName();
        notificationService.notifySystemAlert(userEmail, request.getTitle(), request.getContent());
        
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    /**
     * 테스트 알림 요청 DTO
     */
    public static class TestNotificationRequest {
        private String title;
        private String content;

        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
    }
}