package com.workith.mail.mailserver.repository;

import com.workith.mail.mailserver.entity.VirtualDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 가상 도메인 Repository
 */
@Repository
public interface VirtualDomainRepository extends JpaRepository<VirtualDomain, Long> {

    Optional<VirtualDomain> findByDomain(String domain);

    boolean existsByDomain(String domain);

    /**
     * 도메인 이름으로 조회 (findByDomain과 동일)
     */
    default Optional<VirtualDomain> findByName(String name) {
        return findByDomain(name);
    }
}