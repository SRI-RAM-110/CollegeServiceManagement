package com.nec.collegeservices.config;

import com.nec.collegeservices.model.SeminarHall;
import com.nec.collegeservices.model.StationeryItem;
import com.nec.collegeservices.model.User;
import com.nec.collegeservices.repository.SeminarHallRepository;
import com.nec.collegeservices.repository.StationeryItemRepository;
import com.nec.collegeservices.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Seeds minimal synthetic test fixtures into local 'collegeservices_test' database
 * strictly when the 'isolated-test' profile is active.
 */
@Component
@Profile("isolated-test")
public class IsolatedTestDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final SeminarHallRepository seminarHallRepository;
    private final StationeryItemRepository stationeryItemRepository;
    private final PasswordEncoder passwordEncoder;

    public IsolatedTestDataSeeder(
            UserRepository userRepository,
            SeminarHallRepository seminarHallRepository,
            StationeryItemRepository stationeryItemRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.seminarHallRepository = seminarHallRepository;
        this.stationeryItemRepository = stationeryItemRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedUserIfAbsent("CSE001", "CSE Dept User", "cse001@test.nec.edu", "CSE", "DEPARTMENT_USER", List.of("DEPARTMENT_USER"), "dept123");
        seedUserIfAbsent("AO001", "AO Admin User", "ao001@test.nec.edu", "ADMIN", "AO_ADMIN", List.of("AO_ADMIN"), "admin123");
        seedUserIfAbsent("MEA001", "Meals Admin User", "mea001@test.nec.edu", "CANTEEN", "MEALS_ADMIN", List.of("MEALS_ADMIN"), "meals123");

        if (seminarHallRepository.findByHallIdIgnoreCase("SH-1").isEmpty()) {
            seminarHallRepository.save(SeminarHall.builder()
                    .hallId("SH-1")
                    .name("Seminar Hall 1")
                    .location("Main Block - Ground Floor")
                    .capacity(300)
                    .status("Available")
                    .active(true)
                    .build());
        }

        if (stationeryItemRepository.findByItemId("ST-01").isEmpty()) {
            stationeryItemRepository.save(StationeryItem.builder()
                    .itemId("ST-01")
                    .name("A4 Paper (500 sheets)")
                    .category("Paper")
                    .unit("packs")
                    .active(true)
                    .build());
        }
    }

    private void seedUserIfAbsent(
            String userId,
            String name,
            String email,
            String dept,
            String role,
            List<String> roles,
            String rawPassword) {
        if (userRepository.findByUserId(userId).isPresent()) {
            return;
        }
        userRepository.save(User.builder()
                .userId(userId)
                .name(name)
                .email(email)
                .department(dept)
                .role(role)
                .roles(roles)
                .password(passwordEncoder.encode(rawPassword))
                .mustChangePassword(false)
                .active(true)
                .build());
    }
}
