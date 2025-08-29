package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.Message;
import com.workith.mail.dto.MessageDto;
import com.workith.mail.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.workith.mail.common.security.OAuth2UserPrincipal;
import org.springframework.web.bind.annotation.*;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/messages")
@Tag(
    name = "Message", 
    description = """
            **메시지 관리 API**
            
            이 API는 Workith Mail의 메시지(이메일) 관련 모든 기능을 제공합니다.
            
            ### 주요 기능
            - 📧 **메시지 송수신**: 이메일 작성, 발송, 수신
            - 📋 **메시지 목록 조회**: 페이징, 정렬, 필터링 지원
            - 🔍 **메시지 검색**: 제목, 내용, 발신자 기반 검색
            - ⭐ **메시지 관리**: 읽음/별표 상태 변경, 폴더 이동
            - 💬 **메시지 응답**: 답장, 전체답장, 전달
            - 📄 **임시저장**: 메시지 초안 저장
            
            ### 지원 기능
            - 📎 **첨부파일**: MinIO 기반 파일 업로드/다운로드
            - 🗂️ **메일함 분류**: 받은편지함, 보낸편지함, 휴지통 등
            - 📅 **날짜 필터링**: 특정 기간의 메시지 조회
            - 🔢 **페이징**: 대용량 메시지 목록 효율적 처리
            """
)
public class MessageController {

    private final MessageService messageService;

