package com.schedulink.service;

import com.schedulink.dto.AuthDTOs.*;
import com.schedulink.exception.AppException;
import com.schedulink.model.*;
import com.schedulink.repository.*;
import com.schedulink.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AuthService {

    private final UserRepository         userRepository;
    private final ProviderRepository     providerRepository;
    private final OtpTokenRepository     otpTokenRepository;
    private final JwtUtil                jwtUtil;
    private final PasswordEncoder        passwordEncoder;
    private final EmailService           emailService;

    public MessageResponse registerCustomer(CustomerRegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            throw new AppException("Email already in use", 409);

        User user = User.builder()
                .name(req.getName())
                .email(req.getEmail())
                .phone(req.getPhone())
                .password(passwordEncoder.encode(req.getPassword()))
                .role(User.Role.CUSTOMER)
                .isVerified(false)
                .build();
        userRepository.save(user);
        sendOtp(user.getEmail(), OtpToken.OtpPurpose.EMAIL_VERIFICATION);
        return MessageResponse.builder().success(true)
                .message("Registration successful. Check your email for OTP.").build();
    }

    public MessageResponse registerProvider(ProviderRegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            throw new AppException("Email already in use", 409);

        User user = User.builder()
                .name(req.getName())
                .email(req.getEmail())
                .phone(req.getPhone())
                .password(passwordEncoder.encode(req.getPassword()))
                .role(User.Role.PROVIDER)
                .isVerified(false)
                .build();
        userRepository.save(user);

        Provider provider = Provider.builder()
                .user(user)
                .firmName(req.getFirmName())
                .address(req.getAddress())
                .providerType(req.getProviderType())
                .licenseNumber(req.getLicenseNumber())
                .description(req.getDescription())
                .providerConfig(req.getProviderConfig())
                .status(Provider.ProviderStatus.PENDING)
                .build();
        providerRepository.save(provider);

        sendOtp(user.getEmail(), OtpToken.OtpPurpose.EMAIL_VERIFICATION);
        return MessageResponse.builder().success(true)
                .message("Registration submitted. Verify your email, then await admin approval.").build();
    }

    public MessageResponse verifyOtp(OtpVerifyRequest req) {
        OtpToken token = otpTokenRepository
                .findTopByEmailAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(
                        req.getEmail(), OtpToken.OtpPurpose.EMAIL_VERIFICATION)
                .orElseThrow(() -> new AppException("OTP not found or already used", 400));

        if (token.getExpiresAt().isBefore(LocalDateTime.now()))
            throw new AppException("OTP has expired. Request a new one.", 400);
        if (!token.getOtp().equals(req.getOtp()))
            throw new AppException("Invalid OTP", 400);

        token.setIsUsed(true);
        otpTokenRepository.save(token);

        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new AppException("User not found", 404));
        user.setIsVerified(true);
        userRepository.save(user);

        return MessageResponse.builder().success(true).message("Email verified successfully.").build();
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new AppException("Invalid email or password", 401));

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword()))
            throw new AppException("Invalid email or password", 401);
        if (!user.getIsVerified())
            throw new AppException("Please verify your email first.", 403);
        if (!user.getIsActive())
            throw new AppException("Your account has been deactivated.", 403);

        UUID providerId = null;
        if (user.getRole() == User.Role.PROVIDER) {
            Provider provider = providerRepository.findByUserId(user.getId())
                    .orElseThrow(() -> new AppException("Provider profile not found", 404));
            switch (provider.getStatus()) {
                case PENDING  -> throw new AppException("Your registration is under review. You will be notified once approved.", 403);
                case REJECTED -> throw new AppException("Your registration was not approved. Reason: " + provider.getRejectionReason(), 403);
                case SUSPENDED -> throw new AppException("Your account has been suspended. Contact support.", 403);
                default -> providerId = provider.getId();
            }
        }

        return AuthResponse.builder()
                .accessToken(jwtUtil.generateAccessToken(user))
                .refreshToken(jwtUtil.generateRefreshToken(user))
                .role(user.getRole().name())
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .providerId(providerId)
                .build();
    }

    public AuthResponse refreshToken(RefreshTokenRequest req) {
        if (!jwtUtil.isTokenValid(req.getRefreshToken()))
            throw new AppException("Invalid or expired refresh token", 401);
        UUID userId = jwtUtil.extractUserId(req.getRefreshToken());
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("User not found", 404));
        return AuthResponse.builder()
                .accessToken(jwtUtil.generateAccessToken(user))
                .refreshToken(jwtUtil.generateRefreshToken(user))
                .role(user.getRole().name())
                .userId(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .build();
    }

    public MessageResponse sendForgotPasswordOtp(ForgotPasswordRequest req) {
        if (userRepository.existsByEmail(req.getEmail()))
            sendOtp(req.getEmail(), OtpToken.OtpPurpose.PASSWORD_RESET);
        return MessageResponse.builder().success(true)
                .message("If that email exists, an OTP has been sent.").build();
    }

    public MessageResponse resetPassword(ResetPasswordRequest req) {
        OtpToken token = otpTokenRepository
                .findTopByEmailAndPurposeAndIsUsedFalseOrderByCreatedAtDesc(
                        req.getEmail(), OtpToken.OtpPurpose.PASSWORD_RESET)
                .orElseThrow(() -> new AppException("Invalid or expired OTP", 400));

        if (token.getExpiresAt().isBefore(LocalDateTime.now()) || !token.getOtp().equals(req.getOtp()))
            throw new AppException("Invalid or expired OTP", 400);

        token.setIsUsed(true);
        otpTokenRepository.save(token);

        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new AppException("User not found", 404));
        user.setPassword(passwordEncoder.encode(req.getNewPassword()));
        userRepository.save(user);

        return MessageResponse.builder().success(true).message("Password reset successfully.").build();
    }

    public MessageResponse resendOtp(String email) {
        if (!userRepository.existsByEmail(email))
            throw new AppException("Email not registered", 404);
        sendOtp(email, OtpToken.OtpPurpose.EMAIL_VERIFICATION);
        return MessageResponse.builder().success(true).message("OTP resent.").build();
    }

    private void sendOtp(String email, OtpToken.OtpPurpose purpose) {
        otpTokenRepository.invalidateAllForEmail(email, purpose);
        String code = String.format("%06d", new Random().nextInt(999999));
        OtpToken otp = OtpToken.builder()
                .email(email).otp(code).purpose(purpose)
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();
        otpTokenRepository.save(otp);
        emailService.sendOtp(email, code, purpose);
    }
}
