package com.leadflow.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PricingRuleControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PricingRuleService pricingRuleService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PremiumRateRuleRepository pricingRuleRepository;

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    private String adminToken;
    private String agentToken;

    @BeforeEach
    void setUp() {
        User admin = ensureUser("pricing.admin@leadflow.test", Role.ADMIN);
        User agent = ensureUser("pricing.agent@leadflow.test", Role.SALES_AGENT);
        adminToken = jwtService.generateToken(admin);
        agentToken = jwtService.generateToken(agent);

        Product health = ensureProduct(ProductCode.HEALTH, "Health Shield Insurance");
        Product motor = ensureProduct(ProductCode.MOTOR, "Motor Protect Insurance");
        ensureProduct(ProductCode.LIFE, "Life Secure Term Plan");

        ensureApprovalThresholds();
        ensureBaselineRule(health, 18, 35, "100000.00", "1000000.00", "6500.00");
        ensureBaselineRule(health, 36, 65, "100000.00", "2000000.00", "9500.00");
        ensureBaselineRule(motor, 18, 70, "100000.00", "2500000.00", "7200.00");
    }

    @Test
    void listsDatabaseSeededRulesAndThresholdsForAuthorizedRoles() throws Exception {
        mockMvc.perform(get("/api/pricing/rules")
                        .param("productCode", "HEALTH")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
                .andExpect(jsonPath("$[0].productCode").value("HEALTH"));

        mockMvc.perform(get("/api/pricing/thresholds")
                        .header("Authorization", "Bearer " + agentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thresholds.HEALTH").value(25000.0))
                .andExpect(jsonPath("$.thresholds.MOTOR").value(20000.0))
                .andExpect(jsonPath("$.thresholds.LIFE").value(30000.0));
    }

    @Test
    void adminCanCreateDeactivateRuleAndUpdateThresholdsWhileAgentIsForbidden() throws Exception {
        String createPayload = """
                {
                  "productCode": "MOTOR",
                  "ageMin": 25,
                  "ageMax": 50,
                  "coverageMin": 200000.00,
                  "coverageMax": 1500000.00,
                  "basePremium": 8100.00,
                  "ageFactor": 1.1800,
                  "coverageFactor": 1.2500,
                  "effectiveFrom": "2026-12-01"
                }
                """;

        mockMvc.perform(post("/api/pricing/rules")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isForbidden());

        String responseBody = mockMvc.perform(post("/api/pricing/rules")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productCode").value("MOTOR"))
                .andExpect(jsonPath("$.version").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString();

        PremiumRateRule resolved = pricingRuleService.resolveActiveRule(
                ProductCode.MOTOR, 32, new BigDecimal("500000.00"), LocalDate.of(2026, 12, 2));
        assertThat(resolved.getVersion()).isEqualTo(2);
        assertThat(resolved.getBasePremium()).isEqualByComparingTo("8100.00");

        Long createdId = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(responseBody).get("id").asLong();

        mockMvc.perform(patch("/api/pricing/rules/{id}/deactivate", createdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(put("/api/pricing/thresholds")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "thresholds": {
                                    "HEALTH": 27500.00
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.thresholds.HEALTH").value(27500.0))
                .andExpect(jsonPath("$.thresholds.MOTOR").value(20000.0));

        // Restore baseline threshold so subsequent tests remain isolated
        mockMvc.perform(put("/api/pricing/thresholds")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "thresholds": {
                                    "HEALTH": 25000.00
                                  }
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void calculatesPremiumWithTransparentBreakdownAndRejectsOutOfBoundsInput() throws Exception {
        mockMvc.perform(post("/api/pricing/calculate")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productCode": "HEALTH",
                                  "customerAge": 30,
                                  "coverageAmount": 500000.00,
                                  "asOfDate": "2026-12-02"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCode").value("HEALTH"))
                .andExpect(jsonPath("$.basePremium").value(6500.0))
                .andExpect(jsonPath("$.calculatedPremium").value(6500.0))
                .andExpect(jsonPath("$.threshold").value(25000.0))
                .andExpect(jsonPath("$.requiresUnderwriting").value(false));

        mockMvc.perform(post("/api/pricing/calculate")
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "productCode": "HEALTH",
                                  "customerAge": 99,
                                  "coverageAmount": 500000.00,
                                  "asOfDate": "2026-12-02"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    private Product ensureProduct(ProductCode code, String name) {
        return productRepository.findByProductCode(code).orElseGet(() -> {
            Product product = new Product();
            product.setProductCode(code);
            product.setProductName(name);
            product.setActive(true);
            return productRepository.save(product);
        });
    }

    private void ensureApprovalThresholds() {
        if (systemSettingRepository.findBySettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY).isEmpty()) {
            SystemSetting setting = new SystemSetting();
            setting.setSettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY);
            setting.setSettingValue(Map.of("HEALTH", 25000.00, "MOTOR", 20000.00, "LIFE", 30000.00));
            systemSettingRepository.save(setting);
        }
    }

    private void ensureBaselineRule(
            Product product,
            int ageMin,
            int ageMax,
            String coverageMin,
            String coverageMax,
            String basePremium) {
        boolean exists = pricingRuleRepository.findActiveByProductId(product.getId()).stream()
                .anyMatch(r -> r.getAgeMin() == ageMin && r.getVersion() == 1);
        if (!exists) {
            PremiumRateRule rule = new PremiumRateRule();
            rule.setProduct(product);
            rule.setAgeMin(ageMin);
            rule.setAgeMax(ageMax);
            rule.setCoverageMin(new BigDecimal(coverageMin));
            rule.setCoverageMax(new BigDecimal(coverageMax));
            rule.setBasePremium(new BigDecimal(basePremium));
            rule.setAgeFactor(new BigDecimal("1.0000"));
            rule.setCoverageFactor(new BigDecimal("1.0000"));
            rule.setVersion(1);
            rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
            rule.setActive(true);
            pricingRuleRepository.save(rule);
        }
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " Pricing User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
