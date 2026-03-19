package com.schedulink.service;

import com.schedulink.dto.ProviderDTOs.*;
import com.schedulink.dto.StaffDTOs.*;
import com.schedulink.dto.SlotDTOs.*;
import com.schedulink.exception.AppException;
import com.schedulink.model.*;
import com.schedulink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ProviderService {

    private final ProviderRepository          providerRepository;
    private final StaffMemberRepository       staffMemberRepository;
    private final SlotRepository              slotRepository;
    private final AvailabilityRuleRepository  availabilityRuleRepository;
    private final ReviewRepository            reviewRepository;

    // ─── Provider Discovery ───────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Page<ProviderSummary> searchProviders(
            Provider.ProviderType type, String search, Pageable pageable) {

        boolean hasSearch = search != null && !search.isBlank();
        boolean hasType   = type != null;

        Page<Provider> page;
        if (hasType && hasSearch) {
            page = providerRepository.searchApprovedByType(type, search, pageable);
        } else if (hasType) {
            page = providerRepository.findAllApprovedByType(type, pageable);
        } else if (hasSearch) {
            page = providerRepository.searchApproved(search, pageable);
        } else {
            page = providerRepository.findAllApproved(pageable);
        }
        return page.map(this::toSummary);
    }

    @Transactional(readOnly = true)
    public ProviderDetail getProviderDetail(UUID providerId) {
        Provider p = providerRepository.findById(providerId)
                .orElseThrow(() -> new AppException("Provider not found", 404));

        List<StaffSummary> staff = staffMemberRepository
                .findByProviderIdAndIsActiveTrue(providerId)
                .stream().map(this::toStaffSummary).collect(Collectors.toList());

        Double avgRating   = reviewRepository.getAverageRatingForProvider(providerId);
        long   reviewCount = reviewRepository.findByProviderId(providerId).size();

        return ProviderDetail.builder()
                .id(p.getId()).firmName(p.getFirmName()).address(p.getAddress())
                .providerType(p.getProviderType()).status(p.getStatus())
                .profileImageUrl(p.getProfileImageUrl()).description(p.getDescription())
                .providerConfig(p.getProviderConfig()).averageRating(avgRating)
                .reviewCount(reviewCount).staffCount(staff.size()).staff(staff)
                .userEmail(p.getUser().getEmail()).userPhone(p.getUser().getPhone())
                .createdAt(p.getCreatedAt()).build();
    }

    @Transactional(readOnly = true)
    public ProviderDetail getMyProfile(UUID userId) {
        Provider p = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider profile not found", 404));
        return getProviderDetail(p.getId());
    }

    public ProviderDetail updateProfile(UUID userId, UpdateProviderRequest req) {
        Provider p = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider profile not found", 404));
        if (req.getFirmName() != null)        p.setFirmName(req.getFirmName());
        if (req.getAddress() != null)         p.setAddress(req.getAddress());
        if (req.getDescription() != null)     p.setDescription(req.getDescription());
        if (req.getProfileImageUrl() != null) p.setProfileImageUrl(req.getProfileImageUrl());
        if (req.getProviderConfig() != null)  p.setProviderConfig(req.getProviderConfig());
        providerRepository.save(p);
        return getProviderDetail(p.getId());
    }

    // ─── Staff Management ─────────────────────────────────────────────────────

    public StaffSummary addStaff(UUID userId, CreateStaffRequest req) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider profile not found", 404));
        StaffMember staff = StaffMember.builder()
                .provider(provider).name(req.getName()).role(req.getRole())
                .specialization(req.getSpecialization()).email(req.getEmail())
                .phone(req.getPhone()).specializations(req.getSpecializations())
                .isActive(true).build();
        return toStaffSummary(staffMemberRepository.save(staff));
    }

    public void deactivateStaff(UUID userId, UUID staffId) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        StaffMember staff = staffMemberRepository.findById(staffId)
                .orElseThrow(() -> new AppException("Staff not found", 404));
        if (!staff.getProvider().getId().equals(provider.getId()))
            throw new AppException("Not authorized", 403);
        staff.setIsActive(false);
        staffMemberRepository.save(staff);
    }

    // ─── Availability Rules ───────────────────────────────────────────────────

    public AvailabilityRule addAvailabilityRule(UUID userId, AvailabilityRuleRequest req) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        StaffMember staff = staffMemberRepository.findById(req.getStaffMemberId())
                .orElseThrow(() -> new AppException("Staff not found", 404));
        if (!staff.getProvider().getId().equals(provider.getId()))
            throw new AppException("Not authorized", 403);

        AvailabilityRule rule = AvailabilityRule.builder()
                .staffMember(staff)
                .dayOfWeek(req.getDayOfWeek())
                .startTime(LocalTime.parse(req.getStartTime()))
                .endTime(LocalTime.parse(req.getEndTime()))
                .slotDurationMins(req.getSlotDurationMins())
                .isActive(true)
                .build();
        return availabilityRuleRepository.save(rule);
    }

    // ─── Slot Generation ─────────────────────────────────────────────────────

    /**
     * DIRECT generation — no availability rules needed.
     * Works with just: staff, date range, start/end time, and slot duration.
     * This is the primary method used by the frontend.
     */
    public List<SlotResponse> generateSlotsDirect(UUID userId, DirectGenerateSlotsRequest req) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        StaffMember staff = staffMemberRepository.findById(req.getStaffMemberId())
                .orElseThrow(() -> new AppException("Staff member not found", 404));
        if (!staff.getProvider().getId().equals(provider.getId()))
            throw new AppException("Staff does not belong to your provider", 403);

        LocalDate from     = LocalDate.parse(req.getFromDate());
        LocalDate to       = LocalDate.parse(req.getToDate());
        LocalTime startTime = LocalTime.parse(req.getStartTime());
        LocalTime endTime   = LocalTime.parse(req.getEndTime());
        int       duration  = req.getSlotDurationMins();

        if (from.isAfter(to)) throw new AppException("fromDate must be before toDate", 400);
        if (!startTime.isBefore(endTime)) throw new AppException("startTime must be before endTime", 400);
        if (duration < 5 || duration > 480) throw new AppException("Slot duration must be 5–480 minutes", 400);

        List<Slot> generated = new ArrayList<>();
        LocalDate  current   = from;

        while (!current.isAfter(to)) {
            LocalTime cursor = startTime;
            while (cursor.plusMinutes(duration).compareTo(endTime) <= 0) {
                LocalDateTime slotStart = LocalDateTime.of(current, cursor);
                LocalDateTime slotEnd   = slotStart.plusMinutes(duration);

                // Skip if slot already exists for this staff + time
                boolean exists = slotRepository
                        .findAvailableSlots(staff.getId(), slotStart, slotEnd)
                        .stream().anyMatch(s -> s.getStartAt().equals(slotStart));

                if (!exists && slotStart.isAfter(LocalDateTime.now())) {
                    generated.add(Slot.builder()
                            .staffMember(staff)
                            .startAt(slotStart)
                            .endAt(slotEnd)
                            .status(Slot.SlotStatus.AVAILABLE)
                            .build());
                }
                cursor = cursor.plusMinutes(duration);
            }
            current = current.plusDays(1);
        }

        if (generated.isEmpty()) {
            throw new AppException(
                    "No new slots generated. Slots may already exist for this period, " +
                            "or all times are in the past.", 400);
        }

        return slotRepository.saveAll(generated).stream()
                .map(this::toSlotResponse).collect(Collectors.toList());
    }

    /**
     * Rule-based generation — uses pre-configured AvailabilityRule records.
     * Kept for API compatibility but shows a helpful error if no rules exist.
     */
    public List<SlotResponse> generateSlots(UUID userId, GenerateSlotsRequest req) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException("Provider not found", 404));
        StaffMember staff = staffMemberRepository.findById(req.getStaffMemberId())
                .orElseThrow(() -> new AppException("Staff member not found", 404));
        if (!staff.getProvider().getId().equals(provider.getId()))
            throw new AppException("Staff does not belong to your provider", 403);

        List<AvailabilityRule> rules = availabilityRuleRepository
                .findByStaffMemberIdAndIsActiveTrue(staff.getId());

        if (rules.isEmpty()) {
            throw new AppException(
                    "No availability rules found for this staff member. " +
                            "Use POST /provider/slots/generate-direct instead — it doesn't require rules.", 400);
        }

        List<Slot> generated = new ArrayList<>();
        LocalDate  current   = req.getFromDate().toLocalDate();
        LocalDate  end       = req.getToDate().toLocalDate();

        while (!current.isAfter(end)) {
            final LocalDate day = current;
            int dow = day.getDayOfWeek().getValue();
            rules.stream().filter(r -> r.getDayOfWeek().equals(dow)).forEach(rule -> {
                LocalTime cursor = rule.getStartTime();
                while (cursor.plusMinutes(rule.getSlotDurationMins())
                        .compareTo(rule.getEndTime()) <= 0) {
                    LocalDateTime slotStart = LocalDateTime.of(day, cursor);
                    LocalDateTime slotEnd   = slotStart.plusMinutes(rule.getSlotDurationMins());
                    boolean exists = slotRepository
                            .findAvailableSlots(staff.getId(), slotStart, slotEnd)
                            .stream().anyMatch(s -> s.getStartAt().equals(slotStart));
                    if (!exists) {
                        generated.add(Slot.builder()
                                .staffMember(staff).startAt(slotStart).endAt(slotEnd)
                                .status(Slot.SlotStatus.AVAILABLE).build());
                    }
                    cursor = cursor.plusMinutes(rule.getSlotDurationMins());
                }
            });
            current = current.plusDays(1);
        }

        return slotRepository.saveAll(generated).stream()
                .map(this::toSlotResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(UUID providerId, LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to   = date.plusDays(1).atStartOfDay();
        return slotRepository.findAvailableSlotsByProvider(providerId, from, to)
                .stream().map(this::toSlotResponse).collect(Collectors.toList());
    }

    // ─── Mappers ─────────────────────────────────────────────────────────────

    private ProviderSummary toSummary(Provider p) {
        return ProviderSummary.builder()
                .id(p.getId()).firmName(p.getFirmName()).address(p.getAddress())
                .providerType(p.getProviderType()).status(p.getStatus())
                .profileImageUrl(p.getProfileImageUrl()).description(p.getDescription())
                .averageRating(reviewRepository.getAverageRatingForProvider(p.getId()))
                .staffCount(staffMemberRepository.findByProviderIdAndIsActiveTrue(p.getId()).size())
                .createdAt(p.getCreatedAt()).build();
    }

    private StaffSummary toStaffSummary(StaffMember s) {
        return StaffSummary.builder()
                .id(s.getId()).name(s.getName()).role(s.getRole())
                .specialization(s.getSpecialization()).email(s.getEmail())
                .profileImageUrl(s.getProfileImageUrl())
                .specializations(s.getSpecializations()).isActive(s.getIsActive()).build();
    }

    private SlotResponse toSlotResponse(Slot s) {
        return SlotResponse.builder()
                .id(s.getId()).staffMemberId(s.getStaffMember().getId())
                .staffName(s.getStaffMember().getName())
                .startAt(s.getStartAt()).endAt(s.getEndAt())
                .status(s.getStatus()).slotType(s.getSlotType()).build();
    }
}