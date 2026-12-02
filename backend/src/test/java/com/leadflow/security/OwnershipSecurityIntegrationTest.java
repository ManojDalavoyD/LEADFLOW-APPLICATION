package com.leadflow.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(OwnershipSecurityIntegrationTest.TestOwnershipEndpoints.class)
class OwnershipSecurityIntegrationTest {

    @TestConfiguration
    static class TestOwnershipEndpoints {

        @RestController
        static class IdorProbeController {

            private final OwnershipService ownershipService;

            IdorProbeController(OwnershipService ownershipService) {
                this.ownershipService = ownershipService;
            }

            @GetMapping("/api/test-ownership/campaigns/{ownerId}")
            public Map<String, Object> viewCampaign(
                    @AuthenticationPrincipal LeadFlowUserDetails actor,
                    @PathVariable Long ownerId
            ) {
                ownershipService.requireCampaignViewAccess(actor, ownerId);
                return Map.of("ownerId", ownerId);
            }

            @PostMapping("/api/test-ownership/campaigns/{ownerId}/approve")
            public Map<String, Object> approveCampaign(
                    @AuthenticationPrincipal LeadFlowUserDetails actor,
                    @PathVariable Long ownerId
            ) {
                ownershipService.requireCampaignApprovalAccess(actor, ownerId);
                return Map.of("approved", true);
            }

            @GetMapping("/api/test-ownership/leads/{agentId}/{campaignOwnerId}")
            public Map<String, Object> viewLead(
                    @AuthenticationPrincipal LeadFlowUserDetails actor,
                    @PathVariable Long agentId,
                    @PathVariable Long campaignOwnerId
            ) {
                ownershipService.requireLeadViewAccess(actor, agentId, campaignOwnerId);
                return Map.of("agentId", agentId, "campaignOwnerId", campaignOwnerId);
            }
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private com.leadflow.TestDbCleaner testDbCleaner;

    @Autowired
    private JwtService jwtService;

    private User marketingManager;
    private User cmA;
    private User cmB;
    private User agent1;
    private User agent2;
    private User underwriter;

    @BeforeEach
    void setUp() {
        testDbCleaner.cleanAll();
        marketingManager = save("MM", "mm@leadflow.test", Role.MARKETING_MANAGER, null);
        cmA = save("CM-A", "cma@leadflow.test", Role.CAMPAIGN_MANAGER, marketingManager);
        cmB = save("CM-B", "cmb@leadflow.test", Role.CAMPAIGN_MANAGER, marketingManager);
        agent1 = save("Agent-1", "a1@leadflow.test", Role.SALES_AGENT, marketingManager);
        agent2 = save("Agent-2", "a2@leadflow.test", Role.SALES_AGENT, marketingManager);
        underwriter = save("UW", "uw@leadflow.test", Role.UNDERWRITER, null);
    }

    @Test
    void blocksCrossCampaignManagerAndCrossAgentIdorAttempts() throws Exception {
        String cmAToken = jwtService.generateToken(cmA);
        String cmBToken = jwtService.generateToken(cmB);
        String mmToken = jwtService.generateToken(marketingManager);
        String agent1Token = jwtService.generateToken(agent1);
        String agent2Token = jwtService.generateToken(agent2);
        String uwToken = jwtService.generateToken(underwriter);

        // CM-A can view own campaign; CM-B is blocked with 403
        mockMvc.perform(get("/api/test-ownership/campaigns/" + cmA.getId())
                        .header("Authorization", "Bearer " + cmAToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/test-ownership/campaigns/" + cmA.getId())
                        .header("Authorization", "Bearer " + cmBToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        // Self-approval blocked for CM-A and MM; MM can approve CM-A's campaign
        mockMvc.perform(post("/api/test-ownership/campaigns/" + cmA.getId() + "/approve")
                        .header("Authorization", "Bearer " + cmAToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/test-ownership/campaigns/" + marketingManager.getId() + "/approve")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/test-ownership/campaigns/" + cmA.getId() + "/approve")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk());

        // Agent-1 sees assigned lead; Agent-2 & Underwriter blocked
        mockMvc.perform(get("/api/test-ownership/leads/" + agent1.getId() + "/" + cmA.getId())
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/test-ownership/leads/" + agent1.getId() + "/" + cmA.getId())
                        .header("Authorization", "Bearer " + agent2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/test-ownership/leads/" + agent1.getId() + "/" + cmA.getId())
                        .header("Authorization", "Bearer " + uwToken))
                .andExpect(status().isForbidden());

        // CM-A sees Agent-1's lead from CM-A's campaign, NOT from CM-B's campaign
        mockMvc.perform(get("/api/test-ownership/leads/" + agent1.getId() + "/" + cmA.getId())
                        .header("Authorization", "Bearer " + cmAToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/test-ownership/leads/" + agent1.getId() + "/" + cmB.getId())
                        .header("Authorization", "Bearer " + cmAToken))
                .andExpect(status().isForbidden());
    }

    private User save(String name, String email, Role role, User manager) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password@123"));
        u.setRole(role);
        u.setManager(manager);
        u.setActive(true);
        return userRepository.save(u);
    }
}
