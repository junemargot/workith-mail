package com.workith.mail.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.workith.mail.common.exception.BusinessException;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.MailTemplate;
import com.workith.mail.domain.entity.TemplateCategory;
import com.workith.mail.domain.entity.TemplateUsageLog;
import com.workith.mail.domain.entity.User;
import com.workith.mail.dto.TemplateDto;
import com.workith.mail.repository.MailTemplateRepository;
import com.workith.mail.repository.TemplateCategoryRepository;
import com.workith.mail.repository.TemplateUsageLogRepository;
import com.workith.mail.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class TemplateService {

    private final TemplateCategoryRepository categoryRepository;
    private final MailTemplateRepository templateRepository;
    private final TemplateUsageLogRepository usageLogRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    // 템플릿 변수 패턴 ({{변수명}})
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{([^}]+)\\}\\}");

    // ========================= 카테고리 관리 =========================

    /**
     * 카테고리 목록 조회
     */
    @Transactional(readOnly = true)
    public List<TemplateDto.CategoryResponse> getCategories(UUID userId) {
        User user = getUserOrThrow(userId);
        List<TemplateCategory> categories;
        
        if (user.getOrganizationId() != null) {
            categories = categoryRepository.findByUserOrOrganization(userId, user.getOrganizationId());
        } else {
            categories = categoryRepository.findByCreatedByOrderByName(userId);
        }
        
        // 각 카테고리의 템플릿 수를 계산
        List<TemplateDto.CategoryResponse> responses = new ArrayList<>();
        for (TemplateCategory category : categories) {
            // 템플릿 수를 직접 카운트
            long templateCount = templateRepository.countByCategoryId(category.getId());
            TemplateDto.CategoryResponse response = TemplateDto.CategoryResponse.from(category);
            response.setTemplateCount((int) templateCount);
            responses.add(response);
        }
        
        return responses;
    }

    /**
     * 카테고리 생성
     */
    @Transactional
    public TemplateDto.CategoryResponse createCategory(UUID userId, TemplateDto.CategoryRequest request) {
        User user = getUserOrThrow(userId);
        
        // 카테고리명 중복 체크
        if (categoryRepository.existsByNameAndCreatedBy(request.getName(), userId)) {
            throw new BusinessException(I18nUtils.getMessage("template.nameExists"));
        }
        
        TemplateCategory category = TemplateCategory.builder()
                .name(request.getName())
                .description(request.getDescription())
                .color(request.getColor())
                .createdBy(userId)
                .organizationId(user.getOrganizationId())
                .build();
        
        category = categoryRepository.save(category);
        return TemplateDto.CategoryResponse.from(category);
    }

    /**
     * 카테고리 수정
     */
    @Transactional
    public TemplateDto.CategoryResponse updateCategory(UUID userId, UUID categoryId, TemplateDto.CategoryRequest request) {
        TemplateCategory category = categoryRepository.findByIdAndCreatedBy(categoryId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.categoryNotFound")));
        
        // 카테고리명 중복 체크 (자신 제외)
        if (!category.getName().equals(request.getName()) && 
            categoryRepository.existsByNameAndCreatedBy(request.getName(), userId)) {
            throw new BusinessException(I18nUtils.getMessage("template.nameExists"));
        }
        
        category.setName(request.getName());
        category.setDescription(request.getDescription());
        category.setColor(request.getColor());
        
        category = categoryRepository.save(category);
        return TemplateDto.CategoryResponse.from(category);
    }

    /**
     * 카테고리 삭제
     */
    @Transactional
    public void deleteCategory(UUID userId, UUID categoryId) {
        TemplateCategory category = categoryRepository.findByIdAndCreatedBy(categoryId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.categoryNotFound")));
        
        // 카테고리에 속한 템플릿들의 카테고리를 null로 설정
        List<MailTemplate> templates = templateRepository.findByCategoryIdAndCreatedByOrderByCreatedAtDesc(categoryId, userId);
        templates.forEach(template -> template.setCategoryId(null));
        templateRepository.saveAll(templates);
        
        categoryRepository.delete(category);
    }

    // ========================= 템플릿 관리 =========================

    /**
     * 템플릿 목록 조회
     */
    public Page<TemplateDto.TemplateResponse> getTemplates(UUID userId, Pageable pageable) {
        User user = getUserOrThrow(userId);
        
        Page<MailTemplate> templates;
        if (user.getOrganizationId() != null) {
            templates = templateRepository.findAccessibleTemplates(userId, user.getOrganizationId(), pageable);
        } else {
            templates = templateRepository.findByCreatedByOrderByCreatedAtDesc(userId, pageable);
        }
        
        return templates.map(TemplateDto.TemplateResponse::from);
    }

    /**
     * 카테고리별 템플릿 목록 조회
     */
    public List<TemplateDto.TemplateResponse> getTemplatesByCategory(UUID userId, UUID categoryId) {
        List<MailTemplate> templates = templateRepository.findByCategoryIdAndCreatedByOrderByCreatedAtDesc(categoryId, userId);
        return templates.stream()
                .map(TemplateDto.TemplateResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 인기 템플릿 조회
     */
    public List<TemplateDto.TemplateResponse> getPopularTemplates(UUID userId, int limit) {
        User user = getUserOrThrow(userId);
        
        List<MailTemplate> templates = templateRepository.findPopularTemplates(
                userId, 
                user.getOrganizationId(), 
                Pageable.ofSize(limit)
        );
        
        return templates.stream()
                .map(TemplateDto.TemplateResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 템플릿 검색
     */
    public List<TemplateDto.TemplateResponse> searchTemplates(UUID userId, String keyword) {
        List<MailTemplate> templates = templateRepository.searchByKeyword(userId, keyword);
        return templates.stream()
                .map(TemplateDto.TemplateResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 템플릿 상세 조회
     */
    public TemplateDto.TemplateResponse getTemplate(UUID userId, UUID templateId) {
        User user = getUserOrThrow(userId);
        
        MailTemplate template;
        if (user.getOrganizationId() != null) {
            template = templateRepository.findAccessibleTemplate(templateId, userId, user.getOrganizationId())
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        } else {
            template = templateRepository.findByIdAndCreatedBy(templateId, userId)
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        }
        
        return TemplateDto.TemplateResponse.from(template);
    }

    /**
     * 템플릿 생성
     */
    @Transactional
    public TemplateDto.TemplateResponse createTemplate(UUID userId, TemplateDto.TemplateRequest request) {
        User user = getUserOrThrow(userId);
        
        // 카테고리 유효성 검사
        if (request.getCategoryId() != null) {
            categoryRepository.findByIdAndCreatedBy(request.getCategoryId(), userId)
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.categoryNotFound")));
        }
        
        // 템플릿에서 변수 추출
        String extractedVariables = extractVariablesFromTemplate(request.getSubject(), request.getContent());
        
        MailTemplate template = MailTemplate.builder()
                .name(request.getName())
                .subject(request.getSubject())
                .content(request.getContent())
                .categoryId(request.getCategoryId())
                .variables(request.getVariables() != null ? request.getVariables() : extractedVariables)
                .isShared(request.getIsShared() != null ? request.getIsShared() : false)
                .sharedWithOrganization(request.getSharedWithOrganization() != null ? request.getSharedWithOrganization() : false)
                .createdBy(userId)
                .organizationId(user.getOrganizationId())
                .build();
        
        template = templateRepository.save(template);
        
        // 카테고리 정보를 로드하여 반환
        if (template.getCategoryId() != null) {
            TemplateCategory category = categoryRepository.findById(template.getCategoryId()).orElse(null);
            template.setCategory(category);
        }
        
        return TemplateDto.TemplateResponse.from(template);
    }

    /**
     * 템플릿 수정
     */
    @Transactional
    public TemplateDto.TemplateResponse updateTemplate(UUID userId, UUID templateId, TemplateDto.TemplateRequest request) {
        MailTemplate template = templateRepository.findByIdAndCreatedBy(templateId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        
        // 카테고리 유효성 검사
        if (request.getCategoryId() != null) {
            categoryRepository.findByIdAndCreatedBy(request.getCategoryId(), userId)
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.categoryNotFound")));
        }
        
        // 템플릿에서 변수 추출
        String extractedVariables = extractVariablesFromTemplate(request.getSubject(), request.getContent());
        
        template.setName(request.getName());
        template.setSubject(request.getSubject());
        template.setContent(request.getContent());
        template.setCategoryId(request.getCategoryId());
        template.setVariables(request.getVariables() != null ? request.getVariables() : extractedVariables);
        template.setIsShared(request.getIsShared() != null ? request.getIsShared() : template.getIsShared());
        template.setSharedWithOrganization(request.getSharedWithOrganization() != null ? request.getSharedWithOrganization() : template.getSharedWithOrganization());
        
        template = templateRepository.save(template);
        
        // 카테고리 정보를 다시 로드하여 반환
        if (template.getCategoryId() != null) {
            TemplateCategory category = categoryRepository.findById(template.getCategoryId()).orElse(null);
            template.setCategory(category);
        }
        
        return TemplateDto.TemplateResponse.from(template);
    }

    /**
     * 템플릿 삭제
     */
    @Transactional
    public void deleteTemplate(UUID userId, UUID templateId) {
        MailTemplate template = templateRepository.findByIdAndCreatedBy(templateId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        
        templateRepository.delete(template);
    }

    // ========================= 템플릿 사용 =========================

    /**
     * 템플릿 사용 (변수 치환)
     */
    @Transactional
    public TemplateDto.TemplateUseResponse useTemplate(UUID userId, TemplateDto.TemplateUseRequest request) {
        User user = getUserOrThrow(userId);
        
        MailTemplate template;
        if (user.getOrganizationId() != null) {
            template = templateRepository.findAccessibleTemplate(request.getTemplateId(), userId, user.getOrganizationId())
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        } else {
            template = templateRepository.findByIdAndCreatedBy(request.getTemplateId(), userId)
                    .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.notFound")));
        }
        
        // 변수 치환
        String processedSubject = replaceVariables(template.getSubject(), request.getVariableValues());
        String processedContent = replaceVariables(template.getContent(), request.getVariableValues());
        
        // 사용 로그 기록
        try {
            String variablesJson = objectMapper.writeValueAsString(request.getVariableValues());
            TemplateUsageLog usageLog = TemplateUsageLog.builder()
                    .templateId(template.getId())
                    .userId(userId)
                    .variablesUsed(variablesJson)
                    .usedAt(LocalDateTime.now())
                    .build();
            usageLogRepository.save(usageLog);
        } catch (JsonProcessingException e) {
            log.warn(I18nUtils.getMessage("template.serializationFailed"), e);
        }
        
        // 사용 횟수 증가
        template.incrementUsageCount();
        templateRepository.save(template);
        
        return TemplateDto.TemplateUseResponse.builder()
                .subject(processedSubject)
                .content(processedContent)
                .templateId(template.getId())
                .templateName(template.getName())
                .build();
    }

    // ========================= 유틸리티 메서드 =========================

    /**
     * 템플릿에서 변수 추출
     */
    private String extractVariablesFromTemplate(String subject, String content) {
        try {
            Map<String, String> variables = new java.util.HashMap<>();
            
            // 제목에서 변수 추출
            if (subject != null) {
                Matcher matcher = VARIABLE_PATTERN.matcher(subject);
                while (matcher.find()) {
                    String variableName = matcher.group(1);
                    variables.put(variableName, "string");
                }
            }
            
            // 본문에서 변수 추출
            if (content != null) {
                Matcher matcher = VARIABLE_PATTERN.matcher(content);
                while (matcher.find()) {
                    String variableName = matcher.group(1);
                    variables.put(variableName, "string");
                }
            }
            
            return objectMapper.writeValueAsString(variables);
        } catch (JsonProcessingException e) {
            log.error(I18nUtils.getMessage("template.extractionFailed"), e);
            return "{}";
        }
    }

    /**
     * 템플릿 변수 치환
     */
    private String replaceVariables(String template, Map<String, Object> variables) {
        if (template == null || variables == null) {
            return template;
        }
        
        String result = template;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue().toString() : "";
            result = result.replace(placeholder, value);
        }
        
        return result;
    }

    /**
     * 사용자 조회
     */
    private User getUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("template.userNotFound")));
    }
}