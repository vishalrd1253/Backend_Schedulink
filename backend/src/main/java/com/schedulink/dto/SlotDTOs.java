package com.schedulink.dto;

import com.schedulink.model.Slot;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

public class SlotDTOs {

    @Data
    @Builder
    public static class SlotResponse {
        UUID id;
        UUID staffMemberId;
        String staffName;
        LocalDateTime startAt;
        LocalDateTime endAt;
        Slot.SlotStatus status;
        Slot.SlotType slotType;
    }

    /** Original rule-based generator — kept for compatibility */
    @Data
    public static class GenerateSlotsRequest {
        @NotNull UUID staffMemberId;
        @NotNull LocalDateTime fromDate;
        @NotNull LocalDateTime toDate;
    }

    /**
     * Direct slot generator — no rules required.
     * Generates slots between startTime and endTime for every day
     * in the date range, with the given duration between slots.
     */
    @Data
    public static class DirectGenerateSlotsRequest {
        @NotNull UUID staffMemberId;
        /** First day to generate slots for (yyyy-MM-dd) */
        @NotNull String fromDate;
        /** Last day to generate slots for (yyyy-MM-dd) */
        @NotNull String toDate;
        /** Daily work start time, e.g. "09:00" */
        @NotNull String startTime;
        /** Daily work end time, e.g. "17:00" */
        @NotNull String endTime;
        /** Slot duration in minutes, e.g. 30 */
        @NotNull Integer slotDurationMins;
    }

    @Data
    public static class AvailabilityRuleRequest {
        @NotNull UUID staffMemberId;
        @NotNull Integer dayOfWeek;   // 1=Monday … 7=Sunday
        @NotNull String startTime;    // "09:00"
        @NotNull String endTime;      // "17:00"
        @NotNull Integer slotDurationMins;
    }
}