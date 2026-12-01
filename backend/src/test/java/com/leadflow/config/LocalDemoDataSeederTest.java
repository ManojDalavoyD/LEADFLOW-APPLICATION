package com.leadflow.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;

class LocalDemoDataSeederTest {

    @Test
    @SuppressWarnings("unchecked")
    void seedsAllEightDemoUsersWhenMissing() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        when(passwordEncoder.encode("LeadFlow@123")).thenReturn("$2a$10$encoded");
        when(jdbcTemplate.query(eq("SELECT id FROM users WHERE email = ?"), any(RowMapper.class), anyString()))
                .thenReturn(List.of());
        when(jdbcTemplate.queryForObject(eq("SELECT id FROM users WHERE email = ?"), eq(Long.class), anyString()))
                .thenReturn(2L);

        LocalDemoDataSeeder seeder = new LocalDemoDataSeeder(jdbcTemplate, passwordEncoder, true, "LeadFlow@123");
        seeder.run(new DefaultApplicationArguments());

        verify(jdbcTemplate, times(8)).update(
                eq("INSERT INTO users (full_name, email, password_hash, phone, role, manager_id, is_active) VALUES (?, ?, ?, ?, ?, ?, TRUE)"),
                any(), any(), eq("$2a$10$encoded"), any(), any(), any()
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void skipsExistingUsersAndRespectsDisabledFlag() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        LocalDemoDataSeeder disabledSeeder = new LocalDemoDataSeeder(jdbcTemplate, passwordEncoder, false, "LeadFlow@123");
        disabledSeeder.run(new DefaultApplicationArguments());
        verify(jdbcTemplate, never()).update(anyString(), any(), any(), any(), any(), any(), any());

        when(jdbcTemplate.query(eq("SELECT id FROM users WHERE email = ?"), any(RowMapper.class), anyString()))
                .thenReturn(List.of(1L));

        LocalDemoDataSeeder existingSeeder = new LocalDemoDataSeeder(jdbcTemplate, passwordEncoder, true, "LeadFlow@123");
        existingSeeder.run(new DefaultApplicationArguments());
        verify(jdbcTemplate, never()).update(anyString(), any(), any(), any(), any(), any(), any());
    }
}
