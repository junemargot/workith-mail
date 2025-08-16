package com.workith.mail.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.workith.mail.domain.entity.MailSignature;
import com.workith.mail.domain.enums.SignatureType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

public class SignatureDto {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SignatureRequest {
        private String name;
        private String content;
        private String plainTextContent;
        private Boolean isDefault;
        private SignatureType signatureType;
        private Boolean includeImage;
        private String imageUrl;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SignatureResponse {
        private UUID id;
        private String name;
        private String content;
        private String plainTextContent;
        private Boolean isDefault;
        private SignatureType signatureType;
        private String signatureTypeDescription;
        private Boolean includeImage;
        private String imageUrl;
        private UUID createdBy;
        private String creatorName;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updatedAt;

        public static SignatureResponse from(MailSignature signature) {
            return SignatureResponse.builder()
                    .id(signature.getId())
                    .name(signature.getName())
                    .content(signature.getContent())
                    .plainTextContent(signature.getPlainTextContent())
                    .isDefault(signature.getIsDefault())
                    .signatureType(signature.getSignatureType())
                    .signatureTypeDescription(signature.getSignatureType().getDescription())
                    .includeImage(signature.getIncludeImage())
                    .imageUrl(signature.getImageUrl())
                    .createdBy(signature.getCreatedBy())
                    .creatorName(signature.getCreator() != null ? signature.getCreator().getName() : null)
                    .createdAt(signature.getCreatedAt())
                    .updatedAt(signature.getUpdatedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SetDefaultRequest {
        private UUID signatureId;
    }
}