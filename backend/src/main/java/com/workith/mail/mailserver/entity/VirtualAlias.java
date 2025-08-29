package com.workith.mail.mailserver.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 가상 별칭 엔티티
 * 
 * 이메일 별칭 및 포워딩을 관리합니다.
 * PostgreSQL의 virtual_aliases 테이블과 매핑됩니다.
 */
@Entity
@Table(name = "virtual_aliases",
    uniqueConstraints = @UniqueConstraint(columnNames = {"source", "destination"}))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VirtualAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "domain_id")
    private VirtualDomain domain;

    @Column(nullable = false)
    private String source;

    @Column(nullable = false)
    private String destination;

    @Column(columnDefinition = "BOOLEAN DEFAULT true")
    @Builder.Default
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at")
    private LocalDateTime createdAt;
}