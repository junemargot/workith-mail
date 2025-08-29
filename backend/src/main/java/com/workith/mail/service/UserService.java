package com.workith.mail.service;

import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.UserRole;
import com.workith.mail.domain.enums.UserStatus;
import com.workith.mail.dto.UserDto;
import com.workith.mail.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private MailboxService mailboxService;

    @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    
    @Autowired
    public void setMailboxService(MailboxService mailboxService) {
        this.mailboxService = mailboxService;
    }

    /**
     * 이메일로 사용자 조회
     */
    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    /**
     * 사번으로 사용자 조회
     */
    public Optional<User> findByEmployeeId(String employeeId) {
        return userRepository.findByEmployeeId(employeeId);
    }

    /**
     * 사용자 ID로 조회
     */
    public Optional<User> findById(UUID id) {
        return userRepository.findById(id);
    }

    /**
     * 모든 사용자 페이징 조회
     */
    public Page<User> findAll(Pageable pageable) {
        return userRepository.findAll(pageable);
    }

    /**
     * 부서별 사용자 조회
     */
    public Page<User> findByDepartmentId(UUID departmentId, Pageable pageable) {
        return userRepository.findByDepartmentId(departmentId, pageable);
    }

    /**
     * 새 사용자 생성 (OAuth2 로그인 시)
     */
    @Transactional
    public User createUser(UserDto.Request request) {
        // 이메일 중복 체크
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException(I18nUtils.getMessage("user.emailExists", new Object[]{request.getEmail()}, null));
        }

        // 사번 중복 체크 (사번이 제공된 경우)
        if (request.getEmployeeId() != null && userRepository.existsByEmployeeId(request.getEmployeeId())) {
            throw new IllegalArgumentException(I18nUtils.getMessage("user.employeeIdExists", new Object[]{request.getEmployeeId()}, null));
        }

        User user = User.builder()
                .employeeId(request.getEmployeeId())
                .email(request.getEmail())
                .name(request.getName())
                .position(request.getPosition())
                .phone(request.getPhone())
                .avatarUrl(request.getAvatarUrl())
                .status(request.getStatus())
                .role(request.getRole())
                .build();

        // TODO: Department 설정은 별도 처리 (Department 엔티티가 필요)

        User savedUser = userRepository.save(user);
        
        // 새 사용자를 위한 기본 메일함 생성
        createDefaultMailboxesForUser(savedUser);
        log.info(I18nUtils.getMessage("user.defaultMailboxesCreated", new Object[]{savedUser.getEmail()}, null));
        
        return savedUser;
    }

    /**
     * 사용자 정보 업데이트
     */
    @Transactional
    public User updateUser(UUID userId, UserDto.Request request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("user.notFound", new Object[]{userId}, null)));

        // 이메일 변경 시 중복 체크
        if (!user.getEmail().equals(request.getEmail()) && userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException(I18nUtils.getMessage("user.emailExists", new Object[]{request.getEmail()}, null));
        }

        // 사번 변경 시 중복 체크
        if (request.getEmployeeId() != null && 
            !request.getEmployeeId().equals(user.getEmployeeId()) && 
            userRepository.existsByEmployeeId(request.getEmployeeId())) {
            throw new IllegalArgumentException(I18nUtils.getMessage("user.employeeIdExists", new Object[]{request.getEmployeeId()}, null));
        }

        user.updateProfile(
                request.getEmployeeId(),
                request.getEmail(),
                request.getName(),
                request.getDepartmentId(),
                request.getPosition(),
                request.getPhone(),
                request.getAvatarUrl(),
                request.getStatus(),
                request.getRole()
        );

        return userRepository.save(user);
    }

    /**
     * 마지막 로그인 시간 업데이트
     */
    @Transactional
    public void updateLastLoginTime(UUID userId) {
        userRepository.updateLastLoginAt(userId, LocalDateTime.now());
    }

    /**
     * 사용자 비활성화
     */
    @Transactional
    public void deactivateUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("user.notFound", new Object[]{userId}, null)));
        
        user.deactivate();
        userRepository.save(user);
    }

    /**
     * 사용자 활성화
     */
    @Transactional
    public void activateUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("user.notFound", new Object[]{userId}, null)));
        
        user.activate();
        userRepository.save(user);
    }

    /**
     * 사용자 삭제
     */
    @Transactional
    public void deleteUser(UUID userId) {
        if (!userRepository.existsById(userId)) {
            throw new IllegalArgumentException(I18nUtils.getMessage("user.notFound", new Object[]{userId}, null));
        }
        userRepository.deleteById(userId);
    }

    /**
     * 사용자 검색
     */
    public Page<User> searchUsers(String keyword, Pageable pageable) {
        return userRepository.findByNameContainingOrEmailContainingOrEmployeeIdContaining(
                keyword, keyword, keyword, pageable);
    }

    /**
     * Gmail 이메일을 Workith 도메인으로 변환
     * 예: joonsung.um@gmail.com -> joonsung.um@workith.com
     */
    private String convertToWorkithEmail(String originalEmail) {
        if (originalEmail == null || !originalEmail.contains("@")) {
            return originalEmail;
        }
        
        // Gmail 도메인을 wrkth.in으로 변경
        String[] parts = originalEmail.split("@");
        String username = parts[0];
        
        // Gmail 도메인인 경우에만 변환
        if (parts.length > 1 && (parts[1].equalsIgnoreCase("gmail.com") || 
                                 parts[1].equalsIgnoreCase("googlemail.com"))) {
            return username + "@wrkth.in";
        }
        
        // 이미 wrkth.in 도메인이거나 다른 도메인인 경우 그대로 반환
        return originalEmail;
    }
    
    /**
     * OAuth2 로그인으로부터 사용자 찾기 또는 생성
     */
    @Transactional
    public User findOrCreateUserFromOAuth(String email, String name, String picture) {
        // Gmail 이메일을 wrkth.in 도메인으로 변환
        String workithEmail = convertToWorkithEmail(email);
        String originalEmail = email; // 원본 이메일 보관 (로그용)
        
        // 먼저 wrkth.in 이메일로 검색
        Optional<User> existingUser = findByEmail(workithEmail);
        
        // wrkth.in으로 찾지 못한 경우, 원본 Gmail로도 검색 (마이그레이션 대응)
        if (!existingUser.isPresent() && !workithEmail.equals(originalEmail)) {
            existingUser = findByEmail(originalEmail);
            
            // Gmail로 찾은 경우, wrkth.in으로 업데이트
            if (existingUser.isPresent()) {
                User user = existingUser.get();
                log.info("Migrating user email from {} to {}", originalEmail, workithEmail);
                user.updateProfile(
                    user.getEmployeeId(),
                    workithEmail, // wrkth.in 이메일로 변경
                    name,
                    user.getDepartmentId(),
                    user.getPosition(),
                    user.getPhone(),
                    picture,
                    user.getStatus(),
                    user.getRole()
                );
                user.updateLastLoginAt(LocalDateTime.now());
                User savedUser = userRepository.save(user);
                ensureDefaultMailboxesExist(savedUser);
                log.info("Migrated and updated user from OAuth2: {} ({} -> {})", name, originalEmail, workithEmail);
                return savedUser;
            }
        }
        
        if (existingUser.isPresent()) {
            // 기존 사용자 정보 업데이트
            User user = existingUser.get();
            user.updateProfile(
                user.getEmployeeId(),
                workithEmail,
                name,
                user.getDepartmentId(),
                user.getPosition(),
                user.getPhone(),
                picture, // 프로필 이미지 업데이트
                user.getStatus(),
                user.getRole()
            );
            
            // 마지막 로그인 시간 업데이트
            user.updateLastLoginAt(LocalDateTime.now());
            
            User savedUser = userRepository.save(user);
            
            // 기존 사용자의 기본 메일함이 없는 경우 생성
            ensureDefaultMailboxesExist(savedUser);
            
            log.info(I18nUtils.getMessage("user.oAuthUpdate", new Object[]{name, originalEmail + " -> " + workithEmail}, null));
            return savedUser;
        } else {
            // 새 사용자 생성
            User newUser = User.builder()
                    .employeeId(generateEmployeeId()) // 자동 생성
                    .email(workithEmail) // wrkth.in 도메인 사용
                    .name(name)
                    .position(I18nUtils.getMessage("user.defaultPosition")) // 기본값
                    .avatarUrl(picture)
                    .profileImageUrl(picture)
                    .status(UserStatus.ACTIVE)
                    .role(UserRole.USER) // 기본값
                    .lastLoginAt(LocalDateTime.now())
                    .build();
            
            User savedUser = userRepository.save(newUser);
            log.info(I18nUtils.getMessage("user.oAuthCreate", new Object[]{name, originalEmail + " -> " + workithEmail}, null));
            
            // 새 사용자를 위한 기본 메일함 생성
            createDefaultMailboxesForUser(savedUser);
            log.info(I18nUtils.getMessage("user.defaultMailboxesCreated", new Object[]{workithEmail}, null));
            
            return savedUser;
        }
    }

    /**
     * OAuth2 사용자를 위한 기본 메일박스 생성
     */
    @Transactional
    public void createDefaultMailboxesForUser(User user) {
        log.info(I18nUtils.getMessage("user.createDefaultMailboxes", new Object[]{user.getName(), user.getEmail()}, null));
        
        // MailboxService를 통해 기본 메일박스 생성
        if (mailboxService != null) {
            mailboxService.createDefaultMailboxesForUser(user);
        } else {
            log.warn(I18nUtils.getMessage("user.mailboxServiceUnavailable"));
        }
    }

    /**
     * 기본 메일함들이 존재하는지 확인하고 없으면 생성
     */
    @Transactional
    public void ensureDefaultMailboxesExist(User user) {
        if (mailboxService != null) {
            log.info(I18nUtils.getMessage("user.mailboxCheck", new Object[]{user.getEmail()}, null));
            mailboxService.createMissingDefaultMailboxes(user);
        } else {
            log.warn(I18nUtils.getMessage("user.mailboxServiceUnavailableCheck"));
        }
    }

    /**
     * 사원번호 자동 생성
     */
    private String generateEmployeeId() {
        // 현재 시간을 기반으로 한 간단한 사원번호 생성
        String timestamp = String.valueOf(System.currentTimeMillis());
        return "WM" + timestamp.substring(timestamp.length() - 8);
    }

    /**
     * Entity를 DTO로 변환
     */
    public UserDto.Response toDto(User user) {
        return new UserDto.Response(
                user.getId(),
                user.getEmployeeId(),
                user.getEmail(),
                user.getName(),
                user.getDepartmentId(),
                user.getPosition(),
                user.getPhone(),
                user.getAvatarUrl(),
                user.getStatus(),
                user.getRole(),
                user.getLastLoginAt(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    /**
     * 사용자 저장
     */
    @Transactional
    public User save(User user) {
        log.debug("사용자 저장: {}", user.getEmail());
        return userRepository.save(user);
    }

    /**
     * 활성 사용자 목록 조회
     */
    public java.util.List<User> findActiveUsers() {
        return userRepository.findByStatusOrderByNameAsc(UserStatus.ACTIVE);
    }
}