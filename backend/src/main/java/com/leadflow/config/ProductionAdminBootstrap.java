package com.leadflow.config;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;

/**
 * Optional one-time production bootstrap for the first administrator on an empty database.
 * Credentials must be injected from a secret store and are never logged.
 */
@Component
@Profile("prod")
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
public class ProductionAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ProductionAdminBootstrap.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final String fullName;
    private final String email;
    private final String password;
    private final String phone;

    public ProductionAdminBootstrap(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${APP_BOOTSTRAP_ADMIN_NAME}") String fullName,
            @Value("${APP_BOOTSTRAP_ADMIN_EMAIL}") String email,
            @Value("${APP_BOOTSTRAP_ADMIN_PASSWORD}") String password,
            @Value("${APP_BOOTSTRAP_ADMIN_PHONE:}") String phone
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.fullName = fullName;
        this.email = email;
        this.password = password;
        this.phone = phone;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Assert.hasText(fullName, "APP_BOOTSTRAP_ADMIN_NAME must not be blank");
        Assert.hasText(email, "APP_BOOTSTRAP_ADMIN_EMAIL must not be blank");
        Assert.hasText(password, "APP_BOOTSTRAP_ADMIN_PASSWORD must not be blank");

        Integer existingUsers = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        if (existingUsers != null && existingUsers > 0) {
            log.info("Production admin bootstrap skipped because the users table is not empty");
            return;
        }

        jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash, phone, role, manager_id, is_active) " +
                        "VALUES (?, ?, ?, ?, 'ADMIN', NULL, TRUE)",
                fullName.trim(),
                email.trim().toLowerCase(Locale.ROOT),
                passwordEncoder.encode(password),
                phone.isBlank() ? null : phone.trim()
        );
        log.info("Created the initial production administrator from injected bootstrap credentials");
    }
}
