package com.schedulink.service;

import com.schedulink.dto.BookingDTOs.*;
import com.schedulink.exception.AppException;
import com.schedulink.model.*;
import com.schedulink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookingService {

    private final BookingRepository     bookingRepository;
    private final SlotRepository        slotRepository;
    private final ProviderRepository    providerRepository;
    private final UserRepository        userRepository;
    private final StaffMemberRepository staffMemberRepository;
    private final EmailService          emailService;

    // ─── Create ───────────────────────────────────────────────────────────────

    @Transactional
    public BookingResponse createBooking(UUID userId, CreateBookingRequest req) {
        if (req.getIdempotencyKey() != null) {
            return bookingRepository.findByIdempotencyKey(req.getIdempotencyKey())
                    .map(this::toResponse)
                    .orElseGet(() -> executeBooking(userId, req));
        }
        return executeBooking(userId, req);
    }

    @Transactional
    public BookingResponse executeBooking(UUID userId, CreateBookingRequest req) {
        // Fetch slot WITH staffMember eagerly — avoids LazyInitializationException in toResponse()
        Slot slot = slotRepository.findByIdWithStaff(req.getSlotId())
                .orElseThrow(() -> new AppException("Slot not found", 404));

        if (slot.getStatus() != Slot.SlotStatus.AVAILABLE)
            throw new AppException("This slot is no longer available", 409);
        if (slot.getStartAt().isBefore(LocalDateTime.now()))
            throw new AppException("Cannot book a slot in the past", 400);

        Provider provider = providerRepository.findById(req.getProviderId())
                .orElseThrow(() -> new AppException("Provider not found", 404));
        User customer = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("User not found", 404));

        try {
            slot.setStatus(Slot.SlotStatus.BOOKED);
            slotRepository.saveAndFlush(slot);
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException("Slot was just taken by another user. Please choose a different slot.", 409);
        }

        Booking booking = Booking.builder()
                .slot(slot).customer(customer).provider(provider)
                .serviceType(req.getServiceType()).notes(req.getNotes())
                .metadata(req.getMetadata()).idempotencyKey(req.getIdempotencyKey())
                .status(Booking.BookingStatus.CONFIRMED)
                .build();
        booking = bookingRepository.save(booking);

        try { emailService.sendBookingConfirmation(customer.getEmail(), booking, provider, slot); }
        catch (Exception ignored) {}

        return toResponse(booking);
    }

    // ─── Cancel ───────────────────────────────────────────────────────────────

    @Transactional
    public BookingResponse cancelBooking(UUID userId, UUID bookingId, CancelBookingRequest req) {
        Booking booking = bookingRepository.findByIdWithDetails(bookingId)
                .orElseThrow(() -> new AppException("Booking not found", 404));

        // Allow cancellation by the customer who booked OR the provider whose slot it is
        boolean isBookingOwner  = booking.getCustomer().getId().equals(userId);
        boolean isProviderOwner = booking.getProvider().getUser().getId().equals(userId);
        if (!isBookingOwner && !isProviderOwner)
            throw new AppException("Not authorized to cancel this booking", 403);

        if (booking.getStatus() == Booking.BookingStatus.CANCELLED)
            throw new AppException("Booking is already cancelled", 400);
        if (booking.getSlot().getStartAt().isBefore(LocalDateTime.now()))
            throw new AppException("Cannot cancel a past appointment", 400);

        booking.setStatus(Booking.BookingStatus.CANCELLED);
        booking.setCancelledAt(LocalDateTime.now());
        booking.setCancellationReason(req.getReason());

        Slot slot = booking.getSlot();
        slot.setStatus(Slot.SlotStatus.AVAILABLE);
        slotRepository.save(slot);
        bookingRepository.save(booking);

        return toResponse(booking);
    }

    // ─── Reschedule ───────────────────────────────────────────────────────────

    @Transactional
    public BookingResponse rescheduleBooking(UUID userId, UUID bookingId, RescheduleRequest req) {
        Booking booking = bookingRepository.findByIdWithDetails(bookingId)
                .orElseThrow(() -> new AppException("Booking not found", 404));

        if (!booking.getCustomer().getId().equals(userId))
            throw new AppException("Not authorized to reschedule this booking", 403);

        Slot oldSlot = booking.getSlot();
        oldSlot.setStatus(Slot.SlotStatus.AVAILABLE);
        slotRepository.save(oldSlot);

        Slot newSlot = slotRepository.findByIdWithStaff(req.getNewSlotId())
                .orElseThrow(() -> new AppException("New slot not found", 404));

        if (newSlot.getStatus() != Slot.SlotStatus.AVAILABLE) {
            oldSlot.setStatus(Slot.SlotStatus.BOOKED);
            slotRepository.save(oldSlot);
            throw new AppException("Chosen slot is not available", 409);
        }

        try {
            newSlot.setStatus(Slot.SlotStatus.BOOKED);
            slotRepository.saveAndFlush(newSlot);
        } catch (ObjectOptimisticLockingFailureException e) {
            oldSlot.setStatus(Slot.SlotStatus.BOOKED);
            slotRepository.save(oldSlot);
            throw new AppException("Slot was taken. Please choose a different slot.", 409);
        }

        booking.setSlot(newSlot);
        booking.setStatus(Booking.BookingStatus.RESCHEDULED);
        bookingRepository.save(booking);

        return toResponse(booking);
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    /** Customer view — bookings where I am the customer */
    @Transactional(readOnly = true)
    public Page<BookingResponse> getMyBookings(UUID userId, Pageable pageable) {
        return bookingRepository.findDetailedBookingsByCustomer(userId, pageable)
                .map(this::toResponse);
    }

    /** Provider view — bookings for my provider business */
    @Transactional(readOnly = true)
    public Page<BookingResponse> getProviderBookings(UUID userId, Pageable pageable) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider profile not found", 404));
        return bookingRepository.findDetailedBookingsByProvider(provider.getId(), pageable)
                .map(b -> toProviderBookingResponse(b));
    }

    /** Provider stats — upcoming booking count */
    @Transactional(readOnly = true)
    public long countUpcomingBookings(UUID userId) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider profile not found", 404));
        return bookingRepository.countUpcomingByProvider(provider.getId());
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private BookingResponse toResponse(Booking b) {
        Slot slot = b.getSlot();
        StaffMember staff = slot.getStaffMember();
        return BookingResponse.builder()
                .id(b.getId()).slotId(slot.getId())
                .startAt(slot.getStartAt()).endAt(slot.getEndAt())
                .providerName(b.getProvider().getFirmName())
                .staffName(staff != null ? staff.getName() : "")
                .providerType(b.getProvider().getProviderType())
                .address(b.getProvider().getAddress())
                .status(b.getStatus()).serviceType(b.getServiceType())
                .notes(b.getNotes()).bookedAt(b.getBookedAt())
                .build();
    }

    /** Provider view includes customer info */
    private BookingResponse toProviderBookingResponse(Booking b) {
        Slot slot = b.getSlot();
        StaffMember staff = slot.getStaffMember();
        User customer = b.getCustomer();
        return BookingResponse.builder()
                .id(b.getId()).slotId(slot.getId())
                .startAt(slot.getStartAt()).endAt(slot.getEndAt())
                .providerName(b.getProvider().getFirmName())
                .staffName(staff != null ? staff.getName() : "")
                .providerType(b.getProvider().getProviderType())
                .address(b.getProvider().getAddress())
                .status(b.getStatus()).serviceType(b.getServiceType())
                .notes(b.getNotes()).bookedAt(b.getBookedAt())
                // Customer details visible to provider
                .customerName(customer != null ? customer.getName() : "")
                .customerEmail(customer != null ? customer.getEmail() : "")
                .customerPhone(customer != null ? customer.getPhone() : "")
                .build();
    }
}