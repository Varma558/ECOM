package com.example.Ecom_Backend.service;

import com.example.Ecom_Backend.dto.UserResponse;
import com.example.Ecom_Backend.model.User;
import com.example.Ecom_Backend.repo.UserRepo;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

@Service
public class UserSyncService {

    private static final int MAX_ATTEMPTS = 3;

    private final UserRepo userRepo;
    private final TransactionTemplate requiresNewTransaction;

    public UserSyncService(UserRepo userRepo, PlatformTransactionManager transactionManager) {
        this.userRepo = userRepo;
        this.requiresNewTransaction = new TransactionTemplate(transactionManager);
        this.requiresNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public UserResponse syncUser(Jwt jwt) {
        String sub = jwt.getSubject();
        if (sub == null || sub.isBlank()) {
            throw new IllegalArgumentException("JWT subject is required");
        }

        String normalizedEmail = normalizeEmail(jwt.getClaimAsString("email"));
        String displayName = resolveDisplayName(jwt, normalizedEmail);
        boolean emailVerified = Boolean.TRUE.equals(jwt.getClaim("email_verified"));

        DataIntegrityViolationException lastCollision = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                return requiresNewTransaction.execute(status ->
                        upsertOnce(sub, normalizedEmail, displayName, emailVerified));
            } catch (DataIntegrityViolationException ex) {
                lastCollision = ex;
            }
        }
        throw lastCollision;
    }

    private UserResponse upsertOnce(String sub, String normalizedEmail, String displayName, boolean emailVerified) {
        Optional<User> existingBySub = userRepo.findByKeycloakId(sub);
        if (existingBySub.isPresent()) {
            return updateExistingUser(existingBySub.get(), normalizedEmail, displayName);
        }

        if (normalizedEmail != null) {
            Optional<User> existingByEmail = userRepo.findByEmailIgnoreCase(normalizedEmail);
            if (existingByEmail.isPresent()) {
                User candidate = existingByEmail.get();
                if (emailVerified && candidate.getKeycloakId() == null) {
                    candidate.setKeycloakId(sub);
                    if (displayName != null) {
                        candidate.setDisplayName(displayName);
                    }
                    return UserResponse.from(userRepo.saveAndFlush(candidate));
                }
                // Never link unverified tokens or hijack another sub's email; omit conflicting email.
                return UserResponse.from(userRepo.saveAndFlush(new User(sub, null, displayName)));
            }
        }

        return UserResponse.from(userRepo.saveAndFlush(new User(sub, normalizedEmail, displayName)));
    }

    private UserResponse updateExistingUser(User user, String normalizedEmail, String displayName) {
        boolean dirty = false;

        if (displayName != null && !Objects.equals(user.getDisplayName(), displayName)) {
            user.setDisplayName(displayName);
            dirty = true;
        }

        if (normalizedEmail != null && !normalizedEmail.equalsIgnoreCase(user.getEmail())) {
            Optional<User> emailOwner = userRepo.findByEmailIgnoreCase(normalizedEmail);
            if (emailOwner.isEmpty() || Objects.equals(emailOwner.get().getId(), user.getId())) {
                user.setEmail(normalizedEmail);
                dirty = true;
            }
        }

        User saved = dirty ? userRepo.saveAndFlush(user) : user;
        return UserResponse.from(saved);
    }

    private static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim().toLowerCase(Locale.ROOT);
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String resolveDisplayName(Jwt jwt, String normalizedEmail) {
        String name = trimToNull(jwt.getClaimAsString("name"));
        if (name != null) {
            return name;
        }
        String preferredUsername = trimToNull(jwt.getClaimAsString("preferred_username"));
        if (preferredUsername != null) {
            return preferredUsername;
        }
        return normalizedEmail;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
