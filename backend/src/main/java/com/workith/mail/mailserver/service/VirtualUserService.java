package com.workith.mail.mailserver.service;

import com.workith.mail.mailserver.entity.VirtualDomain;
import com.workith.mail.mailserver.entity.VirtualUser;
import com.workith.mail.mailserver.repository.VirtualDomainRepository;
import com.workith.mail.mailserver.repository.VirtualUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 가상 사용자 관리 서비스
 * 
 * 메일 서버의 가상 사용자를 관리하고 OAuth2 사용자와 동기화합니다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class VirtualUserService {

    private final VirtualUserRepository virtualUserRepository;
    private final VirtualDomainRepository virtualDomainRepository;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /**
     * 가상 사용자 생성
     */
    public VirtualUser createUser(String email, String password, String name) {
        log.info("가상 사용자 생성: {}", email);
        
        // 이메일에서 도메인 추출
        String domainName = extractDomain(email);
        VirtualDomain domain = virtualDomainRepository.findByDomain(domainName)
                .orElseGet(() -> createDomain(domainName));
        
        // 사용자 생성
        VirtualUser user = VirtualUser.builder()
                .email(email)
                .password(passwordEncoder.encode(password))
                .name(name)
                .domain(domain)
                .quota(1024) // 기본 1GB
                .active(true)
                .build();
        
        return virtualUserRepository.save(user);
    }

    /**
     * OAuth2 사용자와 동기화
     */
    public VirtualUser syncWithOAuth2User(String email, String name) {
        log.info("OAuth2 사용자 동기화: {}", email);
        
        return virtualUserRepository.findByEmail(email)
                .orElseGet(() -> {
                    // 랜덤 패스워드 생성 (OAuth2 사용자는 직접 로그인하지 않음)
                    String randomPassword = generateRandomPassword();
                    return createUser(email, randomPassword, name);
                });
    }

    /**
     * 사용자 활성화/비활성화
     */
    public void toggleUserActive(String email) {
        virtualUserRepository.findByEmail(email)
                .ifPresent(user -> {
                    user.toggleActive();
                    virtualUserRepository.save(user);
                    log.info("사용자 {} 활성 상태 변경: {}", email, user.isActive());
                });
    }

    /**
     * 비밀번호 변경
     */
    public void changePassword(String email, String newPassword) {
        virtualUserRepository.findByEmail(email)
                .ifPresent(user -> {
                    user.setPassword(passwordEncoder.encode(newPassword));
                    virtualUserRepository.save(user);
                    log.info("사용자 {} 비밀번호 변경 완료", email);
                });
    }

    /**
     * 할당량 변경
     */
    public void updateQuota(String email, Integer quotaMB) {
        virtualUserRepository.findByEmail(email)
                .ifPresent(user -> {
                    user.setQuota(quotaMB);
                    virtualUserRepository.save(user);
                    log.info("사용자 {} 할당량 변경: {}MB", email, quotaMB);
                });
    }

    /**
     * 마지막 로그인 시간 업데이트
     */
    public void updateLastLogin(String email) {
        virtualUserRepository.findByEmail(email)
                .ifPresent(user -> {
                    user.updateLastLogin();
                    virtualUserRepository.save(user);
                });
    }

    /**
     * 발송 카운트 증가
     */
    public void incrementSentCount(VirtualUser user) {
        // 실제 구현에서는 Redis를 사용하여 카운트 관리
        user.setDailySentCount(user.getDailySentCount() + 1);
        user.setHourlySentCount(user.getHourlySentCount() + 1);
        log.debug("사용자 {} 발송 카운트 증가: daily={}, hourly={}", 
                user.getEmail(), user.getDailySentCount(), user.getHourlySentCount());
    }

    /**
     * 사용자 검색
     */
    public Optional<VirtualUser> findByEmail(String email) {
        return virtualUserRepository.findByEmail(email);
    }

    /**
     * 도메인별 사용자 목록
     */
    public List<VirtualUser> getUsersByDomain(String domain) {
        return virtualUserRepository.findActiveUsersByDomain(domain);
    }

    /**
     * 모든 활성 사용자
     */
    public List<VirtualUser> getActiveUsers() {
        return virtualUserRepository.findByActiveTrue();
    }

    /**
     * 사용자 삭제
     */
    public void deleteUser(String email) {
        virtualUserRepository.findByEmail(email)
                .ifPresent(user -> {
                    virtualUserRepository.delete(user);
                    log.info("사용자 {} 삭제 완료", email);
                });
    }

    /**
     * 도메인 생성
     */
    private VirtualDomain createDomain(String domainName) {
        log.info("새 도메인 생성: {}", domainName);
        
        VirtualDomain domain = VirtualDomain.builder()
                .domain(domainName)
                .description("Auto-created domain")
                .active(true)
                .build();
        
        return virtualDomainRepository.save(domain);
    }

    /**
     * 이메일에서 도메인 추출
     */
    private String extractDomain(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex == -1) {
            throw new IllegalArgumentException("올바르지 않은 이메일 형식: " + email);
        }
        return email.substring(atIndex + 1);
    }

    /**
     * 랜덤 패스워드 생성
     */
    private String generateRandomPassword() {
        return java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 일일 발송 카운트 리셋 (스케줄러에서 호출)
     */
    public void resetDailyCounts() {
        log.info("모든 사용자의 일일 발송 카운트 리셋");
        // Redis를 사용한 구현 필요
    }

    /**
     * 시간당 발송 카운트 리셋 (스케줄러에서 호출)
     */
    public void resetHourlyCounts() {
        log.debug("모든 사용자의 시간당 발송 카운트 리셋");
        // Redis를 사용한 구현 필요
    }

    /**
     * 서비스 가용성 확인
     */
    public boolean isServiceAvailable() {
        try {
            // 데이터베이스 연결 확인
            long userCount = virtualUserRepository.count();
            log.debug("VirtualUser 서비스 정상: 총 사용자 수 = {}", userCount);
            return true;
        } catch (Exception e) {
            log.error("VirtualUser 서비스 오류: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 사용자 저장
     */
    public VirtualUser save(VirtualUser user) {
        log.debug("사용자 저장: {}", user.getEmail());
        return virtualUserRepository.save(user);
    }

    /**
     * 활성 사용자 목록 조회 (별칭 메서드)
     */
    public List<VirtualUser> findActiveUsers() {
        return getActiveUsers();
    }
}