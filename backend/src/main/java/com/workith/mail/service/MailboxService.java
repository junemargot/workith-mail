package com.workith.mail.service;

import com.workith.mail.common.util.I18nUtils;
import com.workith.mail.domain.entity.Mailbox;
import com.workith.mail.domain.entity.User;
import com.workith.mail.domain.enums.MailboxType;
import com.workith.mail.dto.MailboxDto;
import com.workith.mail.repository.MailboxRepository;
import com.workith.mail.repository.MessageRepository;
import com.workith.mail.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@Transactional(readOnly = true)
public class MailboxService {

    private final MailboxRepository mailboxRepository;
    private final UserRepository userRepository;
    private final MessageRepository messageRepository;
    private final DistributedLockService distributedLockService;

    @Autowired
    public MailboxService(MailboxRepository mailboxRepository, 
                         UserRepository userRepository, 
                         MessageRepository messageRepository,
                         DistributedLockService distributedLockService) {
        this.mailboxRepository = mailboxRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
        this.distributedLockService = distributedLockService;
    }

    /**
     * 사용자의 모든 메일함 조회 (계층 구조)
     */
    public List<MailboxDto.Response> getUserMailboxes(UUID userId) {
        List<Mailbox> rootMailboxes = mailboxRepository.findRootMailboxesByUserId(userId);
        List<MailboxDto.Response> result = new ArrayList<>();

        for (Mailbox mailbox : rootMailboxes) {
            MailboxDto.Response dto = toDto(mailbox, true);
            // 실시간으로 메시지 개수 계산
            updateMailboxCounts(dto);
            result.add(dto);
        }

        return result;
    }
    
    /**
     * 메일함의 메시지 개수를 실시간으로 업데이트
     */
    private void updateMailboxCounts(MailboxDto.Response dto) {
        // 메시지 개수 실시간 계산
        long totalCount = messageRepository.countMessagesByMailboxId(dto.getId());
        long unreadCount = messageRepository.countUnreadMessagesByMailboxId(dto.getId());
        
        dto.setTotalCount((int) totalCount);
        dto.setUnreadCount((int) unreadCount);
        
        // 재귀적으로 하위 메일함도 업데이트
        if (dto.getChildren() != null) {
            for (MailboxDto.Response child : dto.getChildren()) {
                updateMailboxCounts(child);
            }
        }
    }

    /**
     * 메일함 ID로 조회
     */
    public Optional<Mailbox> findById(UUID mailboxId) {
        return mailboxRepository.findById(mailboxId);
    }
    

    /**
     * 사용자의 특정 타입 메일함 조회
     */
    public Optional<Mailbox> findUserMailboxByType(UUID userId, MailboxType type) {
        return mailboxRepository.findUserMailboxByType(userId, type);
    }

