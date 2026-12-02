package com.leadflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RbacSecurityTest.TestRbacEndpoints.class)
class RbacSecurityTest {

    @TestConfiguration
    static class TestRbacEndpoints {

        @RestController
        static class ProbeController {

            @GetMapping("/api/public/ping")
            public String publicPing() {
                return "public-ok";
            }

            @GetMapping("/api/dashboard/admin/probe")
            public String adminDashboard() {
                return "admin-ok";
            }

            @GetMapping("/api/dashboard/marketing-manager/probe")
            public String marketingDashboard() {
                return "marketing-ok";
            }

            @GetMapping("/api/dashboard/campaign-manager/probe")
            public String campaignDashboard() {
                return "campaign-ok";
            }

            @GetMapping("/api/dashboard/sales-agent/probe")
            public String salesDashboard() {
                return "sales-ok";
            }

            @GetMapping("/api/dashboard/underwriter/probe")
            public String underwriterDashboard() {
                return "underwriter-ok";
            }

            @GetMapping("/api/audit-logs/probe")
            public String auditProbe() {
                return "audit-ok";
            }

            @GetMapping("/api/users/probe")
            public String usersProbe() {
                return "users-ok";
            }

            @PreAuthorize("hasAuthority('CAMPAIGN_APPROVE')")
            @GetMapping("/api/method-security/approve-probe")
            public String approveProbe() {
                return "approve-ok";
            }

            @PreAuthorize("hasRole('UNDERWRITER')")
            @GetMapping("/api/method-security/underwrite-probe")
            public String underwriteProbe() {
                return "underwrite-ok";
            }
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private com.leadflow.TestDbCleaner testDbCleaner;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private final Map<Role, String> tokensByRole = new EnumMap<>(Role.class);

    @BeforeEach
    void setUp() {
        testDbCleaner.cleanAll();
        tokensByRole.clear();

        for (Role role : Role.values()) {
            User user = new User();
            user.setFullName(role.name() + " User");
            user.setEmail(role.name().toLowerCase() + "@leadflow.test");
            user.setPasswordHash(passwordEncoder.encode("LeadFlow@123"));
            user.setRole(role);
            user.setActive(true);
            User saved = userRepository.save(user);
            tokensByRole.put(role, jwtService.generateToken(saved));
        }
    }

    @Test
    void publicRoutesAllowAnonymousAndPrivateApiRequiresJwt() throws Exception {
        mockMvc.perform(get("/api/public/ping"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/dashboard/admin/probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void enforcesUrlLevelRoleIsolationAcrossAllFiveRoles() throws Exception {
        Map<String, Role> roleDashboards = Map.of(
                "/api/dashboard/admin/probe", Role.ADMIN,
                "/api/dashboard/marketing-manager/probe", Role.MARKETING_MANAGER,
                "/api/dashboard/campaign-manager/probe", Role.CAMPAIGN_MANAGER,
                "/api/dashboard/sales-agent/probe", Role.SALES_AGENT,
                "/api/dashboard/underwriter/probe", Role.UNDERWRITER
        );

        for (Map.Entry<String, Role> entry : roleDashboards.entrySet()) {
            String path = entry.getKey();
            Role allowedRole = entry.getValue();

            mockMvc.perform(get(path)
                            .header("Authorization", "Bearer " + tokensByRole.get(allowedRole)))
                    .andExpect(status().isOk());

            for (Role deniedRole : Role.values()) {
                if (deniedRole == allowedRole) {
                    continue;
                }
                mockMvc.perform(get(path)
                                .header("Authorization", "Bearer " + tokensByRole.get(deniedRole)))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            }
        }

        for (Role role : List.of(Role.ADMIN, Role.MARKETING_MANAGER)) {
            mockMvc.perform(get("/api/users/probe")
                            .header("Authorization", "Bearer " + tokensByRole.get(role)))
                    .andExpect(status().isOk());
        }
        for (Role denied : List.of(Role.CAMPAIGN_MANAGER, Role.SALES_AGENT, Role.UNDERWRITER)) {
            mockMvc.perform(get("/api/users/probe")
                            .header("Authorization", "Bearer " + tokensByRole.get(denied)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void analyticsEndpointsReturnScopedDataOnlyToTheirMatchingRole() throws Exception {
        Map<String, Role> analyticsEndpoints = Map.of(
                "/api/analytics/admin", Role.ADMIN,
                "/api/analytics/marketing-manager", Role.MARKETING_MANAGER,
                "/api/analytics/campaign-manager", Role.CAMPAIGN_MANAGER,
                "/api/analytics/sales-agent", Role.SALES_AGENT,
                "/api/analytics/underwriter", Role.UNDERWRITER
        );

        for (Map.Entry<String, Role> entry : analyticsEndpoints.entrySet()) {
            mockMvc.perform(get(entry.getKey())
                            .header("Authorization", "Bearer " + tokensByRole.get(entry.getValue())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value(entry.getValue().name()));

            for (Role deniedRole : Role.values()) {
                if (deniedRole == entry.getValue()) {
                    continue;
                }
                mockMvc.perform(get(entry.getKey())
                                .header("Authorization", "Bearer " + tokensByRole.get(deniedRole)))
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value("FORBIDDEN"));
            }
        }
    }

    @Test
    void enforcesMethodLevelPreAuthorizeAuthoritiesAndRoles() throws Exception {
        mockMvc.perform(get("/api/method-security/approve-probe")
                        .header("Authorization", "Bearer " + tokensByRole.get(Role.MARKETING_MANAGER)))
                .andExpect(status().isOk());

        for (Role denied : List.of(Role.ADMIN, Role.CAMPAIGN_MANAGER, Role.SALES_AGENT, Role.UNDERWRITER)) {
            mockMvc.perform(get("/api/method-security/approve-probe")
                            .header("Authorization", "Bearer " + tokensByRole.get(denied)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        mockMvc.perform(get("/api/method-security/underwrite-probe")
                        .header("Authorization", "Bearer " + tokensByRole.get(Role.UNDERWRITER)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/method-security/underwrite-probe")
                        .header("Authorization", "Bearer " + tokensByRole.get(Role.SALES_AGENT)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
