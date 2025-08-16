package com.workith.mail.common.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.UserRole;
import com.workith.mail.domain.enums.UserStatus;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

@Getter
public class OAuth2UserPrincipal implements OAuth2User, UserDetails {

    private final UUID userId;
    private final String email;
    private final String name;
    private final String profileImageUrl;
    private final UserRole role;
    private final UserStatus status;
    
    @JsonIgnore
    private final Map<String, Object> attributes;
    
    public OAuth2UserPrincipal(User user, Map<String, Object> attributes) {
        this.userId = user.getId();
        this.email = user.getEmail();
        this.name = user.getName();
        this.profileImageUrl = user.getProfileImageUrl();
        this.role = user.getRole();
        this.status = user.getStatus();
        this.attributes = attributes;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return Collections.singletonList(
            new SimpleGrantedAuthority("ROLE_" + role.name())
        );
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getPassword() {
        return null; // OAuth2 사용자는 비밀번호가 없음
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return status == UserStatus.ACTIVE;
    }

    // 편의 메서드들
    public UUID getId() {
        return userId;
    }
    
    public UUID getUserId() {
        return userId;
    }
    
    public String getDisplayName() {
        return name;
    }

    public String getPicture() {
        return profileImageUrl;
    }
    
    @Override
    public String toString() {
        return "OAuth2UserPrincipal{" +
                "userId=" + userId +
                ", email='" + email + '\'' +
                ", name='" + name + '\'' +
                ", role=" + role +
                ", status=" + status +
                '}';
    }
}