package com.schedulink.repository;

import com.schedulink.model.Booking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BookingRepository extends JpaRepository<Booking, UUID> {

    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.slot s
        JOIN FETCH s.staffMember sm
        JOIN FETCH b.provider p
        JOIN FETCH b.customer c
        WHERE b.id = :id
        """)
    Optional<Booking> findByIdWithDetails(@Param("id") UUID id);

    Optional<Booking> findByIdempotencyKey(String idempotencyKey);

    boolean existsBySlotIdAndStatusNot(UUID slotId, Booking.BookingStatus status);

    /** Customer view — all bookings where I am the customer */
    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.slot s
        JOIN FETCH s.staffMember sm
        JOIN FETCH b.provider p
        WHERE b.customer.id = :customerId
        ORDER BY s.startAt DESC
        """)
    Page<Booking> findDetailedBookingsByCustomer(
            @Param("customerId") UUID customerId,
            Pageable pageable);

    /** Provider view — all bookings for my provider, newest slots first */
    @Query("""
        SELECT b FROM Booking b
        JOIN FETCH b.slot s
        JOIN FETCH s.staffMember sm
        JOIN FETCH b.customer c
        WHERE b.provider.id = :providerId
        ORDER BY s.startAt DESC
        """)
    Page<Booking> findDetailedBookingsByProvider(
            @Param("providerId") UUID providerId,
            Pageable pageable);

    /** Count upcoming confirmed bookings for provider dashboard stats */
    @Query("""
        SELECT COUNT(b) FROM Booking b
        WHERE b.provider.id = :providerId
        AND b.status = 'CONFIRMED'
        AND b.slot.startAt > CURRENT_TIMESTAMP
        """)
    long countUpcomingByProvider(@Param("providerId") UUID providerId);
}