package com.workith.mail.repository;

import com.workith.mail.domain.entity.Notification;
import com.workith.mail.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    /**
     * 사용자의 알림 목록을 생성일 내림차순으로 조회
     */
    Page<Notification> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    /**
     * 사용자의 읽지 않은 알림 개수 조회
     */
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.user = :user AND n.isRead = false")
    Long countUnreadByUser(@Param("user") User user);

    /**
     * 사용자의 읽지 않은 알림 목록 조회
     */
    @Query("SELECT n FROM Notification n WHERE n.user = :user AND n.isRead = false ORDER BY n.createdAt DESC")
    Page<Notification> findUnreadByUser(@Param("user") User user, Pageable pageable);

    /**
     * 사용자의 특정 타입 알림 삭제
     */
    void deleteByUserAndReferenceIdAndReferenceType(User user, String referenceId, String referenceType);
}