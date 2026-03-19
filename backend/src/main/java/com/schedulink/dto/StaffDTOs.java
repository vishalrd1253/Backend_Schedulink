package com.schedulink.dto;

import lombok.*;

import java.util.List;
import java.util.UUID;

public class StaffDTOs {

    @Data
    public static class CreateStaffRequest {
        String name;
        String role;
        String specialization;
        String email;
        String phone;
        List<String> specializations;
    }

    @Data
    @Builder
    public static class StaffSummary {
        UUID id;
        String name;
        String role;
        String specialization;
        String email;
        String profileImageUrl;
        List<String> specializations;
        boolean isActive;
    }
}
