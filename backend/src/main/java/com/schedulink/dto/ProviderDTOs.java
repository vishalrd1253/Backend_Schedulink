package com.schedulink.dto;

import com.schedulink.model.Provider;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ProviderDTOs {

    @Data
    @Builder
    public static class ProviderSummary {
        UUID id;
        String firmName;
        String address;
        Provider.ProviderType providerType;
        Provider.ProviderStatus status;
        String profileImageUrl;
        String description;
        Double averageRating;
        long reviewCount;
        int staffCount;
        LocalDateTime createdAt;
    }

    @Data
    @Builder
    public static class ProviderDetail {
        UUID id;
        String firmName;
        String address;
        Provider.ProviderType providerType;
        Provider.ProviderStatus status;
        String profileImageUrl;
        String description;
        Double averageRating;
        long reviewCount;
        int staffCount;
        LocalDateTime createdAt;
        Map<String, Object> providerConfig;
        List<StaffDTOs.StaffSummary> staff;
        String userEmail;
        String userPhone;
    }

    @Data
    public static class UpdateProviderRequest {
        String firmName;
        String address;
        String description;
        String profileImageUrl;
        Map<String, Object> providerConfig;
    }

    @Data
    @Builder
    public static class AdminProviderView {
        UUID id;
        String firmName;
        String userEmail;
        String userPhone;
        Provider.ProviderType providerType;
        Provider.ProviderStatus status;
        String licenseNumber;
        String rejectionReason;
        LocalDateTime createdAt;
    }

    @Data
    public static class ApprovalRequest {
        String rejectionReason;
    }
}