    /**
     * 새 메일함 생성
     */
    @Transactional
    public Mailbox createMailbox(UUID userId, MailboxDto.Request request) {
        // 사용자 존재 확인
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("mailbox.userNotFound", new Object[]{userId}, null)));

        // 같은 이름의 메일함이 이미 있는지 확인
        if (mailboxRepository.existsByUserIdAndName(userId, request.getName())) {
            throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.nameExists", new Object[]{request.getName()}, null));
        }

        // 부모 메일함 존재 확인 (부모 ID가 제공된 경우)
        Mailbox parent = null;
        if (request.getParentId() != null) {
            parent = mailboxRepository.findById(request.getParentId())
                    .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("mailbox.parentNotFound", new Object[]{request.getParentId()}, null)));
            
            // 부모 메일함이 같은 사용자의 것인지 확인
            if (!parent.getUser().getId().equals(userId)) {
                throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.otherUserParent"));
            }
        }

        Mailbox mailbox = Mailbox.builder()
                .user(user)
                .name(request.getName())
                .type(request.getType())
                .parent(parent)
                .sortOrder(request.getSortOrder())
                .totalCount(0)
                .unreadCount(0)
                .build();

        return mailboxRepository.save(mailbox);
    }

    /**
     * 메일함 정보 업데이트
     */
    @Transactional
    public Mailbox updateMailbox(UUID mailboxId, MailboxDto.UpdateRequest request) {
        Mailbox mailbox = mailboxRepository.findById(mailboxId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("mailbox.notFound", new Object[]{mailboxId}, null)));

        // 시스템 메일함(INBOX, SENT, TRASH 등)은 이름 변경 불가
        if (!mailbox.getType().equals(MailboxType.CUSTOM) && request.getName() != null) {
            throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.systemNameChange"));
        }

        // 이름 변경 시 중복 확인
        if (request.getName() != null && !request.getName().equals(mailbox.getName())) {
            if (mailboxRepository.existsByUserIdAndName(mailbox.getUser().getId(), request.getName())) {
                throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.nameExists", new Object[]{request.getName()}, null));
            }
        }

        // 부모 메일함 변경 시 확인
        UUID currentParentId = mailbox.getParent() != null ? mailbox.getParent().getId() : null;
        if (request.getParentId() != null && !request.getParentId().equals(currentParentId)) {
            Mailbox newParent = mailboxRepository.findById(request.getParentId())
                    .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("mailbox.parentNotFound", new Object[]{request.getParentId()}, null)));
            
            // 부모 메일함이 같은 사용자의 것인지 확인
            if (!newParent.getUser().getId().equals(mailbox.getUser().getId())) {
                throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.otherUserParent"));
            }

            // 순환 참조 방지
            if (isCircularReference(mailbox.getId(), request.getParentId())) {
                throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.circularReference"));
            }

            mailbox.setParent(newParent);
        }

        // 업데이트
        if (request.getName() != null) {
            mailbox.setName(request.getName());
        }
        if (request.getSortOrder() != null) {
            mailbox.setSortOrder(request.getSortOrder());
        }

        return mailboxRepository.save(mailbox);
    }

    /**
     * 메일함 삭제
     */
    @Transactional
    public void deleteMailbox(UUID mailboxId) {
        Mailbox mailbox = mailboxRepository.findById(mailboxId)
                .orElseThrow(() -> new IllegalArgumentException(I18nUtils.getMessage("mailbox.notFound", new Object[]{mailboxId}, null)));

        // 시스템 메일함은 삭제 불가
        if (!mailbox.getType().equals(MailboxType.CUSTOM)) {
            throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.systemDelete"));
        }

        // 메시지가 있는 메일함은 삭제 불가
        if (mailbox.getTotalCount() > 0) {
            throw new IllegalArgumentException(I18nUtils.getMessage("mailbox.hasMessages"));
        }

        mailboxRepository.delete(mailbox);
    }


    /**
     * 사용자의 기본 메일함들 생성 (UserService에서 호출)
     * 분산 락을 사용하여 동시성 문제 해결
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void createDefaultMailboxesForUser(User user) {
        // 분산 락이 있으면 사용, 없으면 직접 실행
        if (distributedLockService != null) {
            distributedLockService.executeUserCreationWithLock(
                user.getEmail(),
                () -> {
                    createDefaultMailboxes(user);
                    return null;
                }
            );
        } else {
            createDefaultMailboxes(user);
        }
    }

    /**
     * 사용자의 기본 메일함들 생성 (회원가입 시)
     * SERIALIZABLE 격리 수준으로 완전한 격리 보장
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void createDefaultMailboxes(User user) {
        log.info("사용자 {} 의 기본 메일함 생성 시작", user.getEmail());
        createMissingDefaultMailboxes(user);
    }

    /**
     * 존재하지 않는 기본 메일함들만 생성
     * 데이터베이스 제약조건과 함께 다층 방어 구현
     */
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void createMissingDefaultMailboxes(User user) {
        // 각 메일박스 타입별로 개별적으로 생성 시도
        // 데이터베이스 UNIQUE 제약조건이 있으므로 중복 시 예외 발생
        // INBOX 생성
        createMailboxIfNotExists(user, MailboxType.INBOX, I18nUtils.getMessage("mailbox.inbox"), 1);

        // SENT 생성
        createMailboxIfNotExists(user, MailboxType.SENT, I18nUtils.getMessage("mailbox.sent"), 2);

        // DRAFTS 생성
        createMailboxIfNotExists(user, MailboxType.DRAFTS, I18nUtils.getMessage("mailbox.drafts"), 3);

        // TRASH 생성
        createMailboxIfNotExists(user, MailboxType.TRASH, I18nUtils.getMessage("mailbox.trash"), 4);
        
        log.info("사용자 {} 의 기본 메일함 생성 완료", user.getEmail());
    }
    
    /**
     * 개별 메일박스 생성 (중복 시 무시)
     * 데이터베이스 UNIQUE 제약조건으로 중복 방지
     */
    private void createMailboxIfNotExists(User user, MailboxType type, String name, int sortOrder) {
        // 분산 락을 사용하여 특정 사용자의 특정 타입 메일박스 생성을 원자적으로 처리
        if (distributedLockService != null) {
            distributedLockService.executeMailboxCreationWithLock(
                user.getId().toString(),
                type.toString(),
                () -> {
                    createMailboxInternal(user, type, name, sortOrder);
                    return null;
                }
            );
        } else {
            // 분산 락이 없으면 직접 생성
            createMailboxInternal(user, type, name, sortOrder);
        }
    }
    
    /**
     * 실제 메일박스 생성 로직
     */
    private void createMailboxInternal(User user, MailboxType type, String name, int sortOrder) {
        try {
            // 먼저 존재 여부 확인
            Optional<Mailbox> existing = mailboxRepository.findByUserIdAndType(user.getId(), type);
            
            if (existing.isEmpty()) {
                Mailbox mailbox = Mailbox.builder()
                        .user(user)
                        .name(name)
                        .type(type)
                        .sortOrder(sortOrder)
                        .totalCount(0)
                        .unreadCount(0)
                        .build();
                
                mailboxRepository.save(mailbox);
                log.info("메일박스 생성 성공: 사용자={}, 타입={}", user.getEmail(), type);
                
                // 생성 로그 기록 (추적용)
                logMailboxCreation(user.getId(), type, "CREATE_SUCCESS");
            } else {
                log.debug("메일박스 이미 존재: 사용자={}, 타입={}", user.getEmail(), type);
            }
        } catch (DataIntegrityViolationException e) {
            // UNIQUE 제약조건 위반 - 이미 다른 스레드/인스턴스에서 생성됨
            log.debug("메일박스 이미 생성됨 (동시성): 사용자={}, 타입={}", user.getEmail(), type);
            logMailboxCreation(user.getId(), type, "DUPLICATE_PREVENTED");
        } catch (Exception e) {
            log.error("메일박스 생성 실패: 사용자={}, 타입={}, 오류={}", 
                    user.getEmail(), type, e.getMessage(), e);
            logMailboxCreation(user.getId(), type, "CREATE_FAILED: " + e.getMessage());
            throw e;
        }
    }
    
    /**
     * 메일박스 생성 로그 기록 (문제 추적용)
     */
    private void logMailboxCreation(UUID userId, MailboxType type, String action) {
        try {
            String sql = "INSERT INTO mailbox_creation_logs (user_id, mailbox_type, action, details, created_at) " +
                        "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)";
            // 실제 구현은 JdbcTemplate 또는 별도 Repository 사용 권장
            log.debug("메일박스 생성 로그: userId={}, type={}, action={}", userId, type, action);
        } catch (Exception e) {
            log.warn("메일박스 생성 로그 기록 실패: {}", e.getMessage());
        }
    }

    /**
     * 순환 참조 체크
     */
    private boolean isCircularReference(UUID mailboxId, UUID parentId) {
        if (mailboxId.equals(parentId)) {
            return true;
        }

        Optional<Mailbox> parent = mailboxRepository.findById(parentId);
        while (parent.isPresent() && parent.get().getParent() != null) {
            if (parent.get().getParent().getId().equals(mailboxId)) {
                return true;
            }
            parent = Optional.ofNullable(parent.get().getParent());
        }

        return false;
    }

    /**
     * Entity를 DTO로 변환 (하위 메일함 포함)
     */
    public MailboxDto.Response toDto(Mailbox mailbox, boolean includeChildren) {
        MailboxDto.Response dto = new MailboxDto.Response();
        dto.setId(mailbox.getId());
        dto.setUserId(mailbox.getUser().getId());
        dto.setName(mailbox.getName());
        dto.setType(mailbox.getType());
        dto.setParentId(mailbox.getParent() != null ? mailbox.getParent().getId() : null);
        dto.setTotalCount(mailbox.getTotalCount());
        dto.setUnreadCount(mailbox.getUnreadCount());
        dto.setSortOrder(mailbox.getSortOrder());
        dto.setCreatedAt(mailbox.getCreatedAt());
        dto.setUpdatedAt(mailbox.getUpdatedAt());

        if (includeChildren) {
            List<Mailbox> children = mailboxRepository.findByParentId(mailbox.getId());
            List<MailboxDto.Response> childrenDtos = new ArrayList<>();
            for (Mailbox child : children) {
                childrenDtos.add(toDto(child, true)); // 재귀적으로 하위 메일함 포함
            }
            dto.setChildren(childrenDtos);
        }

        return dto;
    }

    /**
     * Entity를 DTO로 변환 (하위 메일함 제외)
     */
    public MailboxDto.Response toDto(Mailbox mailbox) {
        return toDto(mailbox, false);
    }
}