package com.workith.mail.repository;

import com.workith.mail.domain.entity.Mailbox;
import com.workith.mail.domain.enums.MailboxType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MailboxRepository extends JpaRepository<Mailbox, UUID> {

    List<Mailbox> findByUserIdOrderBySortOrderAscNameAsc(UUID userId);

    List<Mailbox> findByUserIdAndTypeOrderBySortOrderAscNameAsc(UUID userId, MailboxType type);

    Optional<Mailbox> findByUserIdAndType(UUID userId, MailboxType type);

    List<Mailbox> findByParentId(UUID parentId);

    @Query("SELECT m FROM Mailbox m WHERE m.user.id = :userId AND m.parent IS NULL ORDER BY m.sortOrder ASC, m.name ASC")
    List<Mailbox> findRootMailboxesByUserId(@Param("userId") UUID userId);

    @Query("SELECT m FROM Mailbox m WHERE m.user.id = :userId AND m.type = :type")
    Optional<Mailbox> findUserMailboxByType(@Param("userId") UUID userId, @Param("type") MailboxType type);

    @Query("SELECT SUM(m.totalCount) FROM Mailbox m WHERE m.user.id = :userId")
    Long getTotalMessageCountByUserId(@Param("userId") UUID userId);

    @Query("SELECT SUM(m.unreadCount) FROM Mailbox m WHERE m.user.id = :userId")
    Long getTotalUnreadCountByUserId(@Param("userId") UUID userId);

    boolean existsByUserIdAndName(UUID userId, String name);
    
    @Query("SELECT m FROM Mailbox m WHERE m.user = :user AND m.name = :name")
    Optional<Mailbox> findByUserAndName(@Param("user") com.workith.mail.domain.entity.User user, @Param("name") String name);
    
    /**
     * 사용자의 특정 타입 메일박스 존재 여부 확인
     * UNIQUE 제약조건과 함께 사용하여 중복 방지
     */
    boolean existsByUserIdAndType(UUID userId, MailboxType type);
    
    /**
     * 사용자의 모든 시스템 메일박스 조회
     * 시스템 메일박스: INBOX, SENT, DRAFTS, TRASH
     */
    @Query("SELECT m FROM Mailbox m WHERE m.user.id = :userId AND m.type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH') ORDER BY m.sortOrder")
    List<Mailbox> findSystemMailboxesByUserId(@Param("userId") UUID userId);
    
    /**
     * 중복된 메일박스 조회 (디버깅용)
     * 같은 사용자의 같은 타입 메일박스가 여러 개인 경우
     */
    @Query("SELECT m.user.id, m.type, COUNT(m) FROM Mailbox m " +
           "WHERE m.type IN ('INBOX', 'SENT', 'DRAFTS', 'TRASH') " +
           "GROUP BY m.user.id, m.type HAVING COUNT(m) > 1")
    List<Object[]> findDuplicateSystemMailboxes();
}