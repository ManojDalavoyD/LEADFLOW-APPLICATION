package com.leadflow.config;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent local development seeder for the 8 demo employees across all 5 roles.
 * Never active in the {@code prod} or {@code test} profiles.
 */
@Component
@Profile("local")
public class LocalDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalDemoDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;
    private final String demoPassword;

    public LocalDemoDataSeeder(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.enabled:true}") boolean seedEnabled,
            @Value("${app.seed.demo-password:LeadFlow@123}") String demoPassword
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedEnabled) {
            return;
        }

        seedUser("LeadFlow Admin", "admin@leadflow.local", "+919000000001", "ADMIN", null);
        Long mmId = seedUser("Maya MarketingHead", "marketing.manager@leadflow.local", "+919000000002", "MARKETING_MANAGER", null);
        seedUser("Underwriter Priya", "underwriter@leadflow.local", "+919000000008", "UNDERWRITER", null);

        List<SeedEmployee> departmentStaff = List.of(
                new SeedEmployee("Rohan CampaignLead", "campaign.manager1@leadflow.local", "+919000000003", "CAMPAIGN_MANAGER"),
                new SeedEmployee("Ananya CampaignLead", "campaign.manager2@leadflow.local", "+919000000004", "CAMPAIGN_MANAGER"),
                new SeedEmployee("Arjun Agent", "agent1@leadflow.local", "+919000000005", "SALES_AGENT"),
                new SeedEmployee("Sneha Agent", "agent2@leadflow.local", "+919000000006", "SALES_AGENT"),
                new SeedEmployee("Vikram Agent", "agent3@leadflow.local", "+919000000007", "SALES_AGENT")
        );

        for (SeedEmployee emp : departmentStaff) {
            seedUser(emp.fullName(), emp.email(), emp.phone(), emp.role(), mmId);
        }

        log.info("Local demo seed verified (8 employees across 5 roles)");
    }

    private Long seedUser(String fullName, String email, String phone, String role, Long managerId) {
        List<Long> existing = jdbcTemplate.query(
                "SELECT id FROM users WHERE email = ?",
                (rs, rowNum) -> rs.getLong("id"),
                email
        );
        if (!existing.isEmpty()) {
            return existing.get(0);
        }

        String encoded = passwordEncoder.encode(demoPassword);
        jdbcTemplate.update(
                "INSERT INTO users (full_name, email, password_hash, phone, role, manager_id, is_active) VALUES (?, ?, ?, ?, ?, ?, TRUE)",
                fullName, email, encoded, phone, role, managerId
        );

        return jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?",
                Long.class,
                email
        );
    }

    private record SeedEmployee(String fullName, String email, String phone, String role) {
    }
}
