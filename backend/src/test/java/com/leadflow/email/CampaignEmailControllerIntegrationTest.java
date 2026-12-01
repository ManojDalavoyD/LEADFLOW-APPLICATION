package com.leadflow.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.leadflow.audit.AuditLogRepository;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientActionTokenRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.recipient.RecipientTokenService;
import com.leadflow.security.JwtService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CampaignEmailControllerIntegrationTest {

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
    private RecipientActionTokenRepository actionTokenRepository;

    @Autowired
    private EmailMessageRepository emailMessageRepository;

    @Autowired
    private CampaignEventRepository campaignEventRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private RecipientTokenService tokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private EmailService emailService;

    private User ownerCm;
    private Campaign approvedCampaign;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        campaignEventRepository.deleteAll();
        emailMessageRepository.deleteAll();
        actionTokenRepository.deleteAll();
        recipientRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        ownerCm = new User();
        ownerCm.setFullName("Owner CM");
        ownerCm.setEmail("cm@leadflow.test");
        ownerCm.setPasswordHash(passwordEncoder.encode("Password@123"));
        ownerCm.setRole(Role.CAMPAIGN_MANAGER);
        ownerCm.setActive(true);
        ownerCm = userRepository.save(ownerCm);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        productRepository.save(health);

        approvedCampaign = new Campaign();
        approvedCampaign.setCampaignCode("LF-HLT-2026-504");
        approvedCampaign.setName("Health Shield Send Test");
        approvedCampaign.setDescription("Family health offer");
        approvedCampaign.setProduct(health);
        approvedCampaign.setBudget(new BigDecimal("100000.00"));
        approvedCampaign.setStartDate(LocalDate.now());
        approvedCampaign.setEndDate(LocalDate.now().plusDays(15));
        approvedCampaign.setStatus(CampaignStatus.APPROVED);
        approvedCampaign.setCreatedBy(ownerCm);
        approvedCampaign = campaignRepository.save(approvedCampaign);

        saveRecipient(approvedCampaign, "Asha Nair", "asha@example.com", "+919876501001", RecipientStatus.PENDING);
        saveRecipient(approvedCampaign, "Opted Out", "unsub@example.com", "+919876501002", RecipientStatus.UNSUBSCRIBED);
    }

    @Test
    void sendsEmailsOnlyToEligiblePendingRecipientsAndUpdatesStatistics() throws Exception {
        String token = jwtService.generateToken(ownerCm);
        when(emailService.sendCampaignEmail(any(EmailDispatchRequest.class)))
                .thenReturn(new EmailDispatchResult("MAILPIT", "msg-123"));

        mockMvc.perform(post("/api/campaigns/" + approvedCampaign.getId() + "/send")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleCount").value(1))
                .andExpect(jsonPath("$.sentCount").value(1))
                .andExpect(jsonPath("$.failedCount").value(0));

        verify(emailService, times(1)).sendCampaignEmail(any(EmailDispatchRequest.class));
        assertThat(emailMessageRepository.count()).isEqualTo(1);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                approvedCampaign.getId(), CampaignEventType.EMAIL_QUEUED)).isEqualTo(1);
        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                approvedCampaign.getId(), CampaignEventType.EMAIL_SENT)).isEqualTo(1);
        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains("CAMPAIGN_EMAILS_SENT");

        mockMvc.perform(get("/api/campaigns/" + approvedCampaign.getId() + "/email-statistics")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecipients").value(2))
                .andExpect(jsonPath("$.pendingCount").value(0))
                .andExpect(jsonPath("$.sentCount").value(1))
                .andExpect(jsonPath("$.unsubscribedCount").value(1));
    }

    @Test
    void blocksSendingForDraftCompletedOrExpiredCampaigns() throws Exception {
        String token = jwtService.generateToken(ownerCm);

        approvedCampaign.setStatus(CampaignStatus.DRAFT);
        campaignRepository.save(approvedCampaign);
        mockMvc.perform(post("/api/campaigns/" + approvedCampaign.getId() + "/send")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_NOT_SENDABLE"));

        approvedCampaign.setStatus(CampaignStatus.ACTIVE);
        approvedCampaign.setEndDate(LocalDate.now().minusDays(1));
        campaignRepository.save(approvedCampaign);
        mockMvc.perform(post("/api/campaigns/" + approvedCampaign.getId() + "/send")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CAMPAIGN_EXPIRED"));
    }

    private void saveRecipient(
            Campaign campaign,
            String name,
            String email,
            String phone,
            RecipientStatus status
    ) {
        Contact c = new Contact();
        c.setFullName(name);
        c.setEmail(email);
        c.setNormalizedEmail(email);
        c.setPhone(phone);
        c.setNormalizedPhone(phone);
        c.setAge(30);
        c.setStateCode("KA");
        c.setPostalCode("560001");
        c = contactRepository.save(c);

        CampaignRecipient r = new CampaignRecipient();
        r.setCampaign(campaign);
        r.setContact(c);
        r.setTokenHash(tokenService.generateToken().tokenHash());
        r.setStatus(status);
        r.setEmailAddressSnapshot(email);
        r.setTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        recipientRepository.save(r);
    }
}
