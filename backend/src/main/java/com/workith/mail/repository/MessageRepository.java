package com.workith.mail.repository;

import com.workith.mail.domain.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<Message, UUID> {

    // Spring Data JPA는 mailboxId를 직접 인식할 수 없으므로 @Query 사용
    @Query("SELECT m FROM Message m WHERE m.mailbox.id = :mailboxId ORDER BY m.receivedAt DESC")
    Page<Message> findByMailboxIdOrderByReceivedAtDesc(@Param("mailboxId") UUID mailboxId, Pageable pageable);
    
    @Query("SELECT m FROM Message m WHERE m.mailbox.id = :mailboxId")
    Page<Message> findByMailboxId(@Param("mailboxId") UUID mailboxId, Pageable pageable);

    Page<Message> findByUserIdOrderByReceivedAtDesc(UUID userId, Pageable pageable);

    Optional<Message> findByMessageId(String messageId);

    List<Message> findByThreadIdOrderByReceivedAtAsc(UUID threadId);

    @Query("SELECT m FROM Message m WHERE m.user.id = :userId AND m.isRead = false ORDER BY m.receivedAt DESC")
    Page<Message> findUnreadMessagesByUserId(@Param("userId") UUID userId, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.user.id = :userId AND m.isStarred = true ORDER BY m.receivedAt DESC")
    Page<Message> findStarredMessagesByUserId(@Param("userId") UUID userId, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.user.id = :userId AND " +
           "(LOWER(m.subject) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(m.bodyText) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(m.fromAddress) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY m.receivedAt DESC")
    Page<Message> searchMessages(@Param("userId") UUID userId, 
                                 @Param("keyword") String keyword, 
                                 Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.user.id = :userId AND " +
           "m.receivedAt BETWEEN :startDate AND :endDate " +
           "ORDER BY m.receivedAt DESC")
    Page<Message> findMessagesByDateRange(@Param("userId") UUID userId,
                                         @Param("startDate") LocalDateTime startDate,
                                         @Param("endDate") LocalDateTime endDate,
                                         Pageable pageable);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.user.id = :userId AND m.isRead = false")
    long countUnreadMessagesByUserId(@Param("userId") UUID userId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.mailbox.id = :mailboxId AND m.isRead = false")
    long countUnreadMessagesByMailboxId(@Param("mailboxId") UUID mailboxId);

    @Modifying
    @Query("UPDATE Message m SET m.isRead = :isRead WHERE m.id = :messageId")
    void updateReadStatus(@Param("messageId") UUID messageId, @Param("isRead") boolean isRead);

    @Modifying
    @Query("UPDATE Message m SET m.isStarred = :isStarred WHERE m.id = :messageId")
    void updateStarredStatus(@Param("messageId") UUID messageId, @Param("isStarred") boolean isStarred);

    @Modifying
    @Query("UPDATE Message m SET m.mailbox = (SELECT mb FROM Mailbox mb WHERE mb.id = :newMailboxId) WHERE m.id = :messageId")
    void moveMessageToMailbox(@Param("messageId") UUID messageId, @Param("newMailboxId") UUID newMailboxId);

    @Query("SELECT m FROM Message m WHERE m.hasAttachments = true AND m.user.id = :userId ORDER BY m.receivedAt DESC")
    Page<Message> findMessagesWithAttachmentsByUserId(@Param("userId") UUID userId, Pageable pageable);

    boolean existsByMessageId(String messageId);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.mailbox.id = :mailboxId")
    long countByMailboxId(@Param("mailboxId") UUID mailboxId);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.mailbox.id = :mailboxId")
    long countMessagesByMailboxId(@Param("mailboxId") UUID mailboxId);
}