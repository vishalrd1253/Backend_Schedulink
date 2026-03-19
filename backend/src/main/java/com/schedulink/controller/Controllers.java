package com.schedulink.controller;

import com.schedulink.dto.AuthDTOs.*;
import com.schedulink.dto.BookingDTOs.*;
import com.schedulink.dto.ProviderDTOs.*;
import com.schedulink.dto.SlotDTOs.*;
import com.schedulink.dto.StaffDTOs.*;
import com.schedulink.model.Provider;
import com.schedulink.service.*;
import org.springframework.data.domain.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// ─── Auth Controller ──────────────────────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Register, verify OTP, login, and reset password")
class AuthController {

    private final AuthService authService;

    @PostMapping("/register/customer")
    @Operation(summary = "Register a customer account")
    public ResponseEntity<MessageResponse> registerCustomer(@Valid @RequestBody CustomerRegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerCustomer(req));
    }

    @PostMapping("/register/provider")
    @Operation(summary = "Register a service provider (starts as PENDING — requires admin approval)")
    public ResponseEntity<MessageResponse> registerProvider(@Valid @RequestBody ProviderRegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerProvider(req));
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Verify email OTP")
    public ResponseEntity<MessageResponse> verifyOtp(@Valid @RequestBody OtpVerifyRequest req) {
        return ResponseEntity.ok(authService.verifyOtp(req));
    }

    @PostMapping("/otp/resend")
    @Operation(summary = "Resend email OTP")
    public ResponseEntity<MessageResponse> resendOtp(@RequestParam String email) {
        return ResponseEntity.ok(authService.resendOtp(email));
    }

    @PostMapping("/login")
    @Operation(summary = "Login — returns JWT access + refresh tokens",
            description = "Copy `accessToken` and paste it in the Authorize dialog above.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Login successful"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @Content),
            @ApiResponse(responseCode = "403", description = "Not verified / pending / rejected", content = @Content)
    })
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }

    @PostMapping("/token/refresh")
    @Operation(summary = "Refresh access token")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest req) {
        return ResponseEntity.ok(authService.refreshToken(req));
    }

    @PostMapping("/password/forgot")
    @Operation(summary = "Send password reset OTP")
    public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        return ResponseEntity.ok(authService.sendForgotPasswordOtp(req));
    }

    @PostMapping("/password/reset")
    @Operation(summary = "Reset password using OTP")
    public ResponseEntity<MessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        return ResponseEntity.ok(authService.resetPassword(req));
    }
}

// ─── Provider Controller (public) ────────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
@Tag(name = "Providers", description = "Browse approved providers — no auth required")
class ProviderController {

    private final ProviderService providerService;

