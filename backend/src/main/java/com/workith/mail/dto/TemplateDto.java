package com.workith.mail.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.workith.mail.domain.entity.MailTemplate;
import com.workith.mail.domain.entity.TemplateCategory;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public class TemplateDto {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CategoryRequest {
        private String name;
        private String description;
        private String color;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CategoryResponse {
        private UUID id;
        private String name;
        private String description;
        private String color;
        private UUID createdBy;
        private String creatorName;
        private long templateCount;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updatedAt;

        public static CategoryResponse from(TemplateCategory category) {
            return CategoryResponse.builder()
                    .id(category.getId())
                    .name(category.getName())
                    .description(category.getDescription())
                    .color(category.getColor())
                    .createdBy(category.getCreatedBy())
                    .creatorName(category.getCreator() != null ? category.getCreator().getName() : null)
                    .templateCount(category.getTemplates() != null ? category.getTemplates().size() : 0)
                    .createdAt(category.getCreatedAt())
                    .updatedAt(category.getUpdatedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TemplateRequest {
        private String name;
        private String subject;
        private String content;
        private UUID categoryId;
        private String variables; // JSON 문자열
        private Boolean isShared;
        private Boolean sharedWithOrganization;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TemplateResponse {
        private UUID id;
        private String name;
        private String subject;
        private String content;
        private UUID categoryId;
        private String categoryName;
        private String categoryColor;
        private String variables;
        private Boolean isShared;
        private Boolean sharedWithOrganization;
        private Integer usageCount;
        private UUID createdBy;
        private String creatorName;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime createdAt;
        
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime updatedAt;

        public static TemplateResponse from(MailTemplate template) {
            return TemplateResponse.builder()
                    .id(template.getId())
                    .name(template.getName())
                    .subject(template.getSubject())
                    .content(template.getContent())
                    .categoryId(template.getCategoryId())
                    .categoryName(template.getCategory() != null ? template.getCategory().getName() : null)
                    .categoryColor(template.getCategory() != null ? template.getCategory().getColor() : null)
                    .variables(template.getVariables())
                    .isShared(template.getIsShared())
                    .sharedWithOrganization(template.getSharedWithOrganization())
                    .usageCount(template.getUsageCount())
                    .createdBy(template.getCreatedBy())
                    .creatorName(template.getCreator() != null ? template.getCreator().getName() : null)
                    .createdAt(template.getCreatedAt())
                    .updatedAt(template.getUpdatedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TemplateUseRequest {
        private UUID templateId;
        private Map<String, Object> variableValues; // 변수 값들
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TemplateUseResponse {
        private String subject;
        private String content;
        private UUID templateId;
        private String templateName;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UsageStatistics {
        private UUID templateId;
        private String templateName;
        private Long usageCount;
        private LocalDateTime lastUsed;
    }
}