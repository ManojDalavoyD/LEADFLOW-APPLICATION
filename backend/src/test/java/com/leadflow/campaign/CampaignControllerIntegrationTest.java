package com.leadflow.campaign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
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
class CampaignControllerIntegrationTest {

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

    private User admin;
    private User marketingManager;
    private User campaignManagerOne;
    private User campaignManagerTwo;
    private User salesAgent;
    private Product healthProduct;
    private Product motorProduct;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        admin = saveUser("Admin User", "admin@leadflow.test", Role.ADMIN);
        marketingManager = saveUser("Marketing Manager", "mm@leadflow.test", Role.MARKETING_MANAGER);
        campaignManagerOne = saveUser("CM One", "cm1@leadflow.test", Role.CAMPAIGN_MANAGER);
        campaignManagerTwo = saveUser("CM Two", "cm2@leadflow.test", Role.CAMPAIGN_MANAGER);
        salesAgent = saveUser("Sales Agent", "agent@leadflow.test", Role.SALES_AGENT);

        healthProduct = saveProduct(ProductCode.HEALTH, "Health Shield Insurance", true);
        motorProduct = saveProduct(ProductCode.MOTOR, "Motor Protect Insurance", true);
        saveProduct(ProductCode.LIFE, "Life Secure Term Plan", false);
    }

    @Test
    void listProductsReturnsOnlyActiveProductsForAuthenticatedUsers() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());

        String agentToken = jwtService.generateToken(salesAgent);
        mockMvc.perform(get("/api/products")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].productCode").value("HEALTH"))
                .andExpect(jsonPath("$[1].productCode").value("MOTOR"));
    }

    @Test
    void campaignCrudEnforcesOwnershipEditableStatesAndAuditTrail() throws Exception {
        String cm1Token = jwtService.generateToken(campaignManagerOne);
        String cm2Token = jwtService.generateToken(campaignManagerTwo);
        String mmToken = jwtService.generateToken(marketingManager);
        String adminToken = jwtService.generateToken(admin);
        String agentToken = jwtService.generateToken(salesAgent);

        // Sales Agent cannot create or list campaigns
        mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Blocked", "HEALTH")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/campaigns")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isForbidden());

        // CM1 creates a campaign
        MvcResult createResult = mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cm1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Monsoon Health Drive", "HEALTH")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.productCode").value("HEALTH"))
                .andExpect(jsonPath("$.createdById").value(campaignManagerOne.getId()))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long cm1CampaignId = createdNode.get("id").asLong();
        assertThat(createdNode.get("campaignCode").asText()).startsWith("LF-HLT-");

        // CM2 creates a campaign
        mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cm2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Motor Renewal Blitz", "MOTOR")))
                .andExpect(status().isCreated());

        // CM1 sees only own campaign; MM and ADMIN see all 2
        mockMvc.perform(get("/api/campaigns")
                        .header("Authorization", "Bearer " + cm1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(cm1CampaignId));

        mockMvc.perform(get("/api/campaigns")
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(get("/api/campaigns")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        // CM2 cannot view or edit CM1's campaign
        mockMvc.perform(get("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + cm2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + cm2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Hijacked", "HEALTH")))
                .andExpect(status().isForbidden());

        // Marketing Manager can view CM1's campaign, but cannot edit it via PUT
        mockMvc.perform(get("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cm1CampaignId));

        mockMvc.perform(put("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + mmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("MM Edit", "HEALTH")))
                .andExpect(status().isForbidden());

        // CM1 can edit own DRAFT campaign
        mockMvc.perform(put("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + cm1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Monsoon Health Drive v2", "MOTOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Monsoon Health Drive v2"))
                .andExpect(jsonPath("$.productCode").value("MOTOR"));

        // Non-editable states (APPROVED / ACTIVE) cannot be edited directly
        Campaign campaign = campaignRepository.findById(cm1CampaignId).orElseThrow();
        campaign.setStatus(CampaignStatus.APPROVED);
        campaignRepository.save(campaign);

        mockMvc.perform(put("/api/campaigns/" + cm1CampaignId)
                        .header("Authorization", "Bearer " + cm1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validCampaignJson("Blocked Approved Edit", "MOTOR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_EDITABLE"));

        // Invalid date range rejected
        mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cm1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bad Dates",
                                  "productCode": "HEALTH",
                                  "budget": 10000.00,
                                  "startDate": "2026-06-10",
                                  "endDate": "2026-06-05"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));

        // Verify audit logs were recorded for create + update
        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains("CAMPAIGN_CREATED", "CAMPAIGN_UPDATED");
    }

    private String validCampaignJson(String name, String productCode) {
        return """
                {
                  "name": "%s",
                  "description": "Campaign description",
                  "productCode": "%s",
                  "budget": 75000.00,
                  "startDate": "%s",
                  "endDate": "%s"
                }
                """.formatted(
                name,
                productCode,
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 7, 1)
        );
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

    private Product saveProduct(ProductCode code, String name, boolean active) {
        Product product = new Product();
        product.setProductCode(code);
        product.setProductName(name);
        product.setDescription(name + " description");
        product.setActive(active);
        return productRepository.save(product);
    }
}
