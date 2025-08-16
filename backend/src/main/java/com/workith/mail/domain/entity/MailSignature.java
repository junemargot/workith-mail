package com.workith.mail.domain.entity;

import com.workith.mail.domain.enums.SignatureType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.GenericGenerator;

import java.util.UUID;

/**
 * 메일 서명 엔티티
 */
@Entity
@Table(name = "mail_signatures")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MailSignature extends BaseEntity {

    @Id
    @GeneratedValue(generator = "uuid2")
    @GenericGenerator(name = "uuid2", strategy = "uuid2")
    @Column(name = "id", updatable = false, nullable = false, columnDefinition = "UUID")
    private UUID id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content; // HTML 형태의 서명 내용

    @Column(name = "plain_text_content", columnDefinition = "TEXT")
    private String plainTextContent; // 플레인 텍스트 형태의 서명 내용

    @Column(name = "is_default", nullable = false)
    @Builder.Default
    private Boolean isDefault = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "signature_type", nullable = false, length = 50)
    @Builder.Default
    private SignatureType signatureType = SignatureType.PERSONAL;

    @Column(name = "include_image", nullable = false)
    @Builder.Default
    private Boolean includeImage = false;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "organization_id")
    private UUID organizationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", insertable = false, updatable = false)
    private User creator;
}