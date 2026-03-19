package com.schedulink.repository;

import com.schedulink.model.OtpToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OtpTokenRepository extends JpaRepository<OtpToken, UUID> {

    Optional<OtpToken> findTopByEmailAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(
            String email,
            OtpToken.OtpPurpose purpose);

    @Modifying
    @Query("UPDATE OtpToken o SET o.isUsed = true WHERE o.email = :email AND o.purpose = :purpose")
    void invalidateAllForEmail(
            @Param("email")   String email,
            @Param("purpose") OtpToken.OtpPurpose purpose);
}
