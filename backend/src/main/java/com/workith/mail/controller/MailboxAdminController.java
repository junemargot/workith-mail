package com.workith.mail.controller;

import com.workith.mail.domain.entity.User;
import com.workith.mail.repository.MailboxRepository;
import com.workith.mail.service.MailboxService;
import com.workith.mail.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 메일박스 관리자 API 컨트롤러
 * 중복 메일박스 문제 진단 및 해결용
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/admin/mailboxes")
@RequiredArgsConstructor
@Tag(name = "Mailbox Admin", description = "메일박스 관리자 API")
@PreAuthorize("hasRole('ADMIN')")  // 관리자만 접근 가능
public class MailboxAdminController {
    
    private final MailboxRepository mailboxRepository;
    private final MailboxService mailboxService;
    private final UserService userService;
    
    /**
     * 중복된 시스템 메일박스 확인
     */
    @GetMapping("/duplicates")
    @Operation(summary = "중복 메일박스 확인", description = "중복된 시스템 메일박스를 확인합니다")
    public ResponseEntity<Map<String, Object>> checkDuplicateMailboxes() {
        List<Object[]> duplicates = mailboxRepository.findDuplicateSystemMailboxes();
        
        Map<String, Object> result = new HashMap<>();
        result.put("hasDuplicates", !duplicates.isEmpty());
        result.put("duplicateCount", duplicates.size());
        result.put("duplicates", duplicates);
        
        if (!duplicates.isEmpty()) {
            log.warn("중복된 시스템 메일박스 발견: {} 건", duplicates.size());
            for (Object[] duplicate : duplicates) {
                log.warn("사용자 ID: {}, 타입: {}, 개수: {}", duplicate[0], duplicate[1], duplicate[2]);
            }
        }
        
        return ResponseEntity.ok(result);
    }
    
    /**
     * 특정 사용자의 메일박스 재생성
     * 기존 메일박스를 유지하면서 누락된 것만 생성
     */
    @PostMapping("/users/{userId}/recreate")
    @Operation(summary = "메일박스 재생성", description = "특정 사용자의 누락된 메일박스를 재생성합니다")
    public ResponseEntity<Map<String, Object>> recreateUserMailboxes(@PathVariable UUID userId) {
        try {
            User user = userService.findById(userId)
                    .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));
            
            // 재생성 전 상태
            int beforeCount = mailboxRepository.findSystemMailboxesByUserId(userId).size();
            
            // 누락된 메일박스 생성
            mailboxService.createMissingDefaultMailboxes(user);
            
            // 재생성 후 상태
            int afterCount = mailboxRepository.findSystemMailboxesByUserId(userId).size();
            
            Map<String, Object> result = new HashMap<>();
            result.put("userId", userId);
            result.put("userEmail", user.getEmail());
            result.put("beforeCount", beforeCount);
            result.put("afterCount", afterCount);
            result.put("created", afterCount - beforeCount);
            result.put("success", true);
            
            log.info("메일박스 재생성 완료: 사용자={}, 생성된 메일박스={}", user.getEmail(), afterCount - beforeCount);
            
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("메일박스 재생성 실패: userId={}, error={}", userId, e.getMessage(), e);
            
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 모든 사용자의 메일박스 상태 점검
     */
    @GetMapping("/health-check")
    @Operation(summary = "메일박스 상태 점검", description = "모든 사용자의 메일박스 상태를 점검합니다")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        List<User> activeUsers = userService.findActiveUsers();
        
        int totalUsers = activeUsers.size();
        int usersWithCompleteMailboxes = 0;
        int usersWithIncompleteMailboxes = 0;
        
        for (User user : activeUsers) {
            int mailboxCount = mailboxRepository.findSystemMailboxesByUserId(user.getId()).size();
            if (mailboxCount == 4) {  // INBOX, SENT, DRAFTS, TRASH
                usersWithCompleteMailboxes++;
            } else {
                usersWithIncompleteMailboxes++;
                log.warn("불완전한 메일박스: 사용자={}, 메일박스 개수={}", user.getEmail(), mailboxCount);
            }
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("totalUsers", totalUsers);
        result.put("usersWithCompleteMailboxes", usersWithCompleteMailboxes);
        result.put("usersWithIncompleteMailboxes", usersWithIncompleteMailboxes);
        result.put("healthScore", (double) usersWithCompleteMailboxes / totalUsers * 100);
        
        return ResponseEntity.ok(result);
    }
    
    /**
     * 테스트용: 동시성 문제 재현
     * 여러 스레드에서 동시에 메일박스 생성 시도
     */
    @PostMapping("/test/concurrency/{userId}")
    @Operation(summary = "동시성 테스트", description = "동시성 문제를 테스트합니다 (개발 환경 전용)")
    public ResponseEntity<Map<String, Object>> testConcurrency(@PathVariable UUID userId) {
        if (!log.isDebugEnabled()) {
            return ResponseEntity.badRequest().body(Map.of("error", "디버그 모드에서만 사용 가능합니다"));
        }
        
        User user = userService.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다: " + userId));
        
        // 5개의 스레드에서 동시에 메일박스 생성 시도
        int threadCount = 5;
        Thread[] threads = new Thread[threadCount];
        
        for (int i = 0; i < threadCount; i++) {
            final int threadNum = i;
            threads[i] = new Thread(() -> {
                try {
                    log.debug("스레드 {} 시작: 메일박스 생성 시도", threadNum);
                    mailboxService.createMissingDefaultMailboxes(user);
                    log.debug("스레드 {} 완료", threadNum);
                } catch (Exception e) {
                    log.error("스레드 {} 실패: {}", threadNum, e.getMessage());
                }
            });
            threads[i].start();
        }
        
        // 모든 스레드 완료 대기
        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // 결과 확인
        int finalCount = mailboxRepository.findSystemMailboxesByUserId(userId).size();
        boolean hasDuplicates = finalCount > 4;
        
        Map<String, Object> result = new HashMap<>();
        result.put("threadCount", threadCount);
        result.put("finalMailboxCount", finalCount);
        result.put("expectedCount", 4);
        result.put("hasDuplicates", hasDuplicates);
        result.put("testPassed", !hasDuplicates);
        
        if (hasDuplicates) {
            log.error("동시성 테스트 실패: 중복 메일박스 생성됨. 개수={}", finalCount);
        } else {
            log.info("동시성 테스트 성공: 중복 없이 정상 생성됨");
        }
        
        return ResponseEntity.ok(result);
    }
}