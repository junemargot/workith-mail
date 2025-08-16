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

    @Query("SELECT SUM(m.messageCount) FROM Mailbox m WHERE m.user.id = :userId")
    Long getTotalMessageCountByUserId(@Param("userId") UUID userId);

    @Query("SELECT SUM(m.unreadCount) FROM Mailbox m WHERE m.user.id = :userId")
    Long getTotalUnreadCountByUserId(@Param("userId") UUID userId);

    boolean existsByUserIdAndName(UUID userId, String name);
}