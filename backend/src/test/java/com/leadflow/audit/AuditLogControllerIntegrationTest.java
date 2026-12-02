package com.leadflow.audit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditLogControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AuditService auditService;

    private String adminToken;
    private String agentToken;

    @BeforeEach
    void setUp() {
        User admin = ensureUser("audit.admin@leadflow.test", Role.ADMIN);
        User agent = ensureUser("audit.agent@leadflow.test", Role.SALES_AGENT);
        adminToken = jwtService.generateToken(admin);
        agentToken = jwtService.generateToken(agent);

        auditService.record(
                admin.getId(),
                "PRICING_RULE",
                10L,
                "RULE_TEST_LOG",
                Map.of("basePremium", 6000),
                Map.of("basePremium", 6500, "token", "should-redact"));
    }

    @Test
    void adminCanQueryAndFilterAuditLogsWhileNonAdminIsForbidden() throws Exception {
        mockMvc.perform(get("/api/audit-logs")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/audit-logs")
                        .param("entityType", "PRICING_RULE")
                        .param("action", "RULE_TEST_LOG")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].entityType").value("PRICING_RULE"))
                .andExpect(jsonPath("$.items[0].action").value("RULE_TEST_LOG"))
                .andExpect(jsonPath("$.items[0].newValues.basePremium").value(6500))
                .andExpect(jsonPath("$.items[0].newValues.token").value("[REDACTED]"));
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " Audit User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
