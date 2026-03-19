package com.schedulink.repository;

import com.schedulink.model.StaffMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface StaffMemberRepository extends JpaRepository<StaffMember, UUID> {
    List<StaffMember> findByProviderIdAndIsActiveTrue(UUID providerId);
    List<StaffMember> findByProviderId(UUID providerId);
}
