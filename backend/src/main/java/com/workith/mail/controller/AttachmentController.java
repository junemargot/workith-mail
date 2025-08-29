package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.User;
import com.workith.mail.dto.AttachmentDto;
import com.workith.mail.exception.FileUploadException;
import com.workith.mail.service.FileUploadService;
import com.workith.mail.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

/**
 * 첨부파일 관리 REST API 컨트롤러
 * Phase 1 MVP MinIO 기반 파일 업로드 서비스
 * 
 * 제공 기능:
 * - 파일 업로드 (MultipartFile → MinIO)
 * - Pre-signed URL 생성 (임시 다운로드 링크)
 * - 첨부파일 목록 조회
 * - 파일 삭제
 * - 사용자별 저장소 사용량 조회
 * 
 * Phase 1 제약사항:
 * - 파일 크기 10MB 제한
 * - 지원 파일 형식 제한
 * - 기본적인 권한 검증만 제공
 * 
 * @author Workith Mail Team
 * @version 1.0
 * @since Phase 1 MVP
 */
@Slf4j
@RestController
@ConditionalOnProperty(name = "app.minio.enabled", havingValue = "true", matchIfMissing = false)
@RequestMapping("/api/v1/attachments")
@Tag(
    name = "Attachment", 
    description = """
            **첨부파일 관리 API - Phase 1 MVP MinIO 기반**
            
            이 API는 Workith Mail의 첨부파일 관련 모든 기능을 제공합니다.
            
            ### 핵심 기능
            - 📎 **파일 업로드**: MultipartFile을 MinIO에 안전하게 저장
            - 🔗 **Pre-signed URL**: 클라이언트가 직접 MinIO에 접근할 수 있는 임시 링크 생성
            - 📥 **파일 다운로드**: 서버를 통한 직접 다운로드 또는 Pre-signed URL 방식
            - 📋 **첨부파일 목록**: 메시지별 또는 전체 첨부파일 조회
            - 🗑️ **파일 삭제**: MinIO에서 파일 제거 및 메타데이터 정리
            - 📊 **사용량 조회**: 사용자별 저장공간 사용량 확인
            
            ### Phase 1 제약사항
            - **파일 크기 제한**: 10MB (향후 확장 예정)
            - **동시 업로드**: 기본 업로드만 지원 (멀티파트 업로드는 Phase 2)
            - **파일 형식**: 일반적인 문서/이미지 형식 지원
            - **보안**: 기본 권한 검증 (고급 DRM은 Phase 2)
            
            ### 권장 사용 방식
            1. **업로드**: `/upload` 엔드포인트 사용
            2. **다운로드**: Pre-signed URL 방식 권장 (서버 부하 감소)
            3. **대용량 파일**: Phase 2에서 멀티파트 업로드 지원 예정
            """
)
@RequiredArgsConstructor
public class AttachmentController {

    private final FileUploadService fileUploadService;
    private final UserService userService;

