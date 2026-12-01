package com.leadflow.campaign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadflow.audit.AuditLogRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampaignApprovalIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User campaignManager;
    private User marketingManager;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        campaignManager = saveUser("Rohan CM", "cm@leadflow.test", Role.CAMPAIGN_MANAGER);
        marketingManager = saveUser("Maya MM", "mm@leadflow.test", Role.MARKETING_MANAGER);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        productRepository.save(health);
    }

    @Test
    void fullApprovalLifecycleAndGuardrails() throws Exception {
        String cmToken = jwtService.generateToken(campaignManager);
        String mmToken = jwtService.generateToken(marketingManager);

        // Create DRAFT campaign starting today
        MvcResult createResult = mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Approval Flow Campaign",
                                  "productCode": "HEALTH",
                                  "budget": 90000.00,
                                  "startDate": "%s",
                                  "endDate": "%s"
                                }
                                """.formatted(LocalDate.now(), LocalDate.now().plusDays(30))))
                .andExpect(status().isCreated())
                .andReturn();

        long campaignId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Cannot activate before approval
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/activate")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CAMPAIGN_TRANSITION"));

        // Submit DRAFT -> PENDING_APPROVAL
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/submit")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        // Campaign Manager cannot approve own campaign
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/approve")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isForbidden());

        // Missing reason on reject / request-changes is rejected
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/reject")
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"   \"}"))
                .andExpect(status().isBadRequest());

        // Request changes -> REQUESTED_CHANGES
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/request-changes")
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\": \"Clarify target audience\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REQUESTED_CHANGES"))
                .andExpect(jsonPath("$.rejectionReason").value("Clarify target audience"));

        // Re-submit -> PENDING_APPROVAL
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/submit")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        // Approve -> APPROVED
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/approve")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedById").value(marketingManager.getId()));

        // Activate -> ACTIVE
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/activate")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Complete -> COMPLETED
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/complete")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // Terminal COMPLETED -> CANCELLED is rejected
        mockMvc.perform(post("/api/campaigns/" + campaignId + "/cancel")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CAMPAIGN_TRANSITION"));

        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains(
                        "CAMPAIGN_SUBMITTED",
                        "CAMPAIGN_CHANGES_REQUESTED",
                        "CAMPAIGN_APPROVED",
                        "CAMPAIGN_ACTIVATED",
                        "CAMPAIGN_COMPLETED"
                );
    }

    @Test
    void cannotActivateBeforeStartDateAndCanRejectWithReason() throws Exception {
        String cmToken = jwtService.generateToken(campaignManager);
        String mmToken = jwtService.generateToken(marketingManager);

        MvcResult createResult = mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Future Campaign",
                                  "productCode": "HEALTH",
                                  "budget": 50000.00,
                                  "startDate": "%s",
                                  "endDate": "%s"
                                }
                                """.formatted(LocalDate.now().plusDays(5), LocalDate.now().plusDays(20))))
                .andExpect(status().isCreated())
                .andReturn();

        long futureId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/campaigns/" + futureId + "/submit")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/campaigns/" + futureId + "/approve")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/campaigns/" + futureId + "/activate")
                        .header("Authorization", "Bearer " + cmToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_READY_TO_ACTIVATE"));
    }

    private User saveUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password@123"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }
}
