package com.workith.mail.controller;

import com.workith.mail.common.dto.ApiResponse;
import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.service.EmailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/test")
@Tag(name = "Test", description = "테스트 API")
public class TestController {

    private final EmailService emailService;

    @Autowired
    public TestController(EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping("/mail")
    @Operation(summary = "테스트 메일 발송", description = "MailHog를 통해 테스트 메일을 발송합니다.")
    public ResponseEntity<ApiResponse<String>> sendTestMail(
            @RequestParam String to,
            @RequestParam(defaultValue = "Test Email") String subject,
            @RequestParam(defaultValue = "This is a test email from Workith Mail System.") String body) {
        
        try {
            CompletableFuture<Boolean> result = emailService.sendTestMail(to, subject, body);
            
            if (result.get()) {
                return ResponseEntity.ok(ApiResponse.success(
                    "테스트 메일이 발송되었습니다. MailHog UI (http://localhost:8025)에서 확인하세요.",
                    "메일 발송 성공"
                ));
            } else {
                return ResponseEntity.badRequest().body(ApiResponse.error(I18nUtils.getMessage("controller.test.mailSendFailed")));
            }
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(ApiResponse.error(I18nUtils.getMessage("controller.test.mailSendError", new Object[]{e.getMessage()}, null)));
        }
    }

    @GetMapping("/mail/status")
    @Operation(summary = "메일 서버 상태 확인", description = "메일 서버 연결 상태를 확인합니다.")
    public ResponseEntity<ApiResponse<String>> checkMailServerStatus() {
        boolean isAvailable = emailService.isMailServerAvailable();
        
        if (isAvailable) {
            return ResponseEntity.ok(ApiResponse.success("메일 서버가 정상적으로 연결되었습니다.", "연결 성공"));
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error("메일 서버 연결에 문제가 있습니다."));
        }
    }
}