    /**
     * 파일 업로드
     * MultipartFile을 MinIO에 업로드하고 메타데이터를 데이터베이스에 저장
     * 
     * @param file 업로드할 파일
     * @param messageId 연결할 메시지 ID (선택사항)
     * @param isInline 인라인 표시 여부 (기본값: false)
     * @param contentId 콘텐츠 ID (인라인 이미지용, 선택사항)
     * @param principal 인증된 사용자
     * @return 업로드 완료 응답
     */
    @PostMapping("/upload")
    @Operation(
        summary = "파일 업로드",
        description = """
                MinIO 저장소에 파일을 업로드합니다.
                
                ### 업로드 프로세스
                1. 파일 유효성 검증 (크기, 형식)
                2. MinIO에 파일 저장
                3. 데이터베이스에 메타데이터 저장
                4. 업로드 완료 응답 반환
                
                ### 지원 기능
                - 메시지와 연결하여 첨부파일로 사용
                - 인라인 이미지 지원 (HTML 메일 내 이미지)
                - 자동 파일명 중복 처리
                - 업로드 진행률 추적 (향후 지원)
                
                ### 제약사항 (Phase 1)
                - 최대 파일 크기: 10MB
                - 동시 업로드: 지원하지 않음
                - 지원 형식: 일반적인 문서/이미지 형식
                """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "파일 업로드 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = AttachmentDto.UploadResponse.class),
                examples = @ExampleObject(
                    name = "파일 업로드 성공 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("controller.attachment.uploadSuccess"),
                              "data": {
                                "id": "550e8400-e29b-41d4-a716-446655440000",
                                "originalFilename": "presentation.pdf",
                                "storedFilename": "550e8400-e29b-41d4-a716-446655440000_presentation.pdf",
                                "contentType": "application/pdf",
                                "sizeBytes": 1048576,
                                "formattedSize": "1.0 MB",
                                "uploadedAt": "2024-01-15T14:30:00",
                                "isInline": false,
                                "contentId": null,
                                "downloadUrl": "https://minio.wrkth.in/bucket/files/..."
                              }
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "업로드 실패 - 파일 오류",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("attachment.fileSizeExceeded"),
                              "data": null
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "500",
            description = "서버 오류 - 업로드 처리 실패",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.attachment.uploadFailed"),
                              "data": null
                            }
                            """
                )
            )
        )
    })
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AttachmentDto.UploadResponse>> uploadFile(
            @Parameter(
                description = "업로드할 파일",
                required = true,
                content = @Content(mediaType = "multipart/form-data")
            ) @RequestParam("file") MultipartFile file,
            @Parameter(
                description = "메시지 ID (선택사항) - 특정 메시지에 첨부할 경우",
                example = "550e8400-e29b-41d4-a716-446655440000"
            ) @RequestParam(value = "messageId", required = false) UUID messageId,
            @Parameter(
                description = "인라인 표시 여부 - HTML 메일 내 이미지로 사용할 경우 true",
                example = "false"
            ) @RequestParam(value = "isInline", defaultValue = "false") Boolean isInline,
            @Parameter(
                description = "콘텐츠 ID - 인라인 이미지의 경우 HTML에서 참조할 ID",
                example = "image001"
            ) @RequestParam(value = "contentId", required = false) String contentId,
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2User principal) {

        log.info(I18nUtils.getMessage("log.attachment.uploadRequest", new Object[]{file.getOriginalFilename(), file.getSize(), messageId}, null));

        try {
            // 1. 인증 확인
            User user = getCurrentUser(principal);

            // 2. 업로드 요청 DTO 생성
            AttachmentDto.UploadRequest request = AttachmentDto.UploadRequest.builder()
                    .messageId(messageId)
                    .originalFilename(file.getOriginalFilename())
                    .contentType(file.getContentType())
                    .sizeBytes(Math.toIntExact(file.getSize()))
                    .isInline(isInline)
                    .contentId(contentId)
                    .build();

            // 3. 파일 업로드 처리
            AttachmentDto.UploadResponse response = fileUploadService.uploadFile(file, request);

            log.info(I18nUtils.getMessage("log.attachment.uploadComplete", new Object[]{response.getId()}, null));
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.attachment.uploadSuccess"), response));

        } catch (FileUploadException e) {
            log.warn(I18nUtils.getMessage("log.attachment.uploadFailed", new Object[]{e.getErrorType(), e.getMessage()}, null));
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getUserFriendlyMessage()));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.uploadError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.attachment.uploadFailed")));
        }
    }

    /**
     * 첨부파일 목록 조회
     * 특정 메시지 또는 전체 첨부파일 목록 조회
     * 
     * @param messageId 메시지 ID (선택사항)
     * @param principal 인증된 사용자
     * @return 첨부파일 정보 목록
     */
    @GetMapping
    @Operation(summary = "첨부파일 목록 조회", description = "첨부파일 목록을 조회합니다. 메시지 ID를 지정하면 해당 메시지의 첨부파일만 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<List<AttachmentDto.Info>>> getAttachments(
            @Parameter(description = "메시지 ID (선택사항)") @RequestParam(value = "messageId", required = false) UUID messageId,
            @AuthenticationPrincipal OAuth2User principal) {

        log.debug(I18nUtils.getMessage("log.attachment.listRequest", new Object[]{messageId}, null));

        try {
            // 인증 확인
            User user = getCurrentUser(principal);

            // 첨부파일 목록 조회
            List<AttachmentDto.Info> attachments = fileUploadService.getAttachments(messageId);

            log.debug(I18nUtils.getMessage("log.attachment.listComplete", new Object[]{attachments.size()}, null));
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(attachments));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.listError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.attachment.listFailed")));
        }
    }

    /**
     * 첨부파일 직접 다운로드
     * 서버를 통해 파일을 다운로드합니다.
     * 
     * @param attachmentId 첨부파일 ID
     * @param principal 인증된 사용자
     * @return 파일 바이너리 데이터
     */
    @GetMapping("/{attachmentId}/download")
    @Operation(summary = "첨부파일 다운로드", description = "첨부파일을 직접 다운로드합니다.")
    public ResponseEntity<byte[]> downloadFile(
            @Parameter(description = "첨부파일 ID") @PathVariable UUID attachmentId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        log.info(I18nUtils.getMessage("log.attachment.downloadRequest", new Object[]{attachmentId}, null));
        
        try {
            // 인증 확인
            User user = getCurrentUser(principal);
            
            // 파일 다운로드
            return fileUploadService.downloadFile(attachmentId);
            
        } catch (FileUploadException e) {
            log.warn(I18nUtils.getMessage("log.attachment.downloadFailed", new Object[]{e.getErrorType(), e.getMessage()}, null));
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            
        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.downloadError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * Pre-signed URL 생성
     * MinIO에서 임시 다운로드 링크 생성 (클라이언트가 직접 MinIO에 접근 가능)
     * Phase 1에서는 이 방식을 권장 (서버 부하 감소)
     * 
     * @param attachmentId 첨부파일 ID
     * @param expirySeconds URL 만료 시간 (초, 기본값: 3600)
     * @param downloadFilename 다운로드 파일명 (선택사항)
     * @param principal 인증된 사용자
     * @return Pre-signed URL 응답
     */
    @PostMapping("/{attachmentId}/presigned-url")
    @Operation(summary = "Pre-signed URL 생성", description = "첨부파일의 임시 다운로드 URL을 생성합니다. (권장 방식)")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AttachmentDto.PreSignedUrlResponse>> generatePreSignedUrl(
            @Parameter(description = "첨부파일 ID") @PathVariable UUID attachmentId,
            @Parameter(description = "URL 만료 시간 (초)") @RequestParam(value = "expirySeconds", defaultValue = "3600") Integer expirySeconds,
            @Parameter(description = "다운로드 파일명") @RequestParam(value = "downloadFilename", required = false) String downloadFilename,
            @AuthenticationPrincipal OAuth2User principal) {

        log.debug(I18nUtils.getMessage("log.attachment.presignedUrlRequest", new Object[]{attachmentId, expirySeconds}, null));

        try {
            // 인증 확인
            User user = getCurrentUser(principal);

            // Pre-signed URL 요청 생성
            AttachmentDto.PreSignedUrlRequest request = AttachmentDto.PreSignedUrlRequest.builder()
                    .attachmentId(attachmentId)
                    .expirySeconds(expirySeconds)
                    .downloadFilename(downloadFilename)
                    .build();

            // Pre-signed URL 생성
            AttachmentDto.PreSignedUrlResponse response = fileUploadService.generatePreSignedUrl(request);

            log.debug(I18nUtils.getMessage("log.attachment.presignedUrlComplete", new Object[]{response.getExpiryTime()}, null));
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.attachment.presignedUrlCreated"), response));

        } catch (FileUploadException e) {
            log.warn(I18nUtils.getMessage("log.attachment.presignedUrlFailed", new Object[]{e.getErrorType(), e.getMessage()}, null));
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getUserFriendlyMessage()));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.presignedUrlError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.attachment.presignedUrlFailed")));
        }
    }

    /**
     * 첨부파일 삭제
     * MinIO에서 파일을 삭제하고 데이터베이스에서 메타데이터 제거
     * 
     * @param attachmentId 첨부파일 ID
     * @param forceDelete 강제 삭제 여부 (메시지에 연결되어 있어도 삭제)
     * @param principal 인증된 사용자
     * @return 삭제 완료 응답
     */
    @DeleteMapping("/{attachmentId}")
    @Operation(summary = "첨부파일 삭제", description = "첨부파일을 삭제합니다. forceDelete=true로 설정하면 메시지에 연결되어 있어도 삭제됩니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> deleteAttachment(
            @Parameter(description = "첨부파일 ID") @PathVariable UUID attachmentId,
            @Parameter(description = "강제 삭제 여부") @RequestParam(value = "forceDelete", defaultValue = "false") Boolean forceDelete,
            @AuthenticationPrincipal OAuth2User principal) {

        log.info(I18nUtils.getMessage("log.attachment.deleteRequest", new Object[]{attachmentId, forceDelete}, null));

        try {
            // 인증 확인
            User user = getCurrentUser(principal);

            // 삭제 요청 생성
            AttachmentDto.DeleteRequest request = AttachmentDto.DeleteRequest.builder()
                    .attachmentId(attachmentId)
                    .forceDelete(forceDelete)
                    .build();

            // 파일 삭제 처리
            fileUploadService.deleteFile(request);

            log.info(I18nUtils.getMessage("log.attachment.deleteComplete", new Object[]{attachmentId}, null));
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.attachment.deleteSuccess")));

        } catch (FileUploadException e) {
            log.warn(I18nUtils.getMessage("log.attachment.deleteFailed", new Object[]{e.getErrorType(), e.getMessage()}, null));
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getUserFriendlyMessage()));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.deleteError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.attachment.deleteFailed")));
        }
    }

    /**
     * 사용자별 저장소 사용량 조회
     * Phase 1에서는 현재 사용자의 저장소 사용량만 조회 가능
     * 
     * @param principal 인증된 사용자
     * @return 저장소 사용량 정보
     */
    @GetMapping("/storage-usage")
    @Operation(summary = "저장소 사용량 조회", description = "현재 사용자의 파일 저장소 사용량을 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<AttachmentDto.StorageUsage>> getStorageUsage(
            @AuthenticationPrincipal OAuth2User principal) {

        log.debug(I18nUtils.getMessage("log.attachment.storageUsageRequest"));

        try {
            // 인증 확인
            User user = getCurrentUser(principal);

            // 저장소 사용량 조회
            AttachmentDto.StorageUsage usage = fileUploadService.getUserStorageUsage(user.getId());

            log.debug(I18nUtils.getMessage("log.attachment.storageUsageComplete", new Object[]{usage.getTotalFiles(), usage.getFormattedTotalSize()}, null));
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(usage));

        } catch (Exception e) {
            log.error(I18nUtils.getMessage("log.attachment.storageUsageError"), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.attachment.storageUsageFailed")));
        }
    }

    // === Private Helper 메소드들 ===

    /**
     * 현재 인증된 사용자 조회
     * 공통 사용자 인증 로직
     * 
     * @param principal OAuth2 인증 주체
     * @return 인증된 사용자 엔티티
     * @throws RuntimeException 인증 실패 시
     */
    private User getCurrentUser(OAuth2UserPrincipal principal) {
        if (principal == null) {
            throw new RuntimeException(I18nUtils.getMessage("controller.auth.unauthorized"));
        }

        UUID userId = principal.getId();
        if (userId == null) {
            throw new RuntimeException(I18nUtils.getMessage("controller.auth.userNotFound"));
        }

        return userService.findById(userId)
                .orElseThrow(() -> new RuntimeException(I18nUtils.getMessage("controller.auth.userNotFound", new Object[]{userId}, null)));
    }
    
    private User getCurrentUser(OAuth2User principal) {
        if (principal == null) {
            throw new RuntimeException(I18nUtils.getMessage("controller.auth.unauthorized"));
        }

        String email = principal.getAttribute("email");
        if (email == null) {
            throw new RuntimeException(I18nUtils.getMessage("controller.auth.userNotFound"));
        }

        return userService.findByEmail(email)
                .orElseThrow(() -> new RuntimeException(I18nUtils.getMessage("controller.auth.userNotFound", new Object[]{email}, null)));
    }
}