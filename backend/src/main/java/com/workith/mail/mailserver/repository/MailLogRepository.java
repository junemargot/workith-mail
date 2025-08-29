package com.workith.mail.mailserver.repository;

import com.workith.mail.mailserver.entity.MailLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 메일 로그 Repository
 */
@Repository
public interface MailLogRepository extends JpaRepository<MailLog, Long> {

    Page<MailLog> findByFromAddress(String fromAddress, Pageable pageable);

    Page<MailLog> findByToAddressContaining(String toAddress, Pageable pageable);

    List<MailLog> findByStatus(String status);

    List<MailLog> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    @Query("SELECT COUNT(m) FROM MailLog m WHERE m.status = :status AND m.createdAt >= :since")
    long countByStatusSince(@Param("status") String status, @Param("since") LocalDateTime since);

    @Query("SELECT m FROM MailLog m WHERE m.messageId = :messageId")
    List<MailLog> findByMessageId(@Param("messageId") String messageId);
}