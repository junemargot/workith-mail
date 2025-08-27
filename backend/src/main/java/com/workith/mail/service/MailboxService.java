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
import org.springframework.stereotype.Service;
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

    @Autowired
    public MailboxService(MailboxRepository mailboxRepository, UserRepository userRepository, MessageRepository messageRepository) {
        this.mailboxRepository = mailboxRepository;
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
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
     */
    @Transactional
    public void createDefaultMailboxesForUser(User user) {
        createDefaultMailboxes(user);
    }

    /**
     * 사용자의 기본 메일함들 생성 (회원가입 시)
     */
    @Transactional
    public void createDefaultMailboxes(User user) {
        createMissingDefaultMailboxes(user);
    }

    /**
     * 존재하지 않는 기본 메일함들만 생성
     */
    @Transactional
    public void createMissingDefaultMailboxes(User user) {
        List<Mailbox> mailboxesToCreate = new ArrayList<>();
        
        // INBOX 확인 및 생성
        if (findUserMailboxByType(user.getId(), MailboxType.INBOX).isEmpty()) {
            Mailbox inbox = Mailbox.builder()
                    .user(user)
                    .name(I18nUtils.getMessage("mailbox.inbox"))
                    .type(MailboxType.INBOX)
                    .sortOrder(1)
                    .totalCount(0)
                    .unreadCount(0)
                    .build();
            mailboxesToCreate.add(inbox);
        }

        // SENT 확인 및 생성
        if (findUserMailboxByType(user.getId(), MailboxType.SENT).isEmpty()) {
            Mailbox sent = Mailbox.builder()
                    .user(user)
                    .name(I18nUtils.getMessage("mailbox.sent"))
                    .type(MailboxType.SENT)
                    .sortOrder(2)
                    .totalCount(0)
                    .unreadCount(0)
                    .build();
            mailboxesToCreate.add(sent);
        }

        // DRAFTS 확인 및 생성
        if (findUserMailboxByType(user.getId(), MailboxType.DRAFTS).isEmpty()) {
            Mailbox drafts = Mailbox.builder()
                    .user(user)
                    .name(I18nUtils.getMessage("mailbox.drafts"))
                    .type(MailboxType.DRAFTS)
                    .sortOrder(3)
                    .totalCount(0)
                    .unreadCount(0)
                    .build();
            mailboxesToCreate.add(drafts);
        }

        // TRASH 확인 및 생성
        if (findUserMailboxByType(user.getId(), MailboxType.TRASH).isEmpty()) {
            Mailbox trash = Mailbox.builder()
                    .user(user)
                    .name(I18nUtils.getMessage("mailbox.trash"))
                    .type(MailboxType.TRASH)
                    .sortOrder(4)
                    .totalCount(0)
                    .unreadCount(0)
                    .build();
            mailboxesToCreate.add(trash);
        }

        if (!mailboxesToCreate.isEmpty()) {
            mailboxRepository.saveAll(mailboxesToCreate);
            log.info(I18nUtils.getMessage("mailbox.defaultMailboxesCreated", 
                    new Object[]{mailboxesToCreate.size(), user.getEmail()}, null));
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