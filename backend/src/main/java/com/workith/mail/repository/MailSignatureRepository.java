package com.workith.mail.repository;

import com.workith.mail.domain.entity.MailSignature;
import com.workith.mail.domain.enums.SignatureType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MailSignatureRepository extends JpaRepository<MailSignature, UUID> {

    /**
     * 사용자별 서명 목록 조회
     */
    List<MailSignature> findByCreatedByOrderByCreatedAtDesc(UUID createdBy);

    /**
     * 사용자의 기본 서명 조회
     */
    Optional<MailSignature> findByCreatedByAndIsDefaultTrue(UUID createdBy);

    /**
     * 사용자의 특정 타입 서명 목록 조회
     */
    List<MailSignature> findByCreatedByAndSignatureTypeOrderByCreatedAtDesc(UUID createdBy, SignatureType signatureType);

    /**
     * 사용자의 특정 서명 조회
     */
    Optional<MailSignature> findByIdAndCreatedBy(UUID id, UUID createdBy);

    /**
     * 조직 서명 목록 조회
     */
    List<MailSignature> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    /**
     * 기본 서명 해제 (새로운 기본 서명 설정 전에 호출)
     */
    @Modifying
    @Query("UPDATE MailSignature ms SET ms.isDefault = false WHERE ms.createdBy = :userId AND ms.isDefault = true")
    void clearDefaultSignature(@Param("userId") UUID userId);

    /**
     * 특정 서명을 기본 서명으로 설정 (사용하지 않음 - 제약 조건 위반 방지를 위해 주석 처리)
     * @deprecated Use clearDefaultSignature() followed by save() instead
     */
    @Deprecated
    @Modifying
    @Query("UPDATE MailSignature ms SET ms.isDefault = CASE WHEN ms.id = :signatureId THEN true ELSE false END WHERE ms.createdBy = :userId")
    void setDefaultSignature(@Param("userId") UUID userId, @Param("signatureId") UUID signatureId);

    /**
     * 사용자의 서명 개수 조회
     */
    long countByCreatedBy(UUID createdBy);

    /**
     * 서명명 중복 체크
     */
    boolean existsByNameAndCreatedBy(String name, UUID createdBy);
}