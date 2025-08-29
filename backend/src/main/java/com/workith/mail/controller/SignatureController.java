package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.enums.SignatureType;
import com.workith.mail.dto.SignatureDto;
import com.workith.mail.service.SignatureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/signatures")
@RequiredArgsConstructor
@Tag(name = "Signature", description = "메일 서명 관리 API")
public class SignatureController {

    private final SignatureService signatureService;

    @GetMapping
    @Operation(summary = "서명 목록 조회", description = "사용자의 모든 서명 목록을 조회합니다.")
    public ResponseEntity<ApiResponse<List<SignatureDto.SignatureResponse>>> getSignatures(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        List<SignatureDto.SignatureResponse> signatures = signatureService.getSignatures(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(signatures));
    }

    @GetMapping("/type/{signatureType}")
    @Operation(summary = "타입별 서명 목록 조회", description = "특정 타입(PERSONAL, BUSINESS)의 서명 목록을 조회합니다.")
    public ResponseEntity<ApiResponse<List<SignatureDto.SignatureResponse>>> getSignaturesByType(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "서명 타입") @PathVariable SignatureType signatureType) {
        
        List<SignatureDto.SignatureResponse> signatures = signatureService.getSignaturesByType(principal.getId(), signatureType);
        return ResponseEntity.ok(ApiResponse.success(signatures));
    }

    @GetMapping("/default")
    @Operation(summary = "기본 서명 조회", description = "사용자의 기본 서명을 조회합니다.")
    public ResponseEntity<ApiResponse<SignatureDto.SignatureResponse>> getDefaultSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        Optional<SignatureDto.SignatureResponse> signature = signatureService.getDefaultSignature(principal.getId());
        if (signature.isPresent()) {
            return ResponseEntity.ok(ApiResponse.success(signature.get()));
        } else {
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("signature.noDefaultSignature"), null));
        }
    }

    @GetMapping("/{signatureId}")
    @Operation(summary = "서명 상세 조회", description = "특정 서명의 상세 정보를 조회합니다.")
    public ResponseEntity<ApiResponse<SignatureDto.SignatureResponse>> getSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "서명 ID") @PathVariable UUID signatureId) {
        
        SignatureDto.SignatureResponse signature = signatureService.getSignature(principal.getId(), signatureId);
        return ResponseEntity.ok(ApiResponse.success(signature));
    }

    @PostMapping
    @Operation(summary = "서명 생성", description = "새로운 메일 서명을 생성합니다.")
    public ResponseEntity<ApiResponse<SignatureDto.SignatureResponse>> createSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Valid @RequestBody SignatureDto.SignatureRequest request) {
        
        SignatureDto.SignatureResponse signature = signatureService.createSignature(principal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success(signature));
    }

    @PutMapping("/{signatureId}")
    @Operation(summary = "서명 수정", description = "기존 서명을 수정합니다.")
    public ResponseEntity<ApiResponse<SignatureDto.SignatureResponse>> updateSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "서명 ID") @PathVariable UUID signatureId,
            @Valid @RequestBody SignatureDto.SignatureRequest request) {
        
        SignatureDto.SignatureResponse signature = signatureService.updateSignature(principal.getId(), signatureId, request);
        return ResponseEntity.ok(ApiResponse.success(signature));
    }

    @DeleteMapping("/{signatureId}")
    @Operation(summary = "서명 삭제", description = "서명을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> deleteSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "서명 ID") @PathVariable UUID signatureId) {
        
        signatureService.deleteSignature(principal.getId(), signatureId);
        return ResponseEntity.ok(ApiResponse.success());
    }

    @PostMapping("/{signatureId}/set-default")
    @Operation(summary = "기본 서명 설정", description = "특정 서명을 기본 서명으로 설정합니다.")
    public ResponseEntity<ApiResponse<Void>> setDefaultSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "서명 ID") @PathVariable UUID signatureId) {
        
        signatureService.setDefaultSignature(principal.getId(), signatureId);
        return ResponseEntity.ok(ApiResponse.success());
    }

    @PostMapping("/{signatureId}/duplicate")
    @Operation(summary = "서명 복제", description = "기존 서명을 복제하여 새로운 서명을 생성합니다.")
    public ResponseEntity<ApiResponse<SignatureDto.SignatureResponse>> duplicateSignature(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "복제할 서명 ID") @PathVariable UUID signatureId) {
        
        SignatureDto.SignatureResponse signature = signatureService.duplicateSignature(principal.getId(), signatureId);
        return ResponseEntity.ok(ApiResponse.success(signature));
    }
}