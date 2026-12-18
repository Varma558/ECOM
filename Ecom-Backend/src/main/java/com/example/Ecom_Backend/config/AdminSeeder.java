package com.example.Ecom_Backend.config;

import com.example.Ecom_Backend.model.Role;
import com.example.Ecom_Backend.model.User;
import com.example.Ecom_Backend.repo.UserRepo;
import com.example.Ecom_Backend.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminSeeder implements ApplicationRunner {

    private final UserRepo userRepo;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminSeeder(
            UserRepo userRepo,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword
    ) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) {
            return;
        }
        if (userRepo.existsByRole(Role.ADMIN)) {
            return;
        }
        String normalizedEmail = AuthService.normalizeEmail(adminEmail);
        if (userRepo.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        userRepo.save(new User(normalizedEmail, passwordEncoder.encode(adminPassword), Role.ADMIN));
    }
}
