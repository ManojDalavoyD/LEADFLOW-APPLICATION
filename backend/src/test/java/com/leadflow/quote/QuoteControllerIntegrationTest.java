package com.leadflow.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.pricing.PremiumRateRule;
import com.leadflow.pricing.PremiumRateRuleRepository;
import com.leadflow.pricing.PricingRuleService;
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
class QuoteControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private PremiumRateRuleRepository pricingRuleRepository;

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private LeadRepository leadRepository;

    private User assignedAgent;
    private String assignedAgentToken;
    private String otherAgentToken;
    private String underwriterToken;
    private Lead lead;

    @BeforeEach
    void setUp() {
        assignedAgent = ensureUser("quote.agent1@leadflow.test", Role.SALES_AGENT);
        User otherAgent = ensureUser("quote.agent2@leadflow.test", Role.SALES_AGENT);
        User underwriter = ensureUser("quote.underwriter@leadflow.test", Role.UNDERWRITER);

        assignedAgentToken = jwtService.generateToken(assignedAgent);
        otherAgentToken = jwtService.generateToken(otherAgent);
        underwriterToken = jwtService.generateToken(underwriter);

        Product health = productRepository.findByProductCode(ProductCode.HEALTH).orElseGet(() -> {
            Product p = new Product();
            p.setProductCode(ProductCode.HEALTH);
            p.setProductName("Health Shield Insurance");
            p.setActive(true);
            return productRepository.save(p);
        });

        if (systemSettingRepository.findBySettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY).isEmpty()) {
            SystemSetting setting = new SystemSetting();
            setting.setSettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY);
            setting.setSettingValue(Map.of("HEALTH", 25000.00, "MOTOR", 20000.00, "LIFE", 30000.00));
            systemSettingRepository.save(setting);
        }

        if (pricingRuleRepository.findActiveByProductId(health.getId()).isEmpty()) {
            PremiumRateRule rule = new PremiumRateRule();
            rule.setProduct(health);
            rule.setAgeMin(18);
            rule.setAgeMax(65);
            rule.setCoverageMin(new BigDecimal("100000.00"));
            rule.setCoverageMax(new BigDecimal("2000000.00"));
            rule.setBasePremium(new BigDecimal("6500.00"));
            rule.setAgeFactor(new BigDecimal("1.0000"));
            rule.setCoverageFactor(new BigDecimal("1.0000"));
            rule.setVersion(1);
            rule.setEffectiveFrom(LocalDate.of(2026, 1, 1));
            rule.setActive(true);
            pricingRuleRepository.save(rule);
        }

        Contact contact = new Contact();
        contact.setFullName("Quote Prospect");
        String email = "quote.prospect." + System.nanoTime() + "@example.com";
        contact.setEmail(email);
        contact.setNormalizedEmail(email);
        contact.setPhone("9876543210");
        contact.setNormalizedPhone("9876543210");
        contact.setAge(32);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");
        contact = contactRepository.save(contact);

        Lead newLead = new Lead();
        newLead.setContact(contact);
        newLead.setProduct(health);
        newLead.setAssignedAgent(assignedAgent);
        newLead.setStatus(LeadStatus.CONTACTED);
        newLead.setSource("CAMPAIGN_RESPONSE");
        lead = leadRepository.save(newLead);
    }

    @Test
    void assignedAgentCanGenerateQuoteAndAuthorizedViewersAndUnderwriterCanReadIt() throws Exception {
        // Other agent cannot generate a quote for this lead
        mockMvc.perform(post("/api/leads/{id}/quotes", lead.getId())
                        .header("Authorization", "Bearer " + otherAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "coverageAmount": 500000.00
                                }
                                """))
                .andExpect(status().isForbidden());

        String body = mockMvc.perform(post("/api/leads/{id}/quotes", lead.getId())
                        .header("Authorization", "Bearer " + assignedAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "coverageAmount": 500000.00
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadId").value(lead.getId()))
                .andExpect(jsonPath("$.productCode").value("HEALTH"))
                .andExpect(jsonPath("$.customerAgeSnapshot").value(32))
                .andExpect(jsonPath("$.calculatedPremium").value(6500.0))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        Long quoteId = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
                .readTree(body).get("id").asLong();

        Lead updatedLead = leadRepository.findById(lead.getId()).orElseThrow();
        assertThat(updatedLead.getStatus()).isEqualTo(LeadStatus.QUOTED);

        mockMvc.perform(get("/api/leads/{id}/quotes", lead.getId())
                        .header("Authorization", "Bearer " + assignedAgentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(quoteId));

        mockMvc.perform(get("/api/quotes/{id}", quoteId)
                        .header("Authorization", "Bearer " + underwriterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(quoteId));

        mockMvc.perform(get("/api/leads/{id}/quotes", lead.getId())
                        .header("Authorization", "Bearer " + otherAgentToken))
                .andExpect(status().isForbidden());
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " Quote User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
