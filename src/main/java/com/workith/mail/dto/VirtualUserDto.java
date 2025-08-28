package com.workith.mail.dto;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import javax.validation.constraints.*;
import java.time.LocalDateTime;

/**
 * 가상 사용자 관리를 위한 DTO 클래스
 * 메일 서버의 가상 사용자 테이블과 연동
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VirtualUserDto {
    
    /**
     * 사용자 ID
     */
    private Long id;
    
    /**
     * 도메인 ID
     */
    @NotNull(message = "도메인 ID는 필수입니다")
    private Long domainId;
    
    /**
     * 도메인 이름
     */
    private String domainName;
    
    /**
     * 이메일 주소 (로그인 ID)
     */
    @Email(message = "유효한 이메일 주소를 입력해주세요")
    @NotBlank(message = "이메일 주소는 필수입니다")
    private String email;
    
    /**
     * 암호화된 비밀번호
     */
    @NotBlank(message = "비밀번호는 필수입니다")
    @Size(min = 8, message = "비밀번호는 최소 8자 이상이어야 합니다")
    private String password;
    
    /**
     * 비밀번호 확인 (입력용)
     */
    private String confirmPassword;
    
    /**
     * 메일박스 할당량 (바이트)
     */
    @Min(value = 1048576, message = "할당량은 최소 1MB 이상이어야 합니다")
    @Builder.Default
    private Long quota = 1073741824L; // 1GB 기본값
    
    /**
     * 사용 중인 할당량 (바이트)
     */
    @Builder.Default
    private Long usedQuota = 0L;
    
    /**
     * 활성화 상태
     */
    @Builder.Default
    private Boolean enabled = true;
    
    /**
     * 관리자 권한
     */
    @Builder.Default
    private Boolean admin = false;
    
    /**
     * 실명
     */
    @Size(max = 255, message = "실명은 255자를 초과할 수 없습니다")
    private String fullName;
    
    /**
     * 부서
     */
    @Size(max = 100, message = "부서명은 100자를 초과할 수 없습니다")
    private String department;
    
    /**
     * 전화번호
     */
    @Pattern(regexp = "^[0-9\\-\\+\\(\\)\\s]*$", message = "유효한 전화번호 형식이 아닙니다")
    private String phone;
    
    /**
     * 마지막 로그인 시간
     */
    private LocalDateTime lastLogin;
    
    /**
     * 마지막 로그인 IP
     */
    private String lastLoginIp;
    
    /**
     * 로그인 실패 횟수
     */
    @Builder.Default
    private Integer failedLoginAttempts = 0;
    
    /**
     * 계정 잠금 해제 시간
     */
    private LocalDateTime lockedUntil;
    
    /**
     * 2FA 활성화 여부
     */
    @Builder.Default
    private Boolean twoFactorEnabled = false;
    
    /**
     * 2FA 비밀키
     */
    private String twoFactorSecret;
    
    /**
     * 생성 시간
     */
    private LocalDateTime createdAt;
    
    /**
     * 수정 시간
     */
    private LocalDateTime updatedAt;
    
    /**
     * 메시지 수
     */
    @Builder.Default
    private Integer messageCount = 0;
    
    /**
     * 할당량 사용률 (%)
     */
    public Double getQuotaUsagePercent() {
        if (quota == null || quota == 0) {
            return 0.0;
        }
        return (usedQuota != null ? usedQuota.doubleValue() : 0.0) / quota.doubleValue() * 100.0;
    }
    
    /**
     * 계정 잠금 여부 확인
     */
    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now());
    }
    
    /**
     * 할당량 초과 여부 확인
     */
    public boolean isQuotaExceeded() {
        return usedQuota != null && quota != null && usedQuota > quota;
    }
    
    /**
     * 할당량 경고 여부 확인 (80% 초과)
     */
    public boolean isQuotaWarning() {
        return getQuotaUsagePercent() > 80.0;
    }
    
    /**
     * 사용자 표시명 반환
     */
    public String getDisplayName() {
        if (fullName != null && !fullName.trim().isEmpty()) {
            return fullName;
        }
        return email;
    }
    
    /**
     * 비밀번호 일치 여부 확인
     */
    public boolean isPasswordMatch() {
        return password != null && password.equals(confirmPassword);
    }
}