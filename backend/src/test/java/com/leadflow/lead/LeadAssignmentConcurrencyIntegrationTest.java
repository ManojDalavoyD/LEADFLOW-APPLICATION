package com.leadflow.lead;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadflow.audit.AuditLogRepository;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.response.CampaignResponse;
import com.leadflow.response.CampaignResponseRepository;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class LeadAssignmentConcurrencyIntegrationTest {

    @Autowired
    private LeadAssignmentService leadAssignmentService;

    @Autowired
    private LeadRepository leadRepository;

    @Autowired
    private LeadActivityRepository leadActivityRepository;

    @Autowired
    private CampaignResponseRepository responseRepository;

    @Autowired
    private CampaignRecipientRepository recipientRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private CampaignRepository campaignRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SystemSettingRepository systemSettingRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Campaign campaign;
    private User agent1;
    private User agent2;
    private User agent3;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        responseRepository.deleteAll();
        leadActivityRepository.deleteAll();
        leadRepository.deleteAll();
        systemSettingRepository.deleteAll();
        recipientRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        User owner = saveUser("Owner CM", "cm@leadflow.test", Role.CAMPAIGN_MANAGER, true);
        agent1 = saveUser("Agent One", "agent1@leadflow.test", Role.SALES_AGENT, true);
        agent2 = saveUser("Agent Two", "agent2@leadflow.test", Role.SALES_AGENT, true);
        agent3 = saveUser("Agent Three", "agent3@leadflow.test", Role.SALES_AGENT, true);
        saveUser("Inactive Agent", "inactive@leadflow.test", Role.SALES_AGENT, false);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        health = productRepository.save(health);

        campaign = new Campaign();
        campaign.setCampaignCode("LF-HLT-2026-602");
        campaign.setName("Round Robin Campaign");
        campaign.setProduct(health);
        campaign.setBudget(new BigDecimal("50000.00"));
        campaign.setStartDate(LocalDate.now());
        campaign.setEndDate(LocalDate.now().plusDays(10));
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setCreatedBy(owner);
        campaign = campaignRepository.save(campaign);

        SystemSetting cursor = new SystemSetting();
        cursor.setSettingKey(LeadAssignmentService.ROUND_ROBIN_CURSOR_KEY);
        Map<String, Object> value = new HashMap<>();
        value.put(LeadAssignmentService.LAST_ASSIGNED_AGENT_ID_FIELD, null);
        cursor.setSettingValue(value);
        systemSettingRepository.save(cursor);
    }

    @Test
    void concurrentLeadCreationsDistributeEvenlyAcrossActiveAgentsWithoutCursorCollisions() throws Exception {
        int totalSubmissions = 6;
        List<CampaignResponse> responses = new ArrayList<>();
        for (int i = 0; i < totalSubmissions; i++) {
            Contact contact = new Contact();
            contact.setFullName("Customer " + i);
            contact.setEmail("customer" + i + "@example.com");
            contact.setNormalizedEmail("customer" + i + "@example.com");
            contact.setPhone("+91987650200" + i);
            contact.setNormalizedPhone("+91987650200" + i);
            contact.setAge(30 + i);
            contact.setStateCode("KA");
            contact.setPostalCode("560001");
            contact = contactRepository.save(contact);

            CampaignRecipient recipient = new CampaignRecipient();
            recipient.setCampaign(campaign);
            recipient.setContact(contact);
            recipient.setTokenHash("hash-" + i);
            recipient.setStatus(RecipientStatus.RESPONDED);
            recipient.setEmailAddressSnapshot(contact.getEmail());
            recipient.setTokenExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
            recipient = recipientRepository.save(recipient);

            CampaignResponse response = new CampaignResponse();
            response.setCampaign(campaign);
            response.setRecipient(recipient);
            response.setContact(contact);
            response.setSubmittedName(contact.getFullName());
            response.setSubmittedEmail(contact.getEmail());
            response.setSubmittedPhone(contact.getPhone());
            response.setSubmittedAge(contact.getAge());
            response.setSubmittedCoverage(new BigDecimal("500000.00"));
            response.setConsentGiven(true);
            response.setConsentAt(Instant.now());
            responses.add(responseRepository.save(response));
        }

        ExecutorService pool = Executors.newFixedThreadPool(totalSubmissions);
        CountDownLatch ready = new CountDownLatch(totalSubmissions);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<LeadCreationResult>> futures = new ArrayList<>();

        for (CampaignResponse response : responses) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return leadAssignmentService.createOrReuseLeadFromResponse(response);
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        for (Future<LeadCreationResult> future : futures) {
            LeadCreationResult result = future.get(10, TimeUnit.SECONDS);
            assertThat(result.created()).isTrue();
        }
        pool.shutdown();

        List<Lead> leads = leadRepository.findAll();
        assertThat(leads).hasSize(totalSubmissions);

        Map<Long, Long> countsByAgent = leads.stream()
                .collect(Collectors.groupingBy(l -> l.getAssignedAgent().getId(), Collectors.counting()));
        assertThat(countsByAgent).containsEntry(agent1.getId(), 2L);
        assertThat(countsByAgent).containsEntry(agent2.getId(), 2L);
        assertThat(countsByAgent).containsEntry(agent3.getId(), 2L);
    }

    private User saveUser(String name, String email, Role role, boolean active) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password@123"));
        user.setRole(role);
        user.setActive(active);
        return userRepository.save(user);
    }
}
