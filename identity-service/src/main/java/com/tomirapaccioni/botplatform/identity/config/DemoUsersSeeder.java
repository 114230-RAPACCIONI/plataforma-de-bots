package com.tomirapaccioni.botplatform.identity.config;

import com.tomirapaccioni.botplatform.identity.application.service.UserService;
import com.tomirapaccioni.botplatform.identity.domain.User;
import com.tomirapaccioni.botplatform.identity.domain.UserStatus;
import com.tomirapaccioni.botplatform.identity.infrastructure.integration.SubscriptionServiceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Seeder de usuarios demo para pruebas funcionales de login/planes.
 * Se ejecuta solo cuando app.seed.demo-users.enabled=true y nunca en prod/production.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Profile("!prod & !production")
@ConditionalOnProperty(prefix = "app.seed.demo-users", name = "enabled", havingValue = "true")
public class DemoUsersSeeder implements ApplicationRunner {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final SubscriptionServiceClient subscriptionServiceClient;

    private static final List<SeedUserSpec> SEED_USERS = List.of(
            new SeedUserSpec("free@test.com", "Free123", "Usuario FREE", "Bot Platform", "+1000000001", "FREE"),
            new SeedUserSpec("basic@test.com", "Basic123", "Usuario BASIC", "Bot Platform", "+1000000002", "STARTER"),
            new SeedUserSpec("premium@test.com", "Premium123", "Usuario PREMIUM", "Bot Platform", "+1000000003", "PROFESSIONAL")
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (SeedUserSpec spec : SEED_USERS) {
            User user = upsertUser(spec);
            ensureSubscriptionPlan(user, spec.plan());
        }
        log.info("Seeder de usuarios demo ejecutado. Usuarios: {}", SEED_USERS.size());
    }

    private User upsertUser(SeedUserSpec spec) {
        Optional<User> existingOpt = userService.findByEmail(spec.email());
        User user;
        if (existingOpt.isEmpty()) {
            user = userService.createUser(spec.email(), spec.rawPassword(), spec.name(), spec.company(), spec.phone());
            log.info("Usuario demo creado: {}", spec.email());
        } else {
            user = existingOpt.get();
        }

        boolean changed = false;
        if (!passwordEncoder.matches(spec.rawPassword(), user.getPasswordHash())) {
            user.setPasswordHash(passwordEncoder.encode(spec.rawPassword()));
            changed = true;
        }
        if (!Objects.equals(user.getName(), spec.name())) {
            user.setName(spec.name());
            changed = true;
        }
        if (!Objects.equals(user.getCompany(), spec.company())) {
            user.setCompany(spec.company());
            changed = true;
        }
        if (!Objects.equals(user.getPhone(), spec.phone())) {
            user.setPhone(spec.phone());
            changed = true;
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            user.setStatus(UserStatus.ACTIVE);
            changed = true;
        }
        if (user.getVerificationToken() != null) {
            user.setVerificationToken(null);
            changed = true;
        }

        if (changed) {
            user = userService.save(user);
            log.info("Usuario demo actualizado: {}", spec.email());
        }
        return user;
    }

    private void ensureSubscriptionPlan(User user, String plan) {
        boolean initialCreated = subscriptionServiceClient.createInitialSubscription(user.getId());
        if (!initialCreated) {
            log.warn("No se pudo garantizar suscripción inicial para userId={}", user.getId());
        }
        if (!"FREE".equalsIgnoreCase(plan)) {
            boolean activated = subscriptionServiceClient.activatePlan(
                    user.getId(),
                    plan,
                    "seed-" + user.getId() + "-" + plan.toLowerCase()
            );
            if (!activated) {
                log.warn("No se pudo activar plan {} para userId={}", plan, user.getId());
            }
        }
    }

    private record SeedUserSpec(String email, String rawPassword, String name, String company, String phone, String plan) {
    }
}
