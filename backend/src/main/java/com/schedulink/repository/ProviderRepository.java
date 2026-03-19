package com.schedulink.repository;

import com.schedulink.model.Provider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProviderRepository extends JpaRepository<Provider, UUID> {

    Optional<Provider> findByUserId(UUID userId);

    Page<Provider> findByStatus(Provider.ProviderStatus status, Pageable pageable);

    Page<Provider> findByProviderTypeAndStatus(
            Provider.ProviderType type,
            Provider.ProviderStatus status,
            Pageable pageable);

    // ── No-search variants (used when search param is null/blank) ────────────
    @Query("SELECT p FROM Provider p WHERE p.status = 'APPROVED' ORDER BY p.createdAt DESC")
    Page<Provider> findAllApproved(Pageable pageable);

    @Query("SELECT p FROM Provider p WHERE p.status = 'APPROVED' AND p.providerType = :type ORDER BY p.createdAt DESC")
    Page<Provider> findAllApprovedByType(@Param("type") Provider.ProviderType type, Pageable pageable);

    // ── Search variants (only called when search is non-blank) ───────────────
    @Query("""
        SELECT p FROM Provider p
        WHERE p.status = 'APPROVED'
        AND (LOWER(p.firmName) LIKE LOWER(CONCAT('%', :search, '%'))
             OR LOWER(p.address) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY p.createdAt DESC
        """)
    Page<Provider> searchApproved(@Param("search") String search, Pageable pageable);

    @Query("""
        SELECT p FROM Provider p
        WHERE p.status = 'APPROVED'
        AND p.providerType = :type
        AND (LOWER(p.firmName) LIKE LOWER(CONCAT('%', :search, '%'))
             OR LOWER(p.address) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY p.createdAt DESC
        """)
    Page<Provider> searchApprovedByType(
            @Param("type") Provider.ProviderType type,
            @Param("search") String search,
            Pageable pageable);

    long countByStatus(Provider.ProviderStatus status);
}