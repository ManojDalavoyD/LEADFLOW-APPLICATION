package com.leadflow.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class EmailWebhookControllerIntegrationTest {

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
    private RecipientTokenService tokenService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Campaign campaign;
    private CampaignRecipient recipientOne;
    private CampaignRecipient recipientTwo;

    @BeforeEach
    void setUp() {
        campaignEventRepository.deleteAll();
        emailMessageRepository.deleteAll();
        actionTokenRepository.deleteAll();
        recipientRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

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
        campaign.setCampaignCode("LF-HLT-2026-505");
        campaign.setName("Webhook Test Campaign");
        campaign.setProduct(health);
        campaign.setBudget(new BigDecimal("50000.00"));
        campaign.setStartDate(LocalDate.now());
        campaign.setEndDate(LocalDate.now().plusDays(10));
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setCreatedBy(owner);
        campaign = campaignRepository.save(campaign);

        recipientOne = saveSentMessage(campaign, "asha@example.com", "+919876501001", "provider-msg-1");
        recipientTwo = saveSentMessage(campaign, "bounce@example.com", "+919876501002", "provider-msg-2");
    }

    @Test
    void rejectsUnauthenticatedOrInvalidWebhookSecret() throws Exception {
        mockMvc.perform(post("/api/email/provider-webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"providerMessageId":"provider-msg-1","eventType":"DELIVERED"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SECRET"));

        mockMvc.perform(post("/api/email/provider-webhook")
                        .header("X-Webhook-Secret", "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"providerMessageId":"provider-msg-1","eventType":"DELIVERED"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_WEBHOOK_SECRET"));
    }

    @Test
    void processesDeliveryAndBounceEventsIdempotently() throws Exception {
        // Valid DELIVERED webhook
        mockMvc.perform(post("/api/email/provider-webhook")
                        .header("X-Webhook-Secret", "test-webhook-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"providerMessageId":"provider-msg-1","eventType":"DELIVERED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.idempotent").value(false));

        // Idempotent duplicate DELIVERED webhook
        mockMvc.perform(post("/api/email/provider-webhook")
                        .header("X-Webhook-Secret", "test-webhook-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"providerMessageId":"provider-msg-1","eventType":"DELIVERED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idempotent").value(true));

        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.EMAIL_DELIVERED)).isEqualTo(1);
        assertThat(recipientRepository.findById(recipientOne.getId()).orElseThrow().getStatus())
                .isEqualTo(RecipientStatus.DELIVERED);

        // Valid BOUNCED webhook
        mockMvc.perform(post("/api/email/provider-webhook")
                        .header("X-Webhook-Secret", "test-webhook-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"providerMessageId":"provider-msg-2","eventType":"BOUNCED","reason":"Mailbox unavailable"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOUNCED"))
                .andExpect(jsonPath("$.idempotent").value(false));

        assertThat(campaignEventRepository.countByCampaignIdAndEventType(
                campaign.getId(), CampaignEventType.EMAIL_BOUNCED)).isEqualTo(1);
        assertThat(recipientRepository.findById(recipientTwo.getId()).orElseThrow().getStatus())
                .isEqualTo(RecipientStatus.BOUNCED);
        assertThat(emailMessageRepository.findByProviderMessageId("provider-msg-2").orElseThrow().getErrorMessage())
                .isEqualTo("Mailbox unavailable");
    }

    private CampaignRecipient saveSentMessage(Campaign campaign, String email, String phone, String providerMsgId) {
        Contact c = new Contact();
        c.setFullName("Test Contact");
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
        r.setStatus(RecipientStatus.SENT);
        r.setEmailAddressSnapshot(email);
        r.setTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
        r = recipientRepository.save(r);

        EmailMessage msg = new EmailMessage();
        msg.setRecipient(r);
        msg.setProvider(EmailProvider.MAILPIT);
        msg.setProviderMessageId(providerMsgId);
        msg.setRecipientEmail(email);
        msg.setSubject("Campaign Offer");
        msg.setStatus(EmailMessageStatus.SENT);
        msg.setSentAt(Instant.now());
        emailMessageRepository.save(msg);

        return r;
    }
}
