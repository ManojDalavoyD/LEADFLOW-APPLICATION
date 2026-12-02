package com.leadflow.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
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
class DashboardControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private String adminToken;
    private String marketingManagerToken;
    private String campaignManagerToken;
    private String salesAgentToken;
    private String underwriterToken;

    @BeforeEach
    void setUp() {
        User admin = ensureUser("dash.admin@leadflow.test", Role.ADMIN);
        User mm = ensureUser("dash.mm@leadflow.test", Role.MARKETING_MANAGER);
        User cm = ensureUser("dash.cm@leadflow.test", Role.CAMPAIGN_MANAGER);
        User agent = ensureUser("dash.agent@leadflow.test", Role.SALES_AGENT);
        User uw = ensureUser("dash.uw@leadflow.test", Role.UNDERWRITER);
        adminToken = jwtService.generateToken(admin);
        marketingManagerToken = jwtService.generateToken(mm);
        campaignManagerToken = jwtService.generateToken(cm);
        salesAgentToken = jwtService.generateToken(agent);
        underwriterToken = jwtService.generateToken(uw);
    }

    @Test
    void adminDashboardReturnsMetricsForAdminAndForbidsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/dashboard/admin")
                        .header("Authorization", "Bearer " + salesAgentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/admin")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").isNumber())
                .andExpect(jsonPath("$.activeUsers").isNumber())
                .andExpect(jsonPath("$.totalCampaigns").isNumber())
                .andExpect(jsonPath("$.totalLeads").isNumber())
                .andExpect(jsonPath("$.totalQuotes").isNumber())
                .andExpect(jsonPath("$.totalConversions").isNumber())
                .andExpect(jsonPath("$.recentCampaignActivity").isArray());
    }

    @Test
    void marketingManagerDashboardReturnsMetricsForMarketingManagerAndForbidsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/dashboard/marketing-manager")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/marketing-manager")
                        .header("Authorization", "Bearer " + marketingManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCampaigns").isNumber())
                .andExpect(jsonPath("$.deliveryRate").isNumber())
                .andExpect(jsonPath("$.responseRate").isNumber())
                .andExpect(jsonPath("$.agentPerformance").isArray());
    }

    @Test
    void campaignManagerDashboardReturnsMetricsForCampaignManagerAndForbidsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/dashboard/campaign-manager")
                        .header("Authorization", "Bearer " + salesAgentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/campaign-manager")
                        .header("Authorization", "Bearer " + campaignManagerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCampaigns").isNumber())
                .andExpect(jsonPath("$.campaigns").isArray())
                .andExpect(jsonPath("$.agentPerformance").isArray());
    }

    @Test
    void salesAgentDashboardReturnsPersonalMetricsForSalesAgentAndForbidsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/dashboard/sales-agent")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/sales-agent")
                        .header("Authorization", "Bearer " + salesAgentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedLeads").isNumber())
                .andExpect(jsonPath("$.quotesGenerated").isNumber())
                .andExpect(jsonPath("$.conversionRate").isNumber())
                .andExpect(jsonPath("$.recentFollowUps").isArray());
    }

    @Test
    void underwriterDashboardReturnsCountsAndHistoryForUnderwriterAndForbidsOtherRoles() throws Exception {
        mockMvc.perform(get("/api/dashboard/underwriter")
                        .header("Authorization", "Bearer " + salesAgentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dashboard/underwriter")
                        .header("Authorization", "Bearer " + underwriterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingUnderwritingCount").isNumber())
                .andExpect(jsonPath("$.approvedQuotesCount").isNumber())
                .andExpect(jsonPath("$.rejectedQuotesCount").isNumber())
                .andExpect(jsonPath("$.reviewHistory").isArray());
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " Dash User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
