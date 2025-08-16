package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.UserRole;
import com.workith.mail.domain.enums.UserStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User extends BaseEntity {

    @Column(name = "employee_id", unique = true, nullable = false, length = 50)
    private String employeeId;

    @Column(name = "email", unique = true, nullable = false, length = 255)
    private String email;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Column(name = "position", length = 100)
    private String position;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private UserStatus status = UserStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    @Builder.Default
    private UserRole role = UserRole.USER;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    // Relationships
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Mailbox> mailboxes = new ArrayList<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<Message> messages = new ArrayList<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<UserGroup> userGroups = new ArrayList<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<UserSession> sessions = new ArrayList<>();

    // Helper methods
    public void updateLastLogin() {
        this.lastLoginAt = LocalDateTime.now();
    }

    public void updateLastLoginAt(LocalDateTime dateTime) {
        this.lastLoginAt = dateTime;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public String getDisplayName() {
        return name != null ? name : email;
    }

    public void activate() {
        this.status = UserStatus.ACTIVE;
    }

    public void deactivate() {
        this.status = UserStatus.INACTIVE;
    }

    public void updateProfile(String employeeId, String email, String name, 
                             UUID departmentId, String position, String phone, 
                             String avatarUrl, UserStatus status, UserRole role) {
        this.employeeId = employeeId;
        this.email = email;
        this.name = name;
        if (departmentId != null) {
            // departmentId는 별도로 처리 (Department 엔티티 조회 필요)
        }
        this.position = position;
        this.phone = phone;
        this.avatarUrl = avatarUrl;
        this.status = status;
        this.role = role;
    }

    public UUID getDepartmentId() {
        return department != null ? department.getId() : null;
    }
    
    public UUID getOrganizationId() {
        return department != null ? department.getOrganizationId() : null;
    }
}