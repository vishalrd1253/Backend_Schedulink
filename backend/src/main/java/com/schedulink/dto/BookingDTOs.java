package com.schedulink.dto;

import com.schedulink.model.Booking;
import com.schedulink.model.Provider;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

public class BookingDTOs {

    @Data
    public static class CreateBookingRequest {
        @NotNull UUID slotId;
        @NotNull UUID providerId;
        String serviceType;
        String notes;
        Map<String, Object> metadata;
        String idempotencyKey;
    }

    @Data
    @Builder
    public static class BookingResponse {
        UUID id;
        UUID slotId;
        LocalDateTime startAt;
        LocalDateTime endAt;
        String providerName;
        String staffName;
        Provider.ProviderType providerType;
        String address;
        Booking.BookingStatus status;
        String serviceType;
        String notes;
        LocalDateTime bookedAt;
        // Customer details — only populated in provider-side responses
        String customerName;
        String customerEmail;
        String customerPhone;
    }

    @Data
    public static class CancelBookingRequest {
        String reason;
    }

    @Data
    public static class RescheduleRequest {
        @NotNull UUID newSlotId;
    }
}