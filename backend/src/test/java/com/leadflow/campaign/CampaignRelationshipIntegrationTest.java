package com.leadflow.campaign;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.TestDbCleaner;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.conversion.Conversion;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.conversion.Customer;
import com.leadflow.conversion.CustomerRepository;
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
import java.time.LocalDate;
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
class CampaignRelationshipIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TestDbCleaner testDbCleaner;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private QuoteRepository quoteRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private ConversionRepository conversionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User mm;
    private User cm1;
    private User cm2;
    private User agent1;
    private User agent2;
    private User underwriter;
    private Campaign campaign1;

    @BeforeEach
    void setUp() {
        testDbCleaner.cleanAll();

        mm = saveUser("Maya MM", "mm.rel@leadflow.test", Role.MARKETING_MANAGER);
        cm1 = saveUser("Rohan CM", "cm1.rel@leadflow.test", Role.CAMPAIGN_MANAGER);
        cm2 = saveUser("Ananya CM", "cm2.rel@leadflow.test", Role.CAMPAIGN_MANAGER);
        agent1 = saveUser("Arjun Agent", "agent1.rel@leadflow.test", Role.SALES_AGENT);
        agent2 = saveUser("Sneha Agent", "agent2.rel@leadflow.test", Role.SALES_AGENT);
        underwriter = saveUser("Priya UW", "uw.rel@leadflow.test", Role.UNDERWRITER);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        health = productRepository.save(health);

        campaign1 = new Campaign();
        campaign1.setCampaignCode("LF-HLT-2026-REL1");
        campaign1.setName("Relationship Health Drive");
        campaign1.setProduct(health);
        campaign1.setBudget(new BigDecimal("100000.00"));
        campaign1.setStartDate(LocalDate.of(2026, 1, 1));
        campaign1.setEndDate(LocalDate.of(2026, 12, 31));
        campaign1.setStatus(CampaignStatus.ACTIVE);
        campaign1.setCreatedBy(cm1);
        campaign1.setApprovedBy(mm);
        campaign1.setApprovedAt(Instant.now());
        campaign1.setActivatedAt(Instant.now());
        campaign1 = campaignRepository.save(campaign1);

        Contact c1 = saveContact("Converted Customer", "cust1.rel@example.com", "+919800000001", 40);
        Contact c2 = saveContact("Pending Prospect", "lead2.rel@example.com", "+919800000002", 45);

        Lead convertedLead = saveLead(c1, campaign1, health, agent1, LeadStatus.CONVERTED);
        Lead quotedLead = saveLead(c2, campaign1, health, agent2, LeadStatus.QUOTED);

        Quote acceptedQuote = saveQuote(convertedLead, health, agent1, QuoteStatus.ACCEPTED,
                new BigDecimal("17218.75"), new BigDecimal("25000.00"), "LFQ-REL-001");
        saveQuote(quotedLead, health, agent2, QuoteStatus.PENDING_UNDERWRITING,
                new BigDecimal("29000.00"), new BigDecimal("25000.00"), "LFQ-REL-002");

        Customer customer = new Customer();
        customer.setContact(c1);
        customer.setCustomerNumber("CUST-REL-001");
        customer = customerRepository.save(customer);

        Conversion conversion = new Conversion();
        conversion.setLead(convertedLead);
        conversion.setQuote(acceptedQuote);
        conversion.setCustomer(customer);
        conversion.setConvertedBy(agent1);
        conversion.setConvertedAt(Instant.now());
        conversionRepository.save(conversion);
    }

    @Test
    void campaignAndMarketingManagersSeeAgentsLeadsAndCustomersWhileOtherCmIsBlocked() throws Exception {
        mockMvc.perform(get("/api/campaigns/{id}/relationships", campaign1.getId())
                        .header("Authorization", "Bearer " + jwtService.generateToken(cm1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaignManager.fullName").value("Rohan CM"))
                .andExpect(jsonPath("$.assignedSalesAgents.length()").value(2))
                .andExpect(jsonPath("$.leads.length()").value(2))
                .andExpect(jsonPath("$.customers.length()").value(1))
                .andExpect(jsonPath("$.customers[0].customerNumber").value("CUST-REL-001"));

        mockMvc.perform(get("/api/campaigns/{id}/relationships", campaign1.getId())
                        .header("Authorization", "Bearer " + jwtService.generateToken(mm)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedSalesAgents.length()").value(2))
                .andExpect(jsonPath("$.customers[0].fullName").value("Converted Customer"));

        mockMvc.perform(get("/api/campaigns/{id}/relationships", campaign1.getId())
                        .header("Authorization", "Bearer " + jwtService.generateToken(cm2)))
                .andExpect(status().isForbidden());
    }

    @Test
    void salesAgentSeesOnlyAssignedCampaignsAndOwnCustomers() throws Exception {
        mockMvc.perform(get("/api/campaigns/assigned")
                        .header("Authorization", "Bearer " + jwtService.generateToken(agent1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].campaignCode").value("LF-HLT-2026-REL1"))
                .andExpect(jsonPath("$[0].campaignManagerName").value("Rohan CM"))
                .andExpect(jsonPath("$[0].leadsAndCustomers.length()").value(1))
                .andExpect(jsonPath("$[0].leadsAndCustomers[0].customerNumber").value("CUST-REL-001"));

        mockMvc.perform(get("/api/campaigns/{id}/relationships", campaign1.getId())
                        .header("Authorization", "Bearer " + jwtService.generateToken(agent1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leads.length()").value(1))
                .andExpect(jsonPath("$.leads[0].contactName").value("Converted Customer"));
    }

    @Test
    void underwriterQueueExposesCampaignManagerAndThresholdStatus() throws Exception {
        mockMvc.perform(get("/api/underwriting/queue")
                        .header("Authorization", "Bearer " + jwtService.generateToken(underwriter)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].campaignCode").value("LF-HLT-2026-REL1"))
                .andExpect(jsonPath("$[0].campaignName").value("Relationship Health Drive"))
                .andExpect(jsonPath("$[0].campaignManagerName").value("Rohan CM"))
                .andExpect(jsonPath("$[0].campaignManagerEmail").value("cm1.rel@leadflow.test"))
                .andExpect(jsonPath("$[0].exceedsThreshold").value(true));
    }

    private User saveUser(String name, String email, Role role) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("Password@123"));
        u.setRole(role);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Contact saveContact(String name, String email, String phone, int age) {
        Contact c = new Contact();
        c.setFullName(name);
        c.setEmail(email);
        c.setNormalizedEmail(email.toLowerCase());
        c.setPhone(phone);
        c.setNormalizedPhone(phone);
        c.setAge(age);
        c.setStateCode("MH");
        c.setPostalCode("400001");
        return contactRepository.save(c);
    }

    private Lead saveLead(Contact contact, Campaign campaign, Product product, User agent, LeadStatus status) {
        Lead l = new Lead();
        l.setContact(contact);
        l.setCampaign(campaign);
        l.setProduct(product);
        l.setAssignedAgent(agent);
        l.setStatus(status);
        l.setSource("CAMPAIGN_RESPONSE");
        if (status == LeadStatus.CONVERTED) {
            l.setConvertedAt(Instant.now());
        }
        return leadRepository.save(l);
    }

    private Quote saveQuote(
            Lead lead,
            Product product,
            User creator,
            QuoteStatus status,
            BigDecimal premium,
            BigDecimal threshold,
            String quoteNumber
    ) {
        Quote q = new Quote();
        q.setLead(lead);
        q.setProduct(product);
        q.setCreatedBy(creator);
        q.setQuoteNumber(quoteNumber);
        q.setCustomerAgeSnapshot(lead.getContact().getAge());
        q.setCoverageAmount(new BigDecimal("500000.00"));
        q.setBasePremium(new BigDecimal("9500.00"));
        q.setAgeFactor(new BigDecimal("1.4500"));
        q.setCoverageFactor(new BigDecimal("1.2500"));
        q.setCalculatedPremium(premium);
        q.setThresholdSnapshot(threshold);
        q.setPricingRuleVersion(1);
        q.setStatus(status);
        q.setExpiresAt(Instant.now().plusSeconds(86400 * 30));
        return quoteRepository.save(q);
    }
}
