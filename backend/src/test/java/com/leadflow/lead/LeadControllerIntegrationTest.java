package com.leadflow.lead;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.MediaType;

import com.leadflow.audit.AuditLogRepository;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LeadControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private LeadActivityRepository leadActivityRepository;

    @Autowired
    private ContactRepository contactRepository;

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
    private User salesAgentOne;
    private User salesAgentTwo;
    private User underwriter;

    private Lead leadOne;
    private Lead leadTwo;
    private Lead unassignedLead;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        leadActivityRepository.deleteAll();
        leadRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        admin = saveUser("Admin", "admin@leadflow.test", Role.ADMIN);
        marketingManager = saveUser("MM", "mm@leadflow.test", Role.MARKETING_MANAGER);
        campaignManagerOne = saveUser("CM One", "cm1@leadflow.test", Role.CAMPAIGN_MANAGER);
        campaignManagerTwo = saveUser("CM Two", "cm2@leadflow.test", Role.CAMPAIGN_MANAGER);
        salesAgentOne = saveUser("Agent One", "agent1@leadflow.test", Role.SALES_AGENT);
        salesAgentTwo = saveUser("Agent Two", "agent2@leadflow.test", Role.SALES_AGENT);
        underwriter = saveUser("UW", "uw@leadflow.test", Role.UNDERWRITER);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        health = productRepository.save(health);

        Campaign campaignOne = saveCampaign("LF-HLT-2026-601", "Campaign One", health, campaignManagerOne);
        Campaign campaignTwo = saveCampaign("LF-HLT-2026-602", "Campaign Two", health, campaignManagerTwo);

        Contact contactOne = saveContact("Asha Nair", "asha@example.com", "+919876501001");
        Contact contactTwo = saveContact("Vikram Rao", "vikram@example.com", "+919876501002");
        Contact contactThree = saveContact("Meera Iyer", "meera@example.com", "+919876501003");

        leadOne = saveLead(contactOne, campaignOne, health, salesAgentOne);
        leadTwo = saveLead(contactTwo, campaignTwo, health, salesAgentTwo);
        unassignedLead = saveLead(contactThree, campaignOne, health, null);

        LeadActivity activity = new LeadActivity();
        activity.setLead(leadOne);
        activity.setActivityType("LEAD_CREATED");
        activity.setDescription("Lead created from campaign response");
        leadActivityRepository.save(activity);
    }

    @Test
    void enforcesRoleAndOwnershipScopingOnLeadListingAndDetail() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/leads"))
                .andExpect(status().isUnauthorized());

        // Underwriter -> 403
        mockMvc.perform(get("/api/leads")
                        .header("Authorization", bearer(underwriter)))
                .andExpect(status().isForbidden());

        // Sales Agent 1 sees only leadOne
        mockMvc.perform(get("/api/leads")
                        .header("Authorization", bearer(salesAgentOne)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(leadOne.getId()))
                .andExpect(jsonPath("$.items[0].contactName").value("Asha Nair"))
                .andExpect(jsonPath("$.items[0].campaignCode").value("LF-HLT-2026-601"))
                .andExpect(jsonPath("$.items[0].productCode").value("HEALTH"))
                .andExpect(jsonPath("$.items[0].assignedAgentId").value(salesAgentOne.getId()));

        // Sales Agent 1 cannot view leadTwo
        mockMvc.perform(get("/api/leads/" + leadTwo.getId())
                        .header("Authorization", bearer(salesAgentOne)))
                .andExpect(status().isForbidden());

        // Sales Agent 1 can view leadOne detail with activities
        mockMvc.perform(get("/api/leads/" + leadOne.getId())
                        .header("Authorization", bearer(salesAgentOne)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(leadOne.getId()))
                .andExpect(jsonPath("$.activities", hasSize(1)))
                .andExpect(jsonPath("$.activities[0].activityType").value("LEAD_CREATED"));

        // Campaign Manager 1 sees leads from campaignOne (leadOne + unassignedLead)
        mockMvc.perform(get("/api/leads")
                        .header("Authorization", bearer(campaignManagerOne)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)));

        // Campaign Manager 1 cannot view leadTwo (owned by CM 2)
        mockMvc.perform(get("/api/leads/" + leadTwo.getId())
                        .header("Authorization", bearer(campaignManagerOne)))
                .andExpect(status().isForbidden());

        // Marketing Manager sees all 3 leads and can filter unassigned exception list
        mockMvc.perform(get("/api/leads")
                        .header("Authorization", bearer(marketingManager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(3)));

        mockMvc.perform(get("/api/leads").param("unassignedOnly", "true")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(unassignedLead.getId()));
    }

    @Test
    void assignedSalesAgentCanLogActivitiesAndUpdateStatusWithMandatoryLostReason() throws Exception {
        // Other sales agent or admin cannot mutate leadOne
        mockMvc.perform(post("/api/leads/" + leadOne.getId() + "/activities")
                        .header("Authorization", bearer(salesAgentTwo))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType": "CALL", "description": "Unauthorized call"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/leads/" + leadOne.getId() + "/status")
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CONTACTED"}
                                """))
                .andExpect(status().isForbidden());

        // Assigned agent logs a CALL activity
        mockMvc.perform(post("/api/leads/" + leadOne.getId() + "/activities")
                        .header("Authorization", bearer(salesAgentOne))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"activityType": "CALL", "description": "Spoke with customer about sum insured"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.activityType").value("CALL"))
                .andExpect(jsonPath("$.description").value("Spoke with customer about sum insured"));

        // LOST without reason rejected
        mockMvc.perform(patch("/api/leads/" + leadOne.getId() + "/status")
                        .header("Authorization", bearer(salesAgentOne))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "LOST"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("LOST_REASON_REQUIRED"));

        // Valid transition to CONTACTED then LOST with reason
        mockMvc.perform(patch("/api/leads/" + leadOne.getId() + "/status")
                        .header("Authorization", bearer(salesAgentOne))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "CONTACTED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONTACTED"));

        mockMvc.perform(patch("/api/leads/" + leadOne.getId() + "/status")
                        .header("Authorization", bearer(salesAgentOne))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "LOST", "lostReason": "Customer deferred purchase"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOST"))
                .andExpect(jsonPath("$.lostReason").value("Customer deferred purchase"))
                .andExpect(jsonPath("$.activities", hasSize(4)));

        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains("LEAD_ACTIVITY_ADDED", "LEAD_STATUS_UPDATED");
    }

    private User saveUser(String name, String email, Role role) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password@123"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }

    private Campaign saveCampaign(String code, String name, Product product, User owner) {
        Campaign campaign = new Campaign();
        campaign.setCampaignCode(code);
        campaign.setName(name);
        campaign.setProduct(product);
        campaign.setBudget(new BigDecimal("50000.00"));
        campaign.setStartDate(LocalDate.now());
        campaign.setEndDate(LocalDate.now().plusDays(10));
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setCreatedBy(owner);
        return campaignRepository.save(campaign);
    }

    private Contact saveContact(String name, String email, String phone) {
        Contact contact = new Contact();
        contact.setFullName(name);
        contact.setEmail(email);
        contact.setNormalizedEmail(email);
        contact.setPhone(phone);
        contact.setNormalizedPhone(phone);
        contact.setAge(30);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");
        return contactRepository.save(contact);
    }

    private Lead saveLead(Contact contact, Campaign campaign, Product product, User agent) {
        Lead lead = new Lead();
        lead.setContact(contact);
        lead.setCampaign(campaign);
        lead.setProduct(product);
        lead.setAssignedAgent(agent);
        lead.setStatus(LeadStatus.NEW);
        lead.setSource("CAMPAIGN_RESPONSE");
        return leadRepository.save(lead);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }
}
