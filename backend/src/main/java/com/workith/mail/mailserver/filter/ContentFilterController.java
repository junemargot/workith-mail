package com.workith.mail.mailserver.filter;

import com.workith.mail.mailserver.filter.dto.FilterRequest;
import com.workith.mail.mailserver.filter.dto.FilterResponse;
import com.workith.mail.mailserver.filter.dto.MessageMetadata;
import com.workith.mail.mailserver.service.MessageProcessingService;
import com.workith.mail.mailserver.service.SpamDetectionService;
import com.workith.mail.service.AttachmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.io.ByteArrayInputStream;
import java.util.*;

/**
 * Postfix Content Filter Controller
 * Postfix에서 메일을 수신하여 처리한 후 필터링 결과를 반환
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/mail/filter")
@RequiredArgsConstructor
public class ContentFilterController {

    private final MessageProcessingService messageProcessingService;
    private final SpamDetectionService spamDetectionService;
    private final AttachmentService attachmentService;

    /**
     * Content Filter 메인 엔드포인트
     * Postfix에서 전달받은 메일을 처리하고 필터링 결과를 반환
     */
    @PostMapping("/process")
    public ResponseEntity<FilterResponse> processMessage(@RequestBody byte[] rawMessage) {
        log.info("메일 필터 처리 시작");
        
        try {
            // MIME 메시지 파싱
            Session session = Session.getDefaultInstance(new Properties());
            MimeMessage message = new MimeMessage(session, new ByteArrayInputStream(rawMessage));
            
            // 메타데이터 추출
            MessageMetadata metadata = messageProcessingService.extractMetadata(message);
            log.info("메일 메타데이터 추출 완료: from={}, to={}", metadata.getFrom(), metadata.getTo());
            
            // 메타데이터 저장 (PostgreSQL)
            Long messageId = messageProcessingService.saveMetadata(metadata);
            log.info("메일 메타데이터 저장 완료: messageId={}", messageId);
            
            // 첨부파일 처리 (MinIO)
            try {
                attachmentService.processEmailAttachments(message, messageId);
                log.info("첨부파일 처리 완료: messageId={}", messageId);
            } catch (Exception e) {
                log.error("첨부파일 처리 실패: {}", e.getMessage(), e);
                // 첨부파일 처리 실패해도 메일은 계속 처리
            }
            
            // 스팸 검사
            double spamScore = spamDetectionService.calculateSpamScore(message, metadata);
            log.info("스팸 점수 계산 완료: score={}", spamScore);
            
            // 필터 액션 결정
            FilterResponse.FilterAction action = determineAction(spamScore, metadata);
            
            // 응답 헤더 구성
            Map<String, String> headers = new HashMap<>();
            headers.put("X-Workith-Message-ID", String.valueOf(messageId));
            headers.put("X-Spam-Score", String.format("%.2f", spamScore));
            headers.put("X-Spam-Status", spamScore > 5.0 ? "Yes" : "No");
            headers.put("X-Processed-By", "Workith Mail Filter");
            
            // 필터 응답 생성
            FilterResponse response = FilterResponse.builder()
                .action(action)
                .headers(headers)
                .messageId(messageId)
                .spamScore(spamScore)
                .build();
            
            log.info("메일 필터 처리 완료: action={}, messageId={}", action, messageId);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("메일 필터 처리 실패", e);
            
            // 에러 발생 시에도 메일은 전달 (데이터 손실 방지)
            FilterResponse errorResponse = FilterResponse.builder()
                .action(FilterResponse.FilterAction.ACCEPT)
                .headers(Map.of(
                    "X-Filter-Error", e.getMessage(),
                    "X-Filter-Status", "ERROR"
                ))
                .build();
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    /**
     * IMAP IDLE 이벤트 처리 엔드포인트
     * Dovecot에서 새 메일 도착 시 알림
     */
    @PostMapping("/imap-event")
    public ResponseEntity<Map<String, String>> handleImapEvent(@RequestBody Map<String, Object> event) {
        log.info("IMAP 이벤트 수신: {}", event);
        
        try {
            String eventType = (String) event.get("event");
            String username = (String) event.get("user");
            
            if ("MessageNew".equals(eventType)) {
                // 새 메일 알림 처리
                messageProcessingService.sendNewMailNotification(username);
                log.info("새 메일 알림 전송 완료: user={}", username);
            }
            
            return ResponseEntity.ok(Map.of("status", "processed"));
            
        } catch (Exception e) {
            log.error("IMAP 이벤트 처리 실패", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", e.getMessage()));
        }
    }
    
    /**
     * Milter 프로토콜 지원 엔드포인트 (Rspamd 연동)
     */
    @PostMapping("/milter")
    public ResponseEntity<Map<String, Object>> milterCheck(@RequestBody Map<String, Object> request) {
        log.debug("Milter 체크 요청: {}", request);
        
        // Milter 프로토콜 응답
        Map<String, Object> response = new HashMap<>();
        response.put("action", "continue");
        response.put("headers", Map.of(
            "X-Milter-Check", "passed",
            "X-Milter-Version", "1.0"
        ));
        
        return ResponseEntity.ok(response);
    }
    
    /**
     * 헬스체크 엔드포인트
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "Content Filter",
            "version", "1.0"
        ));
    }
    
    /**
     * 필터 액션 결정 로직
     */
    private FilterResponse.FilterAction determineAction(double spamScore, MessageMetadata metadata) {
        // 스팸 점수가 매우 높으면 거부
        if (spamScore > 10.0) {
            log.warn("메일 거부: 높은 스팸 점수 ({})", spamScore);
            return FilterResponse.FilterAction.REJECT;
        }
        
        // 의심스러운 메일은 격리
        if (spamScore > 5.0) {
            log.info("메일 격리: 의심스러운 스팸 점수 ({})", spamScore);
            return FilterResponse.FilterAction.QUARANTINE;
        }
        
        // 화이트리스트 확인
        if (isWhitelisted(metadata.getFrom())) {
            log.debug("메일 승인: 화이트리스트 발신자 ({})", metadata.getFrom());
            return FilterResponse.FilterAction.ACCEPT;
        }
        
        // 블랙리스트 확인
        if (isBlacklisted(metadata.getFrom())) {
            log.warn("메일 거부: 블랙리스트 발신자 ({})", metadata.getFrom());
            return FilterResponse.FilterAction.REJECT;
        }
        
        // 기본적으로 승인
        return FilterResponse.FilterAction.ACCEPT;
    }
    
    /**
     * 화이트리스트 확인
     */
    private boolean isWhitelisted(String email) {
        // TODO: 데이터베이스에서 화이트리스트 조회
        List<String> whitelist = Arrays.asList(
            "@wrkth.in",
            "@trusted-partner.com"
        );
        
        return whitelist.stream()
            .anyMatch(pattern -> email.toLowerCase().contains(pattern));
    }
    
    /**
     * 블랙리스트 확인
     */
    private boolean isBlacklisted(String email) {
        // TODO: 데이터베이스에서 블랙리스트 조회
        List<String> blacklist = Arrays.asList(
            "@spam.com",
            "@blocked-domain.com"
        );
        
        return blacklist.stream()
            .anyMatch(pattern -> email.toLowerCase().contains(pattern));
    }
}