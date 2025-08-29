package com.workith.mail.controller;

import com.workith.mail.config.MailReceptionConfig;
import com.workith.mail.dto.IncomingEmailDto;
import com.workith.mail.service.MailReceptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

/**
 * AWS Lambda에서 호출되는 메일 수신 API 컨트롤러
 * Lambda 함수가 S3에서 이메일을 파싱한 후 이 API를 호출합니다.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/messages")
@RequiredArgsConstructor
@Tag(name = "Mail Reception", description = "이메일 수신 처리 API")
public class MailReceptionController {

    private final MailReceptionService mailReceptionService;
    private final MailReceptionConfig mailReceptionConfig;
    
    /**
     * Lambda에서 파싱된 이메일 데이터를 수신하여 처리
     * 
     * @param apiKey API 인증 키
     * @param emailDto 파싱된 이메일 데이터
     * @return 처리 결과
     */
    @PostMapping("/receive")
    @Operation(summary = "이메일 수신", description = "AWS Lambda에서 파싱된 이메일을 수신하여 저장")
    public ResponseEntity<?> receiveEmail(
            @RequestHeader(value = "X-API-Key", required = true) String apiKey,
            @Valid @RequestBody IncomingEmailDto emailDto) {
        
        log.info("이메일 수신 요청: messageId={}, from={}, subject={}", 
                emailDto.getMessageId(), emailDto.getFrom(), emailDto.getSubject());
        
        // API 키 검증
        if (!mailReceptionConfig.isValidApiKey(apiKey)) {
            log.warn("유효하지 않은 API 키: {}", apiKey);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new MessageResponse("Invalid API key", null));
        }
        
        try {
            // 이메일 처리
            mailReceptionService.processIncomingEmail(emailDto);
            
            log.info("이메일 수신 처리 완료: messageId={}", emailDto.getMessageId());
            return ResponseEntity.ok()
                    .body(new MessageResponse("Email processed successfully", emailDto.getMessageId()));
            
        } catch (Exception e) {
            log.error("이메일 수신 처리 실패: messageId={}, error={}", 
                    emailDto.getMessageId(), e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new MessageResponse("Failed to process email: " + e.getMessage(), emailDto.getMessageId()));
        }
    }
    
    /**
     * 응답 DTO
     */
    record MessageResponse(String message, String messageId) {}
}