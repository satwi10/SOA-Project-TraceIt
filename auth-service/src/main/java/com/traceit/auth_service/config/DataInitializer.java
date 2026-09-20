package com.traceit.auth_service.config;

import com.traceit.auth_service.domain.User;
import com.traceit.auth_service.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Value("${admin.username:${ADMIN_USERNAME:admin}}")
    private String adminUsername;

    @Value("${admin.email:${ADMIN_EMAIL:admin@traceit.com}}")
    private String adminEmail;

    @Value("${admin.password:${ADMIN_PASSWORD:AdminPass123!}}")
    private String adminPassword;

    @Bean
    public CommandLineRunner seedAdminUser(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            boolean adminExists = userRepository.findAll().stream()
                    .anyMatch(u -> "ROLE_ADMIN".equalsIgnoreCase(u.getRole()) || "ADMIN".equalsIgnoreCase(u.getRole()));

            if (!adminExists) {
                log.info("No system administrator found. Initializing seeded ADMIN account for username: {}", adminUsername);
                User admin = new User(
                        adminUsername,
                        adminEmail,
                        passwordEncoder.encode(adminPassword),
                        "ROLE_ADMIN"
                );
                userRepository.save(admin);
                log.info("Seeded administrator account created successfully: [username={}, email={}, role=ROLE_ADMIN]", adminUsername, adminEmail);
            } else {
                log.info("System administrator account verified in database. Skipping initialization.");
            }
        };
    }
}
