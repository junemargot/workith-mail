package com.workith.mail.mailserver.repository;

import com.workith.mail.mailserver.entity.VirtualAlias;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 가상 별칭 Repository
 */
@Repository
public interface VirtualAliasRepository extends JpaRepository<VirtualAlias, Long> {

    List<VirtualAlias> findBySource(String source);

    List<VirtualAlias> findByDestination(String destination);

    Optional<VirtualAlias> findBySourceAndDestination(String source, String destination);

    List<VirtualAlias> findByDomainId(Long domainId);
}