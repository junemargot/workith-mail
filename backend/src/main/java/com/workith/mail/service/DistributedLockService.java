package com.workith.mail.service;

import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Redis 기반 분산 락 서비스
 * 여러 서버 인스턴스에서 동시성 제어를 위해 사용
 */
@Slf4j
@Service
public class DistributedLockService {

    private final RedissonClient redissonClient;

    @Autowired
    public DistributedLockService(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    /**
     * 분산 락을 획득하고 작업을 실행
     * 
     * @param lockKey 락 키
     * @param waitTime 락 획득 대기 시간 (초)
     * @param leaseTime 락 보유 시간 (초)
     * @param supplier 실행할 작업
     * @return 작업 실행 결과
     */
    public <T> T executeWithLock(String lockKey, long waitTime, long leaseTime, Supplier<T> supplier) {
        RLock lock = redissonClient.getLock(lockKey);
        boolean acquired = false;
        
        try {
            log.debug("분산 락 획득 시도: {}", lockKey);
            acquired = lock.tryLock(waitTime, leaseTime, TimeUnit.SECONDS);
            
            if (acquired) {
                log.debug("분산 락 획득 성공: {}", lockKey);
                return supplier.get();
            } else {
                log.warn("분산 락 획득 실패 (타임아웃): {}", lockKey);
                throw new RuntimeException("Could not acquire lock for key: " + lockKey);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("분산 락 획득 중 인터럽트 발생: {}", lockKey, e);
            throw new RuntimeException("Lock acquisition interrupted for key: " + lockKey, e);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                    log.debug("분산 락 해제: {}", lockKey);
                } catch (Exception e) {
                    log.error("분산 락 해제 실패: {}", lockKey, e);
                }
            }
        }
    }

    /**
     * 메일박스 생성을 위한 전용 락
     * 
     * @param userId 사용자 ID
     * @param mailboxType 메일박스 타입
     * @param supplier 메일박스 생성 작업
     * @return 생성된 메일박스
     */
    public <T> T executeMailboxCreationWithLock(String userId, String mailboxType, Supplier<T> supplier) {
        String lockKey = String.format("mailbox:create:%s:%s", userId, mailboxType);
        
        // 메일박스 생성은 빠르게 처리되어야 하므로 짧은 대기/보유 시간 설정
        long waitTime = 5; // 5초 대기
        long leaseTime = 10; // 10초 보유
        
        log.info("메일박스 생성 락 시도: userId={}, type={}", userId, mailboxType);
        
        try {
            return executeWithLock(lockKey, waitTime, leaseTime, supplier);
        } catch (Exception e) {
            log.error("메일박스 생성 락 실패: userId={}, type={}", userId, mailboxType, e);
            // 락 획득 실패 시에도 작업 시도 (데이터베이스 제약조건이 최종 방어선)
            return supplier.get();
        }
    }

    /**
     * 사용자 생성을 위한 전용 락
     * 
     * @param email 사용자 이메일
     * @param supplier 사용자 생성 작업
     * @return 생성된 사용자
     */
    public <T> T executeUserCreationWithLock(String email, Supplier<T> supplier) {
        String lockKey = String.format("user:create:%s", email);
        
        long waitTime = 3; // 3초 대기
        long leaseTime = 5; // 5초 보유
        
        log.info("사용자 생성 락 시도: email={}", email);
        
        try {
            return executeWithLock(lockKey, waitTime, leaseTime, supplier);
        } catch (Exception e) {
            log.error("사용자 생성 락 실패: email={}", email, e);
            // 락 획득 실패 시에도 작업 시도
            return supplier.get();
        }
    }
}