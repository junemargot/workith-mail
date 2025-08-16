package com.workith.mail.dto;

import com.workith.mail.domain.enums.UserRole;
import com.workith.mail.domain.enums.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.UUID;

public class UserDto {

    public static class Request {
        @NotBlank
        @Size(max = 50)
        private String employeeId;

        @NotBlank
        @Email
        @Size(max = 255)
        private String email;

        @NotBlank
        @Size(max = 100)
        private String name;

        private UUID departmentId;

        @Size(max = 100)
        private String position;

        @Size(max = 50)
        private String phone;

        @Size(max = 500)
        private String avatarUrl;

        private UserStatus status = UserStatus.ACTIVE;
        private UserRole role = UserRole.USER;

        // Constructors
        public Request() {}

        // Getters and Setters
        public String getEmployeeId() { return employeeId; }
        public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public UUID getDepartmentId() { return departmentId; }
        public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

        public String getPosition() { return position; }
        public void setPosition(String position) { this.position = position; }

        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }

        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

        public UserStatus getStatus() { return status; }
        public void setStatus(UserStatus status) { this.status = status; }

        public UserRole getRole() { return role; }
        public void setRole(UserRole role) { this.role = role; }
    }

    public static class Response {
        private UUID id;
        private String employeeId;
        private String email;
        private String name;
        private UUID departmentId;
        private String position;
        private String phone;
        private String avatarUrl;
        private UserStatus status;
        private UserRole role;
        private LocalDateTime lastLoginAt;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        // Constructors
        public Response() {}

        public Response(UUID id, String employeeId, String email, String name, 
                       UUID departmentId, String position, String phone, 
                       String avatarUrl, UserStatus status, UserRole role,
                       LocalDateTime lastLoginAt, LocalDateTime createdAt, 
                       LocalDateTime updatedAt) {
            this.id = id;
            this.employeeId = employeeId;
            this.email = email;
            this.name = name;
            this.departmentId = departmentId;
            this.position = position;
            this.phone = phone;
            this.avatarUrl = avatarUrl;
            this.status = status;
            this.role = role;
            this.lastLoginAt = lastLoginAt;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
        }

        // Getters and Setters
        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }

        public String getEmployeeId() { return employeeId; }
        public void setEmployeeId(String employeeId) { this.employeeId = employeeId; }

        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }

        public UUID getDepartmentId() { return departmentId; }
        public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }

        public String getPosition() { return position; }
        public void setPosition(String position) { this.position = position; }

        public String getPhone() { return phone; }
        public void setPhone(String phone) { this.phone = phone; }

        public String getAvatarUrl() { return avatarUrl; }
        public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

        public UserStatus getStatus() { return status; }
        public void setStatus(UserStatus status) { this.status = status; }

        public UserRole getRole() { return role; }
        public void setRole(UserRole role) { this.role = role; }

        public LocalDateTime getLastLoginAt() { return lastLoginAt; }
        public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }

        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }
}