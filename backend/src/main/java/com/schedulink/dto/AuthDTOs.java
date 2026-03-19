package com.schedulink.dto;

import com.schedulink.model.OtpToken;
import com.schedulink.model.Provider;
import jakarta.validation.constraints.*;
import lombok.*;

import java.util.Map;
import java.util.UUID;

public class AuthDTOs {

    @Data
    public static class CustomerRegisterRequest {
        @NotBlank String name;
        @Email @NotBlank String email;
        @NotBlank String phone;
        @NotBlank @Size(min = 8) String password;
    }

    @Data
    public static class ProviderRegisterRequest {
        @NotBlank String name;
        @Email @NotBlank String email;
        @NotBlank String phone;
        @NotBlank @Size(min = 8) String password;
        @NotBlank String firmName;
        @NotBlank String address;
        @NotNull Provider.ProviderType providerType;
        String licenseNumber;
        String description;
        Map<String, Object> providerConfig;
    }

    @Data
    public static class LoginRequest {
        @Email @NotBlank String email;
        @NotBlank String password;
    }

    @Data
    public static class OtpVerifyRequest {
        @Email @NotBlank String email;
        @NotBlank @Size(min = 6, max = 6) String otp;
    }

    @Data
    public static class RefreshTokenRequest {
        @NotBlank String refreshToken;
    }

    @Data
    public static class ForgotPasswordRequest {
        @Email @NotBlank String email;
        @NotNull OtpToken.OtpPurpose purpose;
    }

    @Data
    public static class ResetPasswordRequest {
        @Email @NotBlank String email;
        @NotBlank String otp;
        @NotBlank @Size(min = 8) String newPassword;
    }

    @Data
    @Builder
    public static class AuthResponse {
        String accessToken;
        String refreshToken;
        String role;
        UUID userId;
        String name;
        String email;
        UUID providerId;
    }

    @Data
    @Builder
    public static class MessageResponse {
        String message;
        boolean success;
    }
}
