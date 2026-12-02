package com.leadflow.conversion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class ConversionControllerIntegrationTest {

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
    private ContactRepository contactRepository;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private QuoteRepository quoteRepository;

    private String assignedAgentToken;
    private Lead lead;
    private Quote approvedQuote;

    @BeforeEach
    void setUp() {
        User agent = ensureUser("conv.agent@leadflow.test", Role.SALES_AGENT);
        assignedAgentToken = jwtService.generateToken(agent);

        Product health = productRepository.findByProductCode(ProductCode.HEALTH).orElseGet(() -> {
            Product p = new Product();
            p.setProductCode(ProductCode.HEALTH);
            p.setProductName("Health Shield Insurance");
            p.setActive(true);
            return productRepository.save(p);
        });

        Contact contact = new Contact();
        contact.setFullName("Conversion Prospect");
        String email = "conv.prospect." + System.nanoTime() + "@example.com";
        contact.setEmail(email);
        contact.setNormalizedEmail(email);
        contact.setPhone("9876543222");
        contact.setNormalizedPhone("9876543222");
        contact.setAge(30);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");
        contact = contactRepository.save(contact);

        Lead newLead = new Lead();
        newLead.setContact(contact);
        newLead.setProduct(health);
        newLead.setAssignedAgent(agent);
        newLead.setStatus(LeadStatus.QUOTED);
        newLead.setSource("CAMPAIGN_RESPONSE");
        lead = leadRepository.save(newLead);

        Quote quote = new Quote();
        quote.setQuoteNumber("LFQ-H-" + System.nanoTime());
        quote.setLead(lead);
        quote.setProduct(health);
        quote.setCreatedBy(agent);
        quote.setCustomerAgeSnapshot(30);
        quote.setCoverageAmount(new BigDecimal("500000.00"));
        quote.setBasePremium(new BigDecimal("6500.00"));
        quote.setAgeFactor(new BigDecimal("1.0000"));
        quote.setCoverageFactor(new BigDecimal("1.0000"));
        quote.setCalculatedPremium(new BigDecimal("6500.00"));
        quote.setThresholdSnapshot(new BigDecimal("25000.00"));
        quote.setPricingRuleVersion(1);
        quote.setStatus(QuoteStatus.APPROVED);
        quote.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        approvedQuote = quoteRepository.save(quote);
    }

    @Test
    void convertsLeadWithApprovedUnexpiredQuoteAndPreventsDuplicateConversion() throws Exception {
        mockMvc.perform(post("/api/leads/{id}/convert", lead.getId())
                        .header("Authorization", "Bearer " + assignedAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":" + approvedQuote.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadId").value(lead.getId()))
                .andExpect(jsonPath("$.quoteId").value(approvedQuote.getId()))
                .andExpect(jsonPath("$.customerNumber").isNotEmpty());

        Lead updatedLead = leadRepository.findById(lead.getId()).orElseThrow();
        Quote updatedQuote = quoteRepository.findById(approvedQuote.getId()).orElseThrow();
        assertThat(updatedLead.getStatus()).isEqualTo(LeadStatus.CONVERTED);
        assertThat(updatedQuote.getStatus()).isEqualTo(QuoteStatus.ACCEPTED);

        // Duplicate conversion attempt returns 409 Conflict
        mockMvc.perform(post("/api/leads/{id}/convert", lead.getId())
                        .header("Authorization", "Bearer " + assignedAgentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":" + approvedQuote.getId() + "}"))
                .andExpect(status().isConflict());
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " Conv User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
