package com.workith.mail.mailserver.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 가상 사용자 엔티티
 * 
 * 메일 서버의 가상 사용자를 관리합니다.
 * PostgreSQL의 virtual_users 테이블과 매핑됩니다.
 */
@Entity
@Table(name = "virtual_users")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VirtualUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id")
    private VirtualDomain domain;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password; // bcrypt 해시

    private String name;

    @Column(columnDefinition = "INTEGER DEFAULT 1024")
    @Builder.Default
    private Integer quota = 1024; // MB 단위

    @Column(columnDefinition = "BOOLEAN DEFAULT true")
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "last_login")
    private LocalDateTime lastLogin;

    // 추가 필드들 (테이블에 없지만 서비스에서 사용)
    @Transient
    @Builder.Default
    private Integer dailySentCount = 0;

    @Transient
    @Builder.Default
    private Integer hourlySentCount = 0;

    @Transient
    @Builder.Default
    private Integer dailySendLimit = 1000;

    @Transient
    @Builder.Default
    private Integer hourlySendLimit = 100;

    /**
     * 로그인 시간 업데이트
     */
    public void updateLastLogin() {
        this.lastLogin = LocalDateTime.now();
    }

    /**
     * 활성 상태 토글
     */
    public void toggleActive() {
        this.active = !this.active;
    }
}