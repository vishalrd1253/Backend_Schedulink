package com.schedulink.repository;

import com.schedulink.model.Slot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SlotRepository extends JpaRepository<Slot, UUID> {

    /**
     * Fetch slot with staffMember eagerly loaded.
     * Use this whenever you need slot.getStaffMember() to avoid LazyInitializationException.
     */
    @Query("SELECT s FROM Slot s JOIN FETCH s.staffMember sm WHERE s.id = :id")
    Optional<Slot> findByIdWithStaff(@Param("id") UUID id);

    @Query("""
        SELECT s FROM Slot s
        WHERE s.staffMember.id = :staffId
        AND s.startAt >= :from
        AND s.startAt < :to
        AND s.status = 'AVAILABLE'
        ORDER BY s.startAt
        """)
    List<Slot> findAvailableSlots(
            @Param("staffId") UUID staffId,
            @Param("from")    LocalDateTime from,
            @Param("to")      LocalDateTime to);

    @Query("""
        SELECT s FROM Slot s
        JOIN FETCH s.staffMember sm
        WHERE sm.provider.id = :providerId
        AND s.startAt >= :from
        AND s.startAt < :to
        AND s.status = 'AVAILABLE'
        ORDER BY s.startAt
        """)
    List<Slot> findAvailableSlotsByProvider(
            @Param("providerId") UUID providerId,
            @Param("from")       LocalDateTime from,
            @Param("to")         LocalDateTime to);

    @Modifying
    @Query("UPDATE Slot s SET s.status = 'EXPIRED' WHERE s.endAt < :now AND s.status = 'AVAILABLE'")
    int expireOldSlots(@Param("now") LocalDateTime now);
}