    @GetMapping
    @Operation(summary = "Search providers — filter by type and/or search term")
    public ResponseEntity<Page<ProviderSummary>> searchProviders(
            @RequestParam(required = false) Provider.ProviderType type,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(providerService.searchProviders(type, search, PageRequest.of(page, size)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get provider detail including staff list and rating")
    public ResponseEntity<ProviderDetail> getProvider(@PathVariable UUID id) {
        return ResponseEntity.ok(providerService.getProviderDetail(id));
    }

    @GetMapping("/{id}/slots")
    @Operation(summary = "Get available slots for a date (yyyy-MM-dd)")
    public ResponseEntity<List<SlotResponse>> getSlots(
            @PathVariable UUID id,
            @Parameter(example = "2026-04-01") @RequestParam LocalDate date) {
        return ResponseEntity.ok(providerService.getAvailableSlots(id, date));
    }
}

// ─── Provider Dashboard Controller ───────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/provider")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PROVIDER')")
@Tag(name = "Provider Dashboard", description = "Provider self-management — requires PROVIDER role JWT")
@SecurityRequirement(name = "bearerAuth")
class ProviderDashboardController {

    private final ProviderService providerService;
    private final BookingService  bookingService;

    @GetMapping("/profile")
    @Operation(summary = "Get my provider profile")
    public ResponseEntity<ProviderDetail> getProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.ok(providerService.getMyProfile(userId));
    }

    @PatchMapping("/profile")
    @Operation(summary = "Update my provider profile")
    public ResponseEntity<ProviderDetail> updateProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestBody UpdateProviderRequest req) {
        return ResponseEntity.ok(providerService.updateProfile(userId, req));
    }

    @PostMapping("/staff")
    @Operation(summary = "Add a staff member")
    public ResponseEntity<StaffSummary> addStaff(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateStaffRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(providerService.addStaff(userId, req));
    }

    @DeleteMapping("/staff/{staffId}")
    @Operation(summary = "Deactivate a staff member")
    public ResponseEntity<Void> removeStaff(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @PathVariable UUID staffId) {
        providerService.deactivateStaff(userId, staffId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/availability-rules")
    @Operation(summary = "Add an availability rule for a staff member")
    public ResponseEntity<?> addAvailabilityRule(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestBody AvailabilityRuleRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(providerService.addAvailabilityRule(userId, req));
    }

    @PostMapping("/slots/generate-direct")
    @Operation(summary = "★ Generate slots directly — no availability rules needed",
            description = """
                   **Use this endpoint.** No pre-configuration required.
                   
                   Example:
                   ```json
                   {
                     "staffMemberId": "uuid",
                     "fromDate": "2026-03-25",
                     "toDate": "2026-04-01",
                     "startTime": "09:00",
                     "endTime": "17:00",
                     "slotDurationMins": 30
                   }
                   ```
                   """)
    public ResponseEntity<List<SlotResponse>> generateSlotsDirect(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody DirectGenerateSlotsRequest req) {
        return ResponseEntity.ok(providerService.generateSlotsDirect(userId, req));
    }

    @PostMapping("/slots/generate")
    @Operation(summary = "Generate slots from availability rules (rules must exist first)")
    public ResponseEntity<List<SlotResponse>> generateSlots(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody GenerateSlotsRequest req) {
        return ResponseEntity.ok(providerService.generateSlots(userId, req));
    }

    @GetMapping("/bookings")
    @Operation(summary = "Get all bookings for my provider — includes customer details",
            description = "Returns all bookings for the logged-in provider's business, newest first. " +
                    "Each booking includes customer name, email, phone, staff member, and status.")
    public ResponseEntity<Page<BookingResponse>> getMyProviderBookings(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(bookingService.getProviderBookings(userId, PageRequest.of(page, size)));
    }
}

// ─── Booking Controller ───────────────────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings", description = "Create and manage appointments — any authenticated user")
@SecurityRequirement(name = "bearerAuth")
class BookingController {

    private final BookingService bookingService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")   // ← any logged-in user can book (customer, provider, admin)
    @Operation(summary = "Book an appointment",
            description = """
                   Any authenticated user can book an appointment.
                   The booking is stored under the calling user's ID.
                   Supply `idempotencyKey` to safely retry on network failure.
                   """)
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Booking confirmed"),
            @ApiResponse(responseCode = "409", description = "Slot already taken", content = @Content),
            @ApiResponse(responseCode = "400", description = "Slot in the past or unavailable", content = @Content)
    })
    public ResponseEntity<BookingResponse> createBooking(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateBookingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createBooking(userId, req));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Get my bookings — paginated, newest first")
    public ResponseEntity<Page<BookingResponse>> myBookings(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(bookingService.getMyBookings(userId, PageRequest.of(page, size)));
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Cancel a booking")
    public ResponseEntity<BookingResponse> cancelBooking(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @RequestBody CancelBookingRequest req) {
        return ResponseEntity.ok(bookingService.cancelBooking(userId, id, req));
    }

    @PatchMapping("/{id}/reschedule")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Reschedule a booking")
    public ResponseEntity<BookingResponse> rescheduleBooking(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @PathVariable UUID id,
            @Valid @RequestBody RescheduleRequest req) {
        return ResponseEntity.ok(bookingService.rescheduleBooking(userId, id, req));
    }
}

// ─── Admin Controller ─────────────────────────────────────────────────────────

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Platform administration — requires ADMIN role JWT")
@SecurityRequirement(name = "bearerAuth")
class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    @Operation(summary = "Platform statistics — total providers, customers, bookings")
    public ResponseEntity<AdminService.DashboardStats> getStats() {
        return ResponseEntity.ok(adminService.getDashboardStats());
    }

    @GetMapping("/providers")
    @Operation(summary = "List all providers — filter by status")
    public ResponseEntity<Page<AdminProviderView>> getProviders(
            @RequestParam(required = false) Provider.ProviderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(adminService.getAllProviders(status, PageRequest.of(page, size)));
    }

    @PatchMapping("/providers/{id}/approve")
    @Operation(summary = "Approve a provider — enables their login")
    public ResponseEntity<AdminProviderView> approve(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.approveProvider(id));
    }

    @PatchMapping("/providers/{id}/reject")
    @Operation(summary = "Reject a provider with a reason")
    public ResponseEntity<AdminProviderView> reject(
            @PathVariable UUID id,
            @RequestBody ApprovalRequest req) {
        return ResponseEntity.ok(adminService.rejectProvider(id, req));
    }

    @PatchMapping("/providers/{id}/suspend")
    @Operation(summary = "Suspend an approved provider")
    public ResponseEntity<AdminProviderView> suspend(@PathVariable UUID id) {
        return ResponseEntity.ok(adminService.suspendProvider(id));
    }
}