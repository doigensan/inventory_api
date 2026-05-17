package com.tmobile.inventory.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Configuration
@Profile("!disable-seed")
public class DemoUserSeeder {

    private record SeedUser(String username, String rawPassword, Set<Role> roles) {}

    private static final List<SeedUser> DEMO_USERS = List.of(
        new SeedUser("admin",   "admin-password",   EnumSet.of(Role.ADMIN, Role.MANAGER, Role.STAFF, Role.VIEWER)),
        new SeedUser("manager", "manager-password", EnumSet.of(Role.MANAGER, Role.STAFF, Role.VIEWER)),
        new SeedUser("staff",   "staff-password",   EnumSet.of(Role.STAFF, Role.VIEWER)),
        new SeedUser("viewer",  "viewer-password",  EnumSet.of(Role.VIEWER))
    );

    @Bean
    public ApplicationRunner seedDemoUsers(SeederService seederService) {
        return args -> seederService.seed(DEMO_USERS);
    }

    @Slf4j
    @Component
    @RequiredArgsConstructor
    static class SeederService {

        private final AppUserRepository repository;
        private final PasswordEncoder encoder;

        @Transactional
        public void seed(List<SeedUser> users) {
            users.stream()
                .filter(u -> !repository.existsByUsername(u.username()))
                .map(u -> AppUser.builder()
                    .username(u.username())
                    .passwordHash(encoder.encode(u.rawPassword()))
                    .enabled(true)
                    .roles(u.roles())
                    .build())
                .forEach(user -> {
                    repository.save(user);
                    log.info("Seeded demo user '{}' with roles {}", user.getUsername(), user.getRoles());
                });
        }
    }
}
