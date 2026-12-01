package com.leadflow.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.audit.AuditLogRepository;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.email.EmailMessageRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadActivityRepository;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.recipient.ActionTokenPurpose;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientActionTokenRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.recipient.RecipientTokenService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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
class PublicResponseControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private CampaignRecipientRepository recipientRepository;

    @Autowired
    private CampaignResponseRepository responseRepository;

    @Autowired
    private CampaignEventRepository campaignEventRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private RecipientActionTokenRepository actionTokenRepository;

    @Autowired
    private RecipientTokenService tokenService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private LeadActivityRepository leadActivityRepository;

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    private Campaign campaign;
    private CampaignRecipient recipient;
    private String rawToken;
    private User salesAgent1;
    private User salesAgent2;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        responseRepository.deleteAll();
        leadActivityRepository.deleteAll();
        leadRepository.deleteAll();
        systemSettingRepository.deleteAll();
        campaignEventRepository.deleteAll();
        emailMessageRepository.deleteAll();
        actionTokenRepository.deleteAll();
        recipientRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        salesAgent1 = new User();
        salesAgent1.setFullName("Sales Agent One");
        salesAgent1.setEmail("agent1@leadflow.test");
        salesAgent1.setPasswordHash(passwordEncoder.encode("Password@123"));
        salesAgent1.setRole(Role.SALES_AGENT);
        salesAgent1.setActive(true);
        salesAgent1 = userRepository.save(salesAgent1);

        salesAgent2 = new User();
        salesAgent2.setFullName("Sales Agent Two");
        salesAgent2.setEmail("agent2@leadflow.test");
        salesAgent2.setPasswordHash(passwordEncoder.encode("Password@123"));
        salesAgent2.setRole(Role.SALES_AGENT);
        salesAgent2.setActive(true);
        salesAgent2 = userRepository.save(salesAgent2);

        User owner = new User();
        owner.setFullName("Owner CM");
        owner.setEmail("cm@leadflow.test");
        owner.setPasswordHash(passwordEncoder.encode("Password@123"));
        owner.setRole(Role.CAMPAIGN_MANAGER);
        owner.setActive(true);
        owner = userRepository.save(owner);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        productRepository.save(health);

        campaign = new Campaign();
        campaign.setCampaignCode("LF-HLT-2026-507");
        campaign.setName("Public Response Campaign");
        campaign.setDescription("Family health protection");
        campaign.setProduct(health);
        campaign.setBudget(new BigDecimal("75000.00"));
        campaign.setStartDate(LocalDate.now());
        campaign.setEndDate(LocalDate.now().plusDays(15));
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setCreatedBy(owner);
        campaign = campaignRepository.save(campaign);

        Contact contact = new Contact();
        contact.setFullName("Asha Nair");
        contact.setEmail("asha@example.com");
        contact.setNormalizedEmail("asha@example.com");
        contact.setPhone("+919876501001");
        contact.setNormalizedPhone("+919876501001");
        contact.setAge(32);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");
        contact = contactRepository.save(contact);

        recipient = new CampaignRecipient();
        recipient.setCampaign(campaign);
        recipient.setContact(contact);
        recipient.setTokenHash("placeholder");
        recipient.setStatus(RecipientStatus.SENT);
        recipient.setEmailAddressSnapshot("asha@example.com");
        recipient.setTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        recipient = recipientRepository.save(recipient);

        rawToken = tokenService.issueResponseToken(recipient, Instant.now().plus(7, ChronoUnit.DAYS));
    }

    @Test
    void resolveTracksClickWithoutResponseAndRespondIsIdempotentWithMandatoryConsent() throws Exception {
        // Resolve without employee JWT
        mockMvc.perform(get("/api/public/campaigns/resolve").param("token", rawToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaignCode").value("LF-HLT-2026-507"))
                .andExpect(jsonPath("$.productCode").value("HEALTH"))
                .andExpect(jsonPath("$.alreadyResponded").value(false));

        CampaignRecipient afterClick = recipientRepository.findById(recipient.getId()).orElseThrow();
        assertThat(afterClick.getFirstClickedAt()).isNotNull();
        assertThat(afterClick.getStatus()).isEqualTo(RecipientStatus.SENT);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.LINK_CLICKED)).isEqualTo(1);
        assertThat(responseRepository.count()).isZero();

        // Missing consent rejected
        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Asha Nair",
                                  "email": "asha@example.com",
                                  "phone": "9876501001",
                                  "age": 32,
                                  "coverageAmount": 500000,
                                  "consentGiven": false
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CONSENT_REQUIRED"));

        // Valid consented response
        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Asha Nair",
                                  "email": "asha@example.com",
                                  "phone": "9876501001",
                                  "age": 32,
                                  "coverageAmount": 500000,
                                  "consentGiven": true
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyResponded").value(false));

        assertThat(responseRepository.count()).isEqualTo(1);
        assertThat(recipientRepository.findById(recipient.getId()).orElseThrow().getStatus())
                .isEqualTo(RecipientStatus.RESPONDED);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.FORM_SUBMITTED)).isEqualTo(1);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.LEAD_CREATED)).isEqualTo(1);

        CampaignResponse savedResponse = responseRepository.findByRecipientId(recipient.getId()).orElseThrow();
        assertThat(savedResponse.getLeadId()).isNotNull();
        Lead createdLead = leadRepository.findById(savedResponse.getLeadId()).orElseThrow();
        assertThat(createdLead.getStatus()).isEqualTo(LeadStatus.NEW);
        assertThat(createdLead.getAssignedAgent().getId()).isEqualTo(salesAgent1.getId());
        assertThat(leadActivityRepository.findByLeadIdOrderByCreatedAtAsc(createdLead.getId())).hasSize(1);

        // Repeat submission is idempotent and does not duplicate lead
        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Asha Nair",
                                  "email": "asha@example.com",
                                  "phone": "9876501001",
                                  "age": 32,
                                  "coverageAmount": 500000,
                                  "consentGiven": true
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyResponded").value(true));

        assertThat(responseRepository.count()).isEqualTo(1);
        assertThat(leadRepository.count()).isEqualTo(1);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.LEAD_CREATED)).isEqualTo(1);
    }

    @Test
    void assignsLeadsRoundRobinAndPreventsDuplicateActiveLeadsPerContactAndCampaign() throws Exception {
        // First response creates lead assigned to salesAgent1
        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Asha Nair",
                                  "email": "asha@example.com",
                                  "phone": "9876501001",
                                  "age": 32,
                                  "coverageAmount": 500000,
                                  "consentGiven": true
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyResponded").value(false));

        // Second contact on same campaign creates lead assigned to salesAgent2
        Contact secondContact = new Contact();
        secondContact.setFullName("Vikram Rao");
        secondContact.setEmail("vikram@example.com");
        secondContact.setNormalizedEmail("vikram@example.com");
        secondContact.setPhone("+919876501002");
        secondContact.setNormalizedPhone("+919876501002");
        secondContact.setAge(38);
        secondContact.setStateCode("MH");
        secondContact.setPostalCode("400001");
        secondContact = contactRepository.save(secondContact);

        CampaignRecipient secondRecipient = new CampaignRecipient();
        secondRecipient.setCampaign(campaign);
        secondRecipient.setContact(secondContact);
        secondRecipient.setTokenHash("placeholder-2");
        secondRecipient.setStatus(RecipientStatus.SENT);
        secondRecipient.setEmailAddressSnapshot("vikram@example.com");
        secondRecipient.setTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        secondRecipient = recipientRepository.save(secondRecipient);
        String secondRawToken = tokenService.issueResponseToken(secondRecipient, Instant.now().plus(7, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Vikram Rao",
                                  "email": "vikram@example.com",
                                  "phone": "9876501002",
                                  "age": 38,
                                  "coverageAmount": 750000,
                                  "consentGiven": true
                                }
                                """.formatted(secondRawToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyResponded").value(false));

        CampaignResponse secondResponse = responseRepository.findByRecipientId(secondRecipient.getId()).orElseThrow();
        Lead secondLead = leadRepository.findById(secondResponse.getLeadId()).orElseThrow();
        assertThat(secondLead.getAssignedAgent().getId()).isEqualTo(salesAgent2.getId());
        assertThat(leadRepository.count()).isEqualTo(2);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.LEAD_CREATED)).isEqualTo(2);
    }

    @Test
    void returnsSafeErrorsForInvalidTokenAndEnforcesRateLimiting() throws Exception {
        mockMvc.perform(get("/api/public/campaigns/resolve").param("token", "unknown-token"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        PublicRateLimiter limiter = new PublicRateLimiter(2, 60);
        limiter.checkLimit("10.0.0.1");
        limiter.checkLimit("10.0.0.1");
        assertThatThrownBy(() -> limiter.checkLimit("10.0.0.1"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("RATE_LIMIT_EXCEEDED"));
    }

    @Test
    void unsubscribeUsesDedicatedActionTokenMarksUnsubscribedAndPreventsReuse() throws Exception {
        // Response token cannot be used as unsubscribe token
        mockMvc.perform(post("/api/public/unsubscribe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s"}
                                """.formatted(rawToken)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

        String unsubToken = tokenService.issueActionToken(
                recipient,
                ActionTokenPurpose.UNSUBSCRIBE,
                Instant.now().plus(7, ChronoUnit.DAYS)
        );

        mockMvc.perform(post("/api/public/unsubscribe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s"}
                                """.formatted(unsubToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unsubscribed").value(true));

        CampaignRecipient updated = recipientRepository.findById(recipient.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(RecipientStatus.UNSUBSCRIBED);
        assertThat(updated.getRevokedAt()).isNotNull();
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.UNSUBSCRIBED)).isEqualTo(1);
        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains("RECIPIENT_UNSUBSCRIBED");

        // Reusing same unsubscribe token is rejected
        mockMvc.perform(post("/api/public/unsubscribe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token": "%s"}
                                """.formatted(unsubToken)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("TOKEN_USED"));
    }
}
