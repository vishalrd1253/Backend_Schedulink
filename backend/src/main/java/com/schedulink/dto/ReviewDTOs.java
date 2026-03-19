package com.schedulink.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

public class ReviewDTOs {

    @Data
    public static class CreateReviewRequest {
        @NotNull UUID bookingId;
        @NotNull @Min(1) @Max(5) Integer rating;
        String comment;
    }

    @Data
    @Builder
    public static class ReviewResponse {
        UUID id;
        String customerName;
        Integer rating;
        String comment;
        LocalDateTime createdAt;
    }
}
