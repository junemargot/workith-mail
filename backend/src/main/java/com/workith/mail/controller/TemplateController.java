package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import com.workith.mail.dto.TemplateDto;
import com.workith.mail.service.TemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
@Tag(name = "Template", description = "메일 템플릿 관리 API")
public class TemplateController {

    private final TemplateService templateService;

    // ========================= 카테고리 관리 =========================

    @GetMapping("/categories")
    @Operation(summary = "템플릿 카테고리 목록 조회", description = "사용자의 템플릿 카테고리 목록을 조회합니다.")
    public ResponseEntity<ApiResponse<List<TemplateDto.CategoryResponse>>> getCategories(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        List<TemplateDto.CategoryResponse> categories = templateService.getCategories(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(categories));
    }

    @PostMapping("/categories")
    @Operation(summary = "템플릿 카테고리 생성", description = "새로운 템플릿 카테고리를 생성합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.CategoryResponse>> createCategory(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Valid @RequestBody TemplateDto.CategoryRequest request) {
        
        TemplateDto.CategoryResponse category = templateService.createCategory(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(category));
    }

    @PutMapping("/categories/{categoryId}")
    @Operation(summary = "템플릿 카테고리 수정", description = "기존 템플릿 카테고리를 수정합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.CategoryResponse>> updateCategory(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "카테고리 ID") @PathVariable UUID categoryId,
            @Valid @RequestBody TemplateDto.CategoryRequest request) {
        
        TemplateDto.CategoryResponse category = templateService.updateCategory(principal.getId(), categoryId, request);
        return ResponseEntity.ok(ApiResponse.success(category));
    }

    @DeleteMapping("/categories/{categoryId}")
    @Operation(summary = "템플릿 카테고리 삭제", description = "템플릿 카테고리를 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "카테고리 ID") @PathVariable UUID categoryId) {
        
        templateService.deleteCategory(principal.getId(), categoryId);
        return ResponseEntity.ok(ApiResponse.success());
    }

    // ========================= 템플릿 관리 =========================

    @GetMapping
    @Operation(summary = "템플릿 목록 조회", description = "사용자가 접근 가능한 템플릿 목록을 페이징하여 조회합니다.")
    public ResponseEntity<ApiResponse<Page<TemplateDto.TemplateResponse>>> getTemplates(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        
        Page<TemplateDto.TemplateResponse> templates = templateService.getTemplates(principal.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success(templates));
    }

    @GetMapping("/categories/{categoryId}/templates")
    @Operation(summary = "카테고리별 템플릿 목록 조회", description = "특정 카테고리에 속한 템플릿 목록을 조회합니다.")
    public ResponseEntity<ApiResponse<List<TemplateDto.TemplateResponse>>> getTemplatesByCategory(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "카테고리 ID") @PathVariable UUID categoryId) {
        
        List<TemplateDto.TemplateResponse> templates = templateService.getTemplatesByCategory(principal.getId(), categoryId);
        return ResponseEntity.ok(ApiResponse.success(templates));
    }

    @GetMapping("/popular")
    @Operation(summary = "인기 템플릿 조회", description = "사용 횟수가 많은 인기 템플릿을 조회합니다.")
    public ResponseEntity<ApiResponse<List<TemplateDto.TemplateResponse>>> getPopularTemplates(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "조회할 템플릿 개수") @RequestParam(defaultValue = "10") int limit) {
        
        List<TemplateDto.TemplateResponse> templates = templateService.getPopularTemplates(principal.getId(), limit);
        return ResponseEntity.ok(ApiResponse.success(templates));
    }

    @GetMapping("/search")
    @Operation(summary = "템플릿 검색", description = "키워드로 템플릿을 검색합니다.")
    public ResponseEntity<ApiResponse<List<TemplateDto.TemplateResponse>>> searchTemplates(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "검색 키워드") @RequestParam String keyword) {
        
        List<TemplateDto.TemplateResponse> templates = templateService.searchTemplates(principal.getId(), keyword);
        return ResponseEntity.ok(ApiResponse.success(templates));
    }

    @GetMapping("/{templateId}")
    @Operation(summary = "템플릿 상세 조회", description = "특정 템플릿의 상세 정보를 조회합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.TemplateResponse>> getTemplate(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "템플릿 ID") @PathVariable UUID templateId) {
        
        TemplateDto.TemplateResponse template = templateService.getTemplate(principal.getId(), templateId);
        return ResponseEntity.ok(ApiResponse.success(template));
    }

    @PostMapping
    @Operation(summary = "템플릿 생성", description = "새로운 메일 템플릿을 생성합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.TemplateResponse>> createTemplate(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Valid @RequestBody TemplateDto.TemplateRequest request) {
        
        TemplateDto.TemplateResponse template = templateService.createTemplate(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(template));
    }

    @PutMapping("/{templateId}")
    @Operation(summary = "템플릿 수정", description = "기존 템플릿을 수정합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.TemplateResponse>> updateTemplate(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "템플릿 ID") @PathVariable UUID templateId,
            @Valid @RequestBody TemplateDto.TemplateRequest request) {
        
        TemplateDto.TemplateResponse template = templateService.updateTemplate(principal.getId(), templateId, request);
        return ResponseEntity.ok(ApiResponse.success(template));
    }

    @DeleteMapping("/{templateId}")
    @Operation(summary = "템플릿 삭제", description = "템플릿을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "템플릿 ID") @PathVariable UUID templateId) {
        
        templateService.deleteTemplate(principal.getId(), templateId);
        return ResponseEntity.ok(ApiResponse.success());
    }

    // ========================= 템플릿 사용 =========================

    @PostMapping("/use")
    @Operation(summary = "템플릿 사용", description = "템플릿을 사용하여 변수를 치환한 메일 내용을 생성합니다.")
    public ResponseEntity<ApiResponse<TemplateDto.TemplateUseResponse>> useTemplate(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Valid @RequestBody TemplateDto.TemplateUseRequest request) {
        
        TemplateDto.TemplateUseResponse result = templateService.useTemplate(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}