package com.workith.mail.mailserver.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 가상 도메인 엔티티
 * 
 * 메일 서버의 가상 도메인을 관리합니다.
 * PostgreSQL의 virtual_domains 테이블과 매핑됩니다.
 */
@Entity
@Table(name = "virtual_domains")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VirtualDomain {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String domain;

    private String description;

    @Column(columnDefinition = "BOOLEAN DEFAULT true")
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "domain", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<VirtualUser> users = new ArrayList<>();

    @OneToMany(mappedBy = "domain", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<VirtualAlias> aliases = new ArrayList<>();
}