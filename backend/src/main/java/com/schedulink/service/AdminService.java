package com.schedulink.service;

import com.schedulink.dto.ProviderDTOs.*;
import com.schedulink.exception.AppException;
import com.schedulink.model.*;
import com.schedulink.repository.*;
import lombok.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminService {

    private final ProviderRepository providerRepository;
    private final UserRepository     userRepository;
    private final BookingRepository  bookingRepository;
    private final EmailService       emailService;

    @Transactional(readOnly = true)
    public Page<AdminProviderView> getPendingProviders(Pageable pageable) {
        return providerRepository.findByStatus(Provider.ProviderStatus.PENDING, pageable)
                .map(this::toAdminView);
    }

    @Transactional(readOnly = true)
    public Page<AdminProviderView> getAllProviders(Provider.ProviderStatus status, Pageable pageable) {
        if (status != null)
            return providerRepository.findByStatus(status, pageable).map(this::toAdminView);
        return providerRepository.findAll(pageable).map(this::toAdminView);
    }

    public AdminProviderView approveProvider(UUID providerId) {
        Provider provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        provider.setStatus(Provider.ProviderStatus.APPROVED);
        provider.setApprovedAt(LocalDateTime.now());
        provider.getUser().setIsActive(true);
        providerRepository.save(provider);
        try { emailService.sendProviderApproval(provider.getUser().getEmail(), provider.getFirmName(), true, null); }
        catch (Exception ignored) {}
        return toAdminView(provider);
    }

    public AdminProviderView rejectProvider(UUID providerId, ApprovalRequest req) {
        Provider provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        provider.setStatus(Provider.ProviderStatus.REJECTED);
        provider.setRejectionReason(req.getRejectionReason());
        providerRepository.save(provider);
        try { emailService.sendProviderApproval(provider.getUser().getEmail(), provider.getFirmName(), false, req.getRejectionReason()); }
        catch (Exception ignored) {}
        return toAdminView(provider);
    }

    public AdminProviderView suspendProvider(UUID providerId) {
        Provider provider = providerRepository.findById(providerId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        provider.setStatus(Provider.ProviderStatus.SUSPENDED);
        providerRepository.save(provider);
        return toAdminView(provider);
    }

    @Transactional(readOnly = true)
    public DashboardStats getDashboardStats() {
        long totalProviders = providerRepository.count();
        long pendingProviders = providerRepository.countByStatus(Provider.ProviderStatus.PENDING);
        long totalUsers = userRepository.count();
        long totalBookings = bookingRepository.count();
        return DashboardStats.builder()
                .totalProviders(totalProviders)
                .pendingProviders(pendingProviders)
                .totalCustomers(totalUsers - totalProviders - 1)
                .totalBookings(totalBookings)
                .build();
    }

    private AdminProviderView toAdminView(Provider p) {
        return AdminProviderView.builder()
                .id(p.getId()).firmName(p.getFirmName())
                .userEmail(p.getUser().getEmail()).userPhone(p.getUser().getPhone())
                .providerType(p.getProviderType()).status(p.getStatus())
                .licenseNumber(p.getLicenseNumber())
                .rejectionReason(p.getRejectionReason())
                .createdAt(p.getCreatedAt()).build();
    }

    @Data @Builder
    public static class DashboardStats {
        long totalProviders;
        long pendingProviders;
        long totalCustomers;
        long totalBookings;
    }
}
