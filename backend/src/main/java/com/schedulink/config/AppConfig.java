package com.schedulink.config;

import com.schedulink.model.User;
import com.schedulink.repository.SlotRepository;
import com.schedulink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// ─── Slot Expiry Job ──────────────────────────────────────────────────────────

@Component
@RequiredArgsConstructor
@Slf4j
class SlotExpiryJob {

    private final SlotRepository slotRepository;

    @Scheduled(cron = "0 */15 * * * *")
    @Transactional
    public void expireOldSlots() {
        int expired = slotRepository.expireOldSlots(LocalDateTime.now());
        if (expired > 0) log.info("Expired {} stale slots", expired);
    }
}

// ─── Default Admin Seeder ─────────────────────────────────────────────────────

@Configuration
@RequiredArgsConstructor
@Slf4j
class DataSeeder {

    private final UserRepository  userRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    CommandLineRunner seedAdmin() {
        return args -> {
            String adminEmail = "admin@schedulink.app";
            if (!userRepository.existsByEmail(adminEmail)) {
                User admin = User.builder()
                        .name("Admin")
                        .email(adminEmail)
                        .phone("9999999999")
                        .password(passwordEncoder.encode("Admin@123"))
                        .role(User.Role.ADMIN)
                        .isVerified(true)
                        .isActive(true)
                        .build();
                userRepository.save(admin);
                log.info("✅ Default admin created — email: {} | password: Admin@123", adminEmail);
                log.warn("⚠️  Change the default admin password before going to production!");
            }
        };
    }
}
