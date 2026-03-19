package com.schedulink.repository;

import com.schedulink.model.AvailabilityRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AvailabilityRuleRepository extends JpaRepository<AvailabilityRule, UUID> {
    List<AvailabilityRule> findByStaffMemberIdAndIsActiveTrue(UUID staffMemberId);
    void deleteByStaffMemberId(UUID staffMemberId);
}