    @Autowired
    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    @Operation(
        summary = "메시지 목록 조회",
        description = """
                사용자의 메시지 목록을 페이징하여 조회합니다.
                
                ### 기능
                - 특정 메일함의 메시지만 조회 가능 (mailboxId 지정시)
                - 전체 메시지 조회 가능 (mailboxId 미지정시)
                - 다양한 정렬 기준 지원 (receivedAt, sentAt, subject 등)
                - 페이징 처리로 성능 최적화
                
                ### 정렬 옵션
                - **receivedAt**: 수신일시 (기본값)
                - **sentAt**: 발송일시
                - **subject**: 제목
                - **fromAddress**: 발신자
                """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "메시지 목록 조회 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = Page.class),
                examples = @ExampleObject(
                    name = "메시지 목록 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("api.success.general"),
                              "data": {
                                "content": [
                                  {
                                    "id": "550e8400-e29b-41d4-a716-446655440000",
                                    "subject": "중요한 회의 안내",
                                    "fromAddress": "sender@workith.com",
                                    "toAddresses": ["user@workith.com"],
                                    "sentAt": "2024-01-15T10:30:00",
                                    "receivedAt": "2024-01-15T10:30:05",
                                    "isRead": false,
                                    "isStarred": false,
                                    "importance": "HIGH",
                                    "hasAttachments": true,
                                    "attachmentCount": 2
                                  }
                                ],
                                "pageable": {
                                  "pageNumber": 0,
                                  "pageSize": 20
                                },
                                "totalElements": 150,
                                "totalPages": 8,
                                "first": true,
                                "last": false
                              }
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
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Page<MessageDto.Response>>> getMessages(
            @Parameter(
                description = "메일함 ID (선택사항)",
                example = "550e8400-e29b-41d4-a716-446655440000"
            ) @RequestParam(required = false) UUID mailboxId,
            @Parameter(
                description = "페이지 번호 (0부터 시작)",
                example = "0"
            ) @RequestParam(defaultValue = "0") int page,
            @Parameter(
                description = "페이지 크기 (최대 100)",
                example = "20"
            ) @RequestParam(defaultValue = "20") int size,
            @Parameter(
                description = "정렬 기준 (receivedAt, sentAt, subject, fromAddress)",
                example = "receivedAt"
            ) @RequestParam(defaultValue = "receivedAt") String sortBy,
            @Parameter(
                description = "정렬 방향 (asc, desc)",
                example = "desc"
            ) @RequestParam(defaultValue = "desc") String sortDir,
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        log.info(I18nUtils.getMessage("log.message.getMessages", new Object[]{mailboxId, page, size}, null));
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();
        log.info(I18nUtils.getMessage("log.message.userId", new Object[]{userId}, null));

        Sort sort = Sort.by(sortDir.equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC, sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);

        Page<Message> messages;
        if (mailboxId != null) {
            log.info(I18nUtils.getMessage("log.message.fetchingByMailbox", new Object[]{mailboxId}, null));
            messages = messageService.getMessagesByMailbox(mailboxId, pageable);
        } else {
            log.info(I18nUtils.getMessage("log.message.fetchingAll"));
            messages = messageService.getUserMessages(userId, pageable);
        }

        log.info(I18nUtils.getMessage("log.message.foundMessages", new Object[]{messages.getContent().size(), messages.getTotalElements(), messages.getTotalPages()}, null));
        
        if (!messages.isEmpty()) {
            messages.getContent().forEach(msg -> {
                log.info(I18nUtils.getMessage("log.message.details", new Object[]{msg.getId(), msg.getSubject(), msg.getFromAddress(), msg.getSentAt(), msg.getReceivedAt()}, null));
            });
        }

        Page<MessageDto.Response> messageDtos = messages.map(messageService::toDto);
        return ResponseEntity.ok(ApiResponse.success(messageDtos));
    }

    @GetMapping("/{messageId}")
    @Operation(summary = "메시지 상세 조회", description = "특정 메시지의 상세 정보를 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> getMessage(
            @Parameter(description = "메시지 ID") @PathVariable UUID messageId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Message message = messageService.findById(messageId)
                .orElse(null);

        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.notFound")));
        }

        // 권한 확인 - 자신의 메시지인지 체크
        if (!message.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.noPermission")));
        }

        // 메시지 읽음 처리
        if (!message.getIsRead()) {
            messageService.updateReadStatus(messageId, true);
            message.setIsRead(true); // 응답에 반영
        }

        MessageDto.Response messageDto = messageService.toDto(message);
        return ResponseEntity.ok(ApiResponse.success(messageDto));
    }

    @GetMapping("/unread")
    @Operation(summary = "읽지 않은 메시지 조회", description = "읽지 않은 메시지 목록을 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Page<MessageDto.Response>>> getUnreadMessages(
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt"));
        Page<Message> messages = messageService.getUnreadMessages(userId, pageable);
        Page<MessageDto.Response> messageDtos = messages.map(messageService::toDto);
        
        return ResponseEntity.ok(ApiResponse.success(messageDtos));
    }

    @GetMapping("/starred")
    @Operation(summary = "별표 메시지 조회", description = "별표 표시된 메시지 목록을 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Page<MessageDto.Response>>> getStarredMessages(
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt"));
        Page<Message> messages = messageService.getStarredMessages(userId, pageable);
        Page<MessageDto.Response> messageDtos = messages.map(messageService::toDto);
        
        return ResponseEntity.ok(ApiResponse.success(messageDtos));
    }

    @GetMapping("/attachments")
    @Operation(summary = "첨부파일 메시지 조회", description = "첨부파일이 있는 메시지 목록을 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Page<MessageDto.Response>>> getMessagesWithAttachments(
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt"));
        Page<Message> messages = messageService.getMessagesWithAttachments(userId, pageable);
        Page<MessageDto.Response> messageDtos = messages.map(messageService::toDto);
        
        return ResponseEntity.ok(ApiResponse.success(messageDtos));
    }

    @GetMapping("/search")
    @Operation(summary = "메시지 검색", description = "제목, 내용, 발신자로 메시지를 검색합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Page<MessageDto.Response>>> searchMessages(
            @Parameter(description = "검색 키워드") @RequestParam String keyword,
            @Parameter(description = "시작 날짜") @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @Parameter(description = "종료 날짜") @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @Parameter(description = "페이지 번호") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "페이지 크기") @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "receivedAt"));
        
        Page<Message> messages;
        if (startDate != null && endDate != null) {
            messages = messageService.getMessagesByDateRange(userId, startDate, endDate, pageable);
        } else {
            messages = messageService.searchMessages(userId, keyword, pageable);
        }

        Page<MessageDto.Response> messageDtos = messages.map(messageService::toDto);
        return ResponseEntity.ok(ApiResponse.success(messageDtos));
    }

    @PostMapping
    @Operation(
        summary = "메시지 발송",
        description = """
                새 메시지를 작성하고 발송합니다.
                
                ### 기능
                - 단일 또는 다중 수신자 지정 가능
                - 참조(CC), 숨은참조(BCC) 지원
                - 중요도 설정 (HIGH, NORMAL, LOW)
                - 첨부파일 포함 가능
                - 자동 발송일시 기록
                
                ### 제약사항
                - 수신자는 최소 1명 이상 필요
                - 제목은 최대 255자
                - 내용은 HTML 또는 Plain Text 지원
                """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "201",
            description = "메시지 발송 성공",
            content = @Content(
                mediaType = "application/json",
                schema = @Schema(implementation = MessageDto.Response.class),
                examples = @ExampleObject(
                    name = "메시지 발송 성공 예시",
                    value = """
                            {
                              "success": true,
                              "message": I18nUtils.getMessage("controller.message.sent"),
                              "data": {
                                "id": "550e8400-e29b-41d4-a716-446655440000",
                                "subject": "회의 일정 안내",
                                "fromAddress": "sender@workith.com",
                                "toAddresses": ["recipient@workith.com"],
                                "sentAt": "2024-01-15T14:30:00",
                                "importance": "NORMAL",
                                "hasAttachments": false,
                                "attachmentCount": 0
                              }
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "잘못된 요청 - 필수 정보 누락 또는 형식 오류",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.message.recipientRequired"),
                              "data": null
                            }
                            """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "500",
            description = "서버 오류 - 메시지 발송 실패",
            content = @Content(
                mediaType = "application/json",
                examples = @ExampleObject(
                    value = """
                            {
                              "success": false,
                              "message": I18nUtils.getMessage("controller.message.sendFailed", new Object[]{"SMTP 연결 실패"}, null),
                              "data": null
                            }
                            """
                )
            )
        )
    })
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> sendMessage(
            @Parameter(
                description = "메시지 발송 정보",
                required = true,
                schema = @Schema(implementation = MessageDto.Request.class),
                examples = @ExampleObject(
                    name = "메시지 발송 요청 예시",
                    value = """
                            {
                              "toAddresses": ["recipient@workith.com"],
                              "ccAddresses": ["cc@workith.com"],
                              "bccAddresses": [],
                              "subject": "회의 일정 안내",
                              "content": "<p>안녕하세요. 다음 주 회의 일정을 안내드립니다.</p>",
                              "importance": "NORMAL",
                              "attachmentIds": []
                            }
                            """
                )
            ) @Valid @RequestBody MessageDto.Request request,
            @Parameter(hidden = true) @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        try {
            Message message = messageService.sendMessage(userId, request);
            MessageDto.Response messageDto = messageService.toDto(message);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("controller.message.sent"), messageDto));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.sendFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @PostMapping("/drafts")
    @Operation(summary = "임시저장", description = "메시지를 임시저장합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> saveDraft(
            @RequestBody MessageDto.Request request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {

        if (request.getSubject() == null || request.getSubject().trim().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.subjectRequired")));
        }
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        try {
            Message message = messageService.saveDraft(userId, request);
            MessageDto.Response messageDto = messageService.toDto(message);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("controller.message.draftSaved"), messageDto));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.draftSaveFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @PostMapping("/reply")
    @Operation(summary = "메시지 답장", description = "특정 메시지에 답장을 보냅니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> replyToMessage(
            @Valid @RequestBody MessageDto.ReplyRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        try {
            Message message = messageService.replyToMessage(userId, request);
            MessageDto.Response messageDto = messageService.toDto(message);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("controller.message.replySent"), messageDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.replySendFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @PostMapping("/reply-all")
    @Operation(summary = "전체 답장", description = "특정 메시지에 전체 답장을 보냅니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> replyAllToMessage(
            @Valid @RequestBody MessageDto.ReplyRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        try {
            Message message = messageService.replyAllToMessage(userId, request);
            MessageDto.Response messageDto = messageService.toDto(message);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("controller.message.replyAllSent"), messageDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.replyAllSendFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @PostMapping("/forward")
    @Operation(summary = "메시지 전달", description = "특정 메시지를 다른 수신자에게 전달합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<MessageDto.Response>> forwardMessage(
            @Valid @RequestBody MessageDto.ForwardRequest request,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        try {
            Message message = messageService.forwardMessage(userId, request);
            MessageDto.Response messageDto = messageService.toDto(message);
            
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(I18nUtils.getMessage("controller.message.forwarded"), messageDto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.forwardFailed", new Object[]{e.getMessage()}, null)));
        }
    }

    @PatchMapping("/{messageId}/read")
    @Operation(summary = "읽음 상태 변경", description = "메시지의 읽음 상태를 변경합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> updateReadStatus(
            @Parameter(description = "메시지 ID") @PathVariable UUID messageId,
            @Parameter(description = "읽음 상태") @RequestParam boolean isRead,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Message message = messageService.findById(messageId)
                .orElse(null);

        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.notFound")));
        }

        if (!message.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.noPermission")));
        }

        messageService.updateReadStatus(messageId, isRead);
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.message.readStatusChanged")));
    }

    @PatchMapping("/{messageId}/star")
    @Operation(summary = "별표 상태 변경", description = "메시지의 별표 상태를 변경합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> updateStarredStatus(
            @Parameter(description = "메시지 ID") @PathVariable UUID messageId,
            @Parameter(description = "별표 상태") @RequestParam boolean isStarred,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Message message = messageService.findById(messageId)
                .orElse(null);

        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.notFound")));
        }

        if (!message.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.noPermission")));
        }

        messageService.updateStarredStatus(messageId, isStarred);
        return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.message.starStatusChanged")));
    }

    @PatchMapping("/{messageId}/move")
    @Operation(summary = "메시지 이동", description = "메시지를 다른 메일함으로 이동합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> moveMessage(
            @Parameter(description = "메시지 ID") @PathVariable UUID messageId,
            @Parameter(description = "대상 메일함 ID") @RequestParam UUID targetMailboxId,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Message message = messageService.findById(messageId)
                .orElse(null);

        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.notFound")));
        }

        if (!message.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.noPermission")));
        }

        try {
            messageService.moveMessage(messageId, targetMailboxId);
            return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.message.moved")));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{messageId}")
    @Operation(summary = "메시지 삭제", description = "메시지를 삭제합니다. (휴지통으로 이동 또는 영구 삭제)")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Void>> deleteMessage(
            @Parameter(description = "메시지 ID") @PathVariable UUID messageId,
            @Parameter(description = "영구 삭제 여부") @RequestParam(defaultValue = "false") boolean permanent,
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        Message message = messageService.findById(messageId)
                .orElse(null);

        if (message == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.notFound")));
        }

        if (!message.getUser().getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.message.noPermission")));
        }

        try {
            if (permanent) {
                messageService.permanentlyDeleteMessage(messageId);
                return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.message.permanentlyDeleted")));
            } else {
                messageService.deleteMessage(messageId);
                return ResponseEntity.ok(ApiResponse.success(I18nUtils.getMessage("controller.message.deleted")));
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/count/unread")
    @Operation(summary = "읽지 않은 메시지 개수", description = "사용자의 읽지 않은 메시지 개수를 조회합니다.")
    public ResponseEntity<com.workith.mail.common.dto.ApiResponse<Long>> getUnreadMessageCount(
            @AuthenticationPrincipal OAuth2UserPrincipal principal) {
        
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error(I18nUtils.getMessage("controller.auth.unauthorized")));
        }

        UUID userId = principal.getId();

        long unreadCount = messageService.getUnreadMessageCount(userId);
        return ResponseEntity.ok(ApiResponse.success(unreadCount));
    }
}