package com.leadflow.underwriting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class UnderwritingControllerIntegrationTest {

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

    @Autowired
    private UnderwritingReviewRepository reviewRepository;

    private String underwriterToken;
    private String salesAgentToken;
    private Quote pendingQuote;

    @BeforeEach
    void setUp() {
        User uw = ensureUser("uw.reviewer@leadflow.test", Role.UNDERWRITER);
        User agent = ensureUser("uw.agent@leadflow.test", Role.SALES_AGENT);
        underwriterToken = jwtService.generateToken(uw);
        salesAgentToken = jwtService.generateToken(agent);

        Product life = productRepository.findByProductCode(ProductCode.LIFE).orElseGet(() -> {
            Product p = new Product();
            p.setProductCode(ProductCode.LIFE);
            p.setProductName("Life Secure Term Plan");
            p.setActive(true);
            return productRepository.save(p);
        });

        Contact contact = new Contact();
        contact.setFullName("High Coverage Prospect");
        String email = "uw.prospect." + System.nanoTime() + "@example.com";
        contact.setEmail(email);
        contact.setNormalizedEmail(email);
        contact.setPhone("9876543211");
        contact.setNormalizedPhone("9876543211");
        contact.setAge(52);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");
        contact = contactRepository.save(contact);

        Lead lead = new Lead();
        lead.setContact(contact);
        lead.setProduct(life);
        lead.setAssignedAgent(agent);
        lead.setStatus(LeadStatus.QUOTED);
        lead.setSource("CAMPAIGN_RESPONSE");
        lead = leadRepository.save(lead);

        Quote quote = new Quote();
        quote.setQuoteNumber("LFQ-L-" + System.nanoTime());
        quote.setLead(lead);
        quote.setProduct(life);
        quote.setCreatedBy(agent);
        quote.setCustomerAgeSnapshot(52);
        quote.setCoverageAmount(new BigDecimal("8000000.00"));
        quote.setBasePremium(new BigDecimal("12500.00"));
        quote.setAgeFactor(new BigDecimal("1.5500"));
        quote.setCoverageFactor(new BigDecimal("1.6000"));
        quote.setCalculatedPremium(new BigDecimal("31000.00"));
        quote.setThresholdSnapshot(new BigDecimal("30000.00"));
        quote.setPricingRuleVersion(1);
        quote.setStatus(QuoteStatus.PENDING_UNDERWRITING);
        quote.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        pendingQuote = quoteRepository.save(quote);
    }

    @Test
    void underwriterCanViewQueueAndRejectWithReasonWhileSalesAgentIsForbidden() throws Exception {
        mockMvc.perform(get("/api/underwriting/queue")
                        .header("Authorization", "Bearer " + salesAgentToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/underwriting/queue")
                        .header("Authorization", "Bearer " + underwriterToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].quote.quoteNumber", hasItem(pendingQuote.getQuoteNumber())));

        mockMvc.perform(post("/api/quotes/{id}/underwriting-decision", pendingQuote.getId())
                        .header("Authorization", "Bearer " + underwriterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "REJECTED",
                                  "reason": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/quotes/{id}/underwriting-decision", pendingQuote.getId())
                        .header("Authorization", "Bearer " + underwriterToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "decision": "REJECTED",
                                  "reason": "Medical risk exceeds underwriting limit"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REJECTED"))
                .andExpect(jsonPath("$.reason").value("Medical risk exceeds underwriting limit"));

        Quote updated = quoteRepository.findById(pendingQuote.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(QuoteStatus.REJECTED);
        assertThat(reviewRepository.findWithUnderwriterByQuoteIdOrderByReviewedAtDesc(pendingQuote.getId()))
                .hasSize(1);
    }

    private User ensureUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " UW User");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
