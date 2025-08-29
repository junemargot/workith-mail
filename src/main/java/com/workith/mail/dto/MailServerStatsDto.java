package com.workith.mail.dto;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 메일 서버 통계 정보를 위한 DTO 클래스
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MailServerStatsDto {
    
    /**
     * 통계 생성 시간
     */
    private LocalDateTime generatedAt;
    
    /**
     * 통계 기간 시작일
     */
    private LocalDate startDate;
    
    /**
     * 통계 기간 종료일
     */
    private LocalDate endDate;
    
    /**
     * 총 사용자 수
     */
    private Long totalUsers;
    
    /**
     * 활성 사용자 수
     */
    private Long activeUsers;
    
    /**
     * 비활성 사용자 수
     */
    private Long inactiveUsers;
    
    /**
     * 오늘 로그인한 사용자 수
     */
    private Long todayLoginUsers;
    
    /**
     * 발송된 메일 수
     */
    private Long sentMessages;
    
    /**
     * 수신된 메일 수
     */
    private Long receivedMessages;
    
    /**
     * 발송된 메일 크기 (바이트)
     */
    private Long sentBytes;
    
    /**
     * 수신된 메일 크기 (바이트)
     */
    private Long receivedBytes;
    
    /**
     * 차단된 스팸 메일 수
     */
    private Long spamBlocked;
    
    /**
     * 바이러스 감염 메일 수
     */
    private Long virusDetected;
    
    /**
     * 반송된 메일 수
     */
    private Long bouncedMessages;
    
    /**
     * 거부된 메일 수
     */
    private Long rejectedMessages;
    
    /**
     * 지연된 메일 수
     */
    private Long deferredMessages;
    
    /**
     * 큐에 대기 중인 메일 수
     */
    private Long queuedMessages;
    
    /**
     * 평균 메일 크기 (바이트)
     */
    private Double avgMessageSize;
    
    /**
     * 평균 처리 시간 (밀리초)
     */
    private Double avgProcessingTime;
    
    /**
     * 시스템 가동 시간 (초)
     */
    private Long systemUptime;
    
    /**
     * CPU 사용률 (%)
     */
    private Double cpuUsage;
    
    /**
     * 메모리 사용률 (%)
     */
    private Double memoryUsage;
    
    /**
     * 디스크 사용률 (%)
     */
    private Double diskUsage;
    
    /**
     * 네트워크 입력 트래픽 (바이트)
     */
    private Long networkInBytes;
    
    /**
     * 네트워크 출력 트래픽 (바이트)
     */
    private Long networkOutBytes;
    
    /**
     * 데이터베이스 연결 수
     */
    private Integer dbConnections;
    
    /**
     * Redis 연결 수
     */
    private Integer redisConnections;
    
    /**
     * 활성 SMTP 연결 수
     */
    private Integer smtpConnections;
    
    /**
     * 활성 IMAP 연결 수
     */
    private Integer imapConnections;
    
    /**
     * 활성 POP3 연결 수
     */
    private Integer pop3Connections;
    
    /**
     * 시간별 메일 발송 통계
     */
    private Map<Integer, Long> hourlyStats;
    
    /**
     * 일별 메일 발송 통계
     */
    private Map<LocalDate, Long> dailyStats;
    
    /**
     * 도메인별 통계
     */
    private Map<String, DomainStats> domainStats;
    
    /**
     * 상위 발신자 통계
     */
    private Map<String, Long> topSenders;
    
    /**
     * 상위 수신자 통계
     */
    private Map<String, Long> topRecipients;
    
    /**
     * 스팸 점수 분포
     */
    private Map<String, Long> spamScoreDistribution;
    
    /**
     * 오류 통계
     */
    private Map<String, Long> errorStats;
    
    /**
     * 서비스 상태
     */
    private ServiceStatus serviceStatus;
    
    /**
     * 도메인별 통계 정보
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DomainStats {
        private String domain;
        private Long userCount;
        private Long sentMessages;
        private Long receivedMessages;
        private Long quotaUsed;
        private Long totalQuota;
        private Double avgQuotaUsage;
    }
    
    /**
     * 서비스 상태 정보
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ServiceStatus {
        private boolean postfixRunning;
        private boolean dovecotRunning;
        private boolean rspamdRunning;
        private boolean clamavRunning;
        private boolean opendkimRunning;
        private boolean postgresRunning;
        private boolean redisRunning;
        private boolean minioRunning;
        private LocalDateTime lastHealthCheck;
        
        /**
         * 모든 서비스가 정상 동작 중인지 확인
         */
        public boolean isAllServicesHealthy() {
            return postfixRunning && dovecotRunning && rspamdRunning && 
                   clamavRunning && opendkimRunning && postgresRunning && 
                   redisRunning && minioRunning;
        }
    }
    
    /**
     * 메일 처리 성공률 계산
     */
    public Double getSuccessRate() {
        long total = sentMessages + bouncedMessages + rejectedMessages;
        if (total == 0) return 100.0;
        return (sentMessages.doubleValue() / total) * 100.0;
    }
    
    /**
     * 스팸 차단률 계산
     */
    public Double getSpamBlockRate() {
        long total = receivedMessages + spamBlocked;
        if (total == 0) return 0.0;
        return (spamBlocked.doubleValue() / total) * 100.0;
    }
    
    /**
     * 평균 할당량 사용률 계산
     */
    public Double getAvgQuotaUsage() {
        if (domainStats == null || domainStats.isEmpty()) return 0.0;
        
        double totalUsage = domainStats.values().stream()
            .mapToDouble(stats -> stats.getAvgQuotaUsage() != null ? stats.getAvgQuotaUsage() : 0.0)
            .average()
            .orElse(0.0);
            
        return totalUsage;
    }
    
    /**
     * 시스템 건강도 점수 (0-100)
     */
    public Integer getHealthScore() {
        int score = 100;
        
        // 서비스 상태 확인 (40점)
        if (serviceStatus != null) {
            if (!serviceStatus.isAllServicesHealthy()) {
                score -= 40;
            }
        } else {
            score -= 40;
        }
        
        // CPU 사용률 확인 (20점)
        if (cpuUsage != null) {
            if (cpuUsage > 90) score -= 20;
            else if (cpuUsage > 70) score -= 10;
            else if (cpuUsage > 50) score -= 5;
        }
        
        // 메모리 사용률 확인 (20점)  
        if (memoryUsage != null) {
            if (memoryUsage > 90) score -= 20;
            else if (memoryUsage > 70) score -= 10;
            else if (memoryUsage > 50) score -= 5;
        }
        
        // 디스크 사용률 확인 (20점)
        if (diskUsage != null) {
            if (diskUsage > 95) score -= 20;
            else if (diskUsage > 85) score -= 10;
            else if (diskUsage > 70) score -= 5;
        }
        
        return Math.max(0, score);
    }
}