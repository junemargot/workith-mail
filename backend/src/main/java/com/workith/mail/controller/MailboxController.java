package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.Mailbox;
import com.workith.mail.dto.MailboxDto;
import com.workith.mail.service.MailboxService;
import com.workith.mail.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/mailboxes")
@Tag(
    name = "Mailbox", 
    description = """
            **메일함 관리 API**
            
            이 API는 Workith Mail의 메일함(폴더) 관련 모든 기능을 제공합니다.
            
            ### 메일함 종류
            - 🗂️ **시스템 메일함**: 받은편지함, 보낸편지함, 임시저장, 휴지통
            - 📁 **사용자 정의 메일함**: 사용자가 직접 생성한 폴더
            
            ### 주요 기능
            - 📋 **메일함 목록 조회**: 계층 구조로 메일함 조회
            - 📁 **메일함 생성**: 새로운 사용자 정의 폴더 생성
            - ✏️ **메일함 수정**: 이름, 정렬순서 등 정보 변경
            - 🗑️ **메일함 삭제**: 사용자 정의 폴더 삭제 (시스템 폴더는 삭제 불가)
            - 📊 **메일함 정보**: 메시지 개수, 읽지 않은 메시지 수 등
            
            ### 제약사항
            - 시스템 메일함은 삭제/수정 불가
            - 메일함 이름 중복 불가
            - 최대 50개까지 사용자 정의 메일함 생성 가능
            """
)
public class MailboxController {

    private final MailboxService mailboxService;
    private final UserService userService;

    @Autowired
    public MailboxController(MailboxService mailboxService, UserService userService) {
        this.mailboxService = mailboxService;
        this.userService = userService;
    }

    @GetMapping
    @Operation(
        summary = "사용자 메일함 목록 조회",
        description = """
                현재 사용자의 모든 메일함을 계층 구조로 조회합니다.
                
                ### 응답 정보
                - 시스템 메일함과 사용자 정의 메일함 모두 포함
                - 각 메일함의 메시지 개수 및 읽지 않은 메시지 개수
                - 메일함 타입 (INBOX, SENT, DRAFTS, TRASH, CUSTOM)
                - 생성일시 및 정렬 순서
                
                ### 메일함 계층 구조
                - 시스템 메일함이 상단에 표시
                - 사용자 정의 메일함은 이름순 또는 생성순 정렬
                """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "메일함 목록 조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(type = "array", implementation = MailboxDto.Response.class),
                examples = @ExampleObject(
                    name = "메일함 목록 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("api.success.general"),
                              "data": [
                                {
                                  "id": "550e8400-e29b-41d4-a716-446655440000",
                                  "name": "받은편지함",
                                  "type": "INBOX",
                                  "totalCount": 45,
                                  "unreadCount": 12,
                                  "isSystemMailbox": true,
                                  "sortOrder": 1,
                                  "createdAt": "2024-01-01T00:00:00"
                                },
                                {
                                  "id": "550e8400-e29b-41d4-a716-446655440001",
                                  "name": "보낸편지함",
                                  "type": "SENT",
                                  "totalCount": 23,
                                  "unreadCount": 0,
                                  "isSystemMailbox": true,
                                  "sortOrder": 2,
                                  "createdAt": "2024-01-01T00:00:00"
                                },
                                {
                                  "id": "550e8400-e29b-41d4-a716-446655440002",
                                  "name": "프로젝트 관련",
                                  "type": "CUSTOM",
                                  "totalCount": 8,
                                  "unreadCount": 3,
                                  "isSystemMailbox": false,
                                  "sortOrder": 10,
                                  "createdAt": "2024-01-15T10:30:00"
                                }
                              ]
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "401",
            description = "인증 실패",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.auth.unauthorized"),
                              "data": null
                            }
                            """
                )
            )
        )
    })
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<List<MailboxDto.Response>>> getUserMailboxes(
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        log.info(I18nUtils.getMessage("log.mailbox.getUserMailboxes", new Object[]{principal}, null));
        
        if (principal == null) {
            log.warn(I18nUtils.getMessage("log.mailbox.principalNull"));
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        log.info(I18nUtils.getMessage("log.mailbox.gettingMailboxes", new Object[]{principal.getId()}, null));
        List<MailboxDto.Response> mailboxes = mailboxService.getUserMailboxes(principal.getId());
        return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(mailboxes));
    }

    @GetMapping("/{mailboxId}")
    @Operation(summary = "메일함 정보 조회", description = "특정 메일함의 상세 정보를 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MailboxDto.Response>> getMailbox(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "메일함 ID") @PathVariable UUID mailboxId) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        Mailbox mailbox = mailboxService.findById(mailboxId)
                .orElse(null);

        if (mailbox == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.workith.mail.common.dto.ApiResponse.error("메일함을 찾을 수 없습니다"));
        }

        // 권한 확인 - 자신의 메일함인지 체크
        if (!mailbox.getUser().getId().equals(principal.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.mailbox.noPermission")));
        }

        MailboxDto.Response mailboxDto = mailboxService.toDto(mailbox, true);
        return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(mailboxDto));
    }

    @PostMapping
    @Operation(summary = "새 메일함 생성", description = "새로운 사용자 정의 메일함을 생성합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MailboxDto.Response>> createMailbox(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Valid @RequestBody MailboxDto.Request request) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        try {
            Mailbox mailbox = mailboxService.createMailbox(principal.getId(), request);
            MailboxDto.Response mailboxDto = mailboxService.toDto(mailbox);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.mailbox.created"), mailboxDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getMessage()));
        }
    }

    @PutMapping("/{mailboxId}")
    @Operation(summary = "메일함 정보 수정", description = "메일함의 이름, 정렬 순서 등을 수정합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MailboxDto.Response>> updateMailbox(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "메일함 ID") @PathVariable UUID mailboxId,
            @Valid @RequestBody MailboxDto.UpdateRequest request) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        // 메일함 존재 및 권한 확인
        Mailbox mailbox = mailboxService.findById(mailboxId)
                .orElse(null);

        if (mailbox == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.mailbox.notFound")));
        }

        if (!mailbox.getUser().getId().equals(principal.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.mailbox.noPermission")));
        }

        try {
            Mailbox updatedMailbox = mailboxService.updateMailbox(mailboxId, request);
            MailboxDto.Response mailboxDto = mailboxService.toDto(updatedMailbox);
            
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.mailbox.updated"), mailboxDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{mailboxId}")
    @Operation(summary = "메일함 삭제", description = "사용자 정의 메일함을 삭제합니다. (시스템 메일함은 삭제 불가)")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> deleteMailbox(
            @AuthenticationPrincipal OAuth2UserPrincipal principal,
            @Parameter(description = "메일함 ID") @PathVariable UUID mailboxId) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        // 메일함 존재 및 권한 확인
        Mailbox mailbox = mailboxService.findById(mailboxId)
                .orElse(null);

        if (mailbox == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.mailbox.notFound")));
        }

        if (!mailbox.getUser().getId().equals(principal.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(com.workith.mail.common.dto.ApiResponse.error(I18nUtils.getMessage("controller.mailbox.noPermission")));
        }

        try {
            mailboxService.deleteMailbox(mailboxId);
            return ResponseEntity.ok(com.workith.mail.common.dto.ApiResponse.success(I18nUtils.getMessage("controller.mailbox.deleted")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(com.workith.mail.common.dto.ApiResponse.error(e.getMessage()));
        }
    }
}