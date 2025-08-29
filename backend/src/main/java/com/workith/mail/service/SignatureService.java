package com.workith.mail.service;

import com.workith.mail.common.exception.BusinessException;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.MailSignature;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.SignatureType;
import com.workith.mail.dto.SignatureDto;
import com.workith.mail.repository.MailSignatureRepository;
import com.workith.mail.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SignatureService {

    private final MailSignatureRepository signatureRepository;
    private final UserRepository userRepository;

    /**
     * 사용자의 서명 목록 조회
     */
    public List<SignatureDto.SignatureResponse> getSignatures(UUID userId) {
        List<MailSignature> signatures = signatureRepository.findByCreatedByOrderByCreatedAtDesc(userId);
        return signatures.stream()
                .map(SignatureDto.SignatureResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 특정 타입의 서명 목록 조회
     */
    public List<SignatureDto.SignatureResponse> getSignaturesByType(UUID userId, SignatureType signatureType) {
        List<MailSignature> signatures = signatureRepository.findByCreatedByAndSignatureTypeOrderByCreatedAtDesc(userId, signatureType);
        return signatures.stream()
                .map(SignatureDto.SignatureResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 기본 서명 조회
     */
    public Optional<SignatureDto.SignatureResponse> getDefaultSignature(UUID userId) {
        return signatureRepository.findByCreatedByAndIsDefaultTrue(userId)
                .map(SignatureDto.SignatureResponse::from);
    }

    /**
     * 서명 상세 조회
     */
    public SignatureDto.SignatureResponse getSignature(UUID userId, UUID signatureId) {
        MailSignature signature = signatureRepository.findByIdAndCreatedBy(signatureId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.notFound")));
        
        return SignatureDto.SignatureResponse.from(signature);
    }

    /**
     * 서명 생성
     */
    @Transactional
    public SignatureDto.SignatureResponse createSignature(UUID userId, SignatureDto.SignatureRequest request) {
        User user = getUserOrThrow(userId);
        
        // 서명명 중복 체크
        if (signatureRepository.existsByNameAndCreatedBy(request.getName(), userId)) {
            throw new BusinessException(I18nUtils.getMessage("signature.nameExists"));
        }
        
        // HTML 내용 정화 (XSS 방지)
        String sanitizedContent = sanitizeHtmlContent(request.getContent());
        String plainTextContent = request.getPlainTextContent();
        if (plainTextContent == null) {
            plainTextContent = convertHtmlToPlainText(sanitizedContent);
        }
        
        MailSignature signature = MailSignature.builder()
                .name(request.getName())
                .content(sanitizedContent)
                .plainTextContent(plainTextContent)
                .isDefault(false) // 생성 시에는 기본 서명으로 설정하지 않음
                .signatureType(request.getSignatureType() != null ? request.getSignatureType() : SignatureType.PERSONAL)
                .includeImage(request.getIncludeImage() != null ? request.getIncludeImage() : false)
                .imageUrl(request.getImageUrl())
                .createdBy(userId)
                .organizationId(user.getOrganizationId())
                .build();
        
        signature = signatureRepository.save(signature);
        
        // 첫 번째 서명인 경우 자동으로 기본 서명으로 설정
        long signatureCount = signatureRepository.countByCreatedBy(userId);
        if (signatureCount == 1) {
            setDefaultSignature(userId, signature.getId());
            signature.setIsDefault(true);
        }
        
        return SignatureDto.SignatureResponse.from(signature);
    }

    /**
     * 서명 수정
     */
    @Transactional
    public SignatureDto.SignatureResponse updateSignature(UUID userId, UUID signatureId, SignatureDto.SignatureRequest request) {
        MailSignature signature = signatureRepository.findByIdAndCreatedBy(signatureId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.notFound")));
        
        // 서명명 중복 체크 (자신 제외)
        if (!signature.getName().equals(request.getName()) && 
            signatureRepository.existsByNameAndCreatedBy(request.getName(), userId)) {
            throw new BusinessException(I18nUtils.getMessage("signature.nameExists"));
        }
        
        // HTML 내용 정화
        String sanitizedContent = sanitizeHtmlContent(request.getContent());
        String plainTextContent = request.getPlainTextContent();
        if (plainTextContent == null) {
            plainTextContent = convertHtmlToPlainText(sanitizedContent);
        }
        
        signature.setName(request.getName());
        signature.setContent(sanitizedContent);
        signature.setPlainTextContent(plainTextContent);
        signature.setSignatureType(request.getSignatureType() != null ? request.getSignatureType() : signature.getSignatureType());
        signature.setIncludeImage(request.getIncludeImage() != null ? request.getIncludeImage() : signature.getIncludeImage());
        signature.setImageUrl(request.getImageUrl());
        
        signature = signatureRepository.save(signature);
        return SignatureDto.SignatureResponse.from(signature);
    }

    /**
     * 서명 삭제
     */
    @Transactional
    public void deleteSignature(UUID userId, UUID signatureId) {
        MailSignature signature = signatureRepository.findByIdAndCreatedBy(signatureId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.notFound")));
        
        boolean wasDefault = signature.getIsDefault();
        signatureRepository.delete(signature);
        
        // 기본 서명이 삭제된 경우, 다른 서명 중 하나를 기본으로 설정
        if (wasDefault) {
            List<MailSignature> remainingSignatures = signatureRepository.findByCreatedByOrderByCreatedAtDesc(userId);
            if (!remainingSignatures.isEmpty()) {
                setDefaultSignature(userId, remainingSignatures.get(0).getId());
            }
        }
    }

    /**
     * 기본 서명 설정
     */
    @Transactional
    public void setDefaultSignature(UUID userId, UUID signatureId) {
        // 요청한 서명이 사용자의 것인지 확인
        MailSignature signature = signatureRepository.findByIdAndCreatedBy(signatureId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.notFound")));
        
        // 1. 먼저 기존 기본 서명 해제
        signatureRepository.clearDefaultSignature(userId);
        
        // 2. 새 기본 서명 설정
        signature.setIsDefault(true);
        signatureRepository.save(signature);
        
        log.info(I18nUtils.getMessage("signature.defaultUpdated", new Object[]{userId, signatureId}, null));
    }

    /**
     * 서명 복제
     */
    @Transactional
    public SignatureDto.SignatureResponse duplicateSignature(UUID userId, UUID signatureId) {
        MailSignature originalSignature = signatureRepository.findByIdAndCreatedBy(signatureId, userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.notFound")));
        
        User user = getUserOrThrow(userId);
        
        // 복제본 이름 생성
        String duplicateName = generateDuplicateName(originalSignature.getName(), userId);
        
        MailSignature duplicateSignature = MailSignature.builder()
                .name(duplicateName)
                .content(originalSignature.getContent())
                .plainTextContent(originalSignature.getPlainTextContent())
                .isDefault(false)
                .signatureType(originalSignature.getSignatureType())
                .includeImage(originalSignature.getIncludeImage())
                .imageUrl(originalSignature.getImageUrl())
                .createdBy(userId)
                .organizationId(user.getOrganizationId())
                .build();
        
        duplicateSignature = signatureRepository.save(duplicateSignature);
        return SignatureDto.SignatureResponse.from(duplicateSignature);
    }

    // ========================= 유틸리티 메서드 =========================

    /**
     * HTML 내용 정화 (XSS 방지)
     */
    private String sanitizeHtmlContent(String htmlContent) {
        if (htmlContent == null) {
            return "";
        }
        
        // 서명에서 허용할 HTML 태그들 정의
        Safelist safelist = Safelist.relaxed()
                .addTags("div", "span", "br", "hr")
                .addAttributes("div", "style", "class")
                .addAttributes("span", "style", "class")
                .addAttributes("img", "src", "alt", "width", "height", "style")
                .addAttributes("a", "href", "title", "target")
                .addProtocols("a", "href", "http", "https", "mailto")
                .addProtocols("img", "src", "http", "https", "data");
        
        return Jsoup.clean(htmlContent, safelist);
    }

    /**
     * HTML을 플레인 텍스트로 변환
     */
    private String convertHtmlToPlainText(String htmlContent) {
        if (htmlContent == null) {
            return "";
        }
        return Jsoup.parse(htmlContent).text();
    }

    /**
     * 복제본 이름 생성
     */
    private String generateDuplicateName(String originalName, UUID userId) {
        String duplicateSuffix = I18nUtils.getMessage("signature.duplicateName");
        String baseName = originalName + " " + duplicateSuffix;
        String candidateName = baseName;
        int counter = 1;
        
        while (signatureRepository.existsByNameAndCreatedBy(candidateName, userId)) {
            candidateName = baseName + " " + counter;
            counter++;
        }
        
        return candidateName;
    }

    /**
     * 사용자 조회
     */
    private User getUserOrThrow(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(I18nUtils.getMessage("signature.userNotFound")));
    }
}