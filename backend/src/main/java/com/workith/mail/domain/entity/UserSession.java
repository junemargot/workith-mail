package com.workith.mail.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_sessions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "refresh_token", unique = true, nullable = false, length = 500)
    private String refreshToken;

    @Column(name = "access_token_id", nullable = false, length = 100)
    private String accessTokenId;

    @Column(name = "client_info", columnDefinition = "TEXT")
    private String clientInfo; // JSON object with browser, IP, etc.

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "last_used_at")
    @Builder.Default
    private LocalDateTime lastUsedAt = LocalDateTime.now();

    // Helper methods
    public boolean isExpired() {
        return LocalDateTime.now().isAfter(expiresAt);
    }

    public void updateLastUsed() {
        this.lastUsedAt = LocalDateTime.now();
    }

    public boolean isValid() {
        return !isExpired();
    }
}