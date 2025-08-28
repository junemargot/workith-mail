package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.MailboxType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 메일박스 생성 로그 엔티티
 * 중복 생성 문제 추적 및 디버깅용
 */
@Entity
@Table(name = "mailbox_creation_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MailboxCreationLog {
    
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "mailbox_type")
    private MailboxType mailboxType;
    
    @Column(name = "action", length = 50)
    private String action;
    
    @Column(name = "details", columnDefinition = "TEXT")
    private String details;
    
    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    
    // 편의 메서드
    public static MailboxCreationLog createLog(UUID userId, MailboxType type, String action, String details) {
        return MailboxCreationLog.builder()
                .userId(userId)
                .mailboxType(type)
                .action(action)
                .details(details)
                .build();
    }
}