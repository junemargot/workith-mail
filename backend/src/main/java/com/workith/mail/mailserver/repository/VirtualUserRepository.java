package com.workith.mail.mailserver.repository;

import com.workith.mail.mailserver.entity.VirtualUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 가상 사용자 Repository
 */
@Repository
public interface VirtualUserRepository extends JpaRepository<VirtualUser, Long> {

    Optional<VirtualUser> findByEmail(String email);

    List<VirtualUser> findByDomainId(Long domainId);

    List<VirtualUser> findByActiveTrue();

    @Query("SELECT u FROM VirtualUser u WHERE u.domain.domain = :domain AND u.active = true")
    List<VirtualUser> findActiveUsersByDomain(@Param("domain") String domain);

    boolean existsByEmail(String email);

    @Query("SELECT COUNT(u) FROM VirtualUser u WHERE u.domain.id = :domainId")
    long countByDomainId(@Param("domainId") Long domainId);
}