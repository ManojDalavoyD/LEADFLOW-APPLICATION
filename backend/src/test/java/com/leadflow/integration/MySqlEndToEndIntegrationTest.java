package com.leadflow.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientTokenService;
import com.leadflow.security.JwtService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("mysql-it")
class MySqlEndToEndIntegrationTest {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("leadflow_it")
            .withUsername("leadflow")
            .withPassword("leadflow_it_pass");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CampaignRecipientRepository recipientRepository;

    @Autowired
    private RecipientTokenService tokenService;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    @Test
    void verifiesFlywayRbacOwnershipImportResponseQuotingUnderwritingAndConversionOnMySql8() throws Exception {
        User admin = createUser("it.admin@leadflow.test", Role.ADMIN);
        User mm = createUser("it.mm@leadflow.test", Role.MARKETING_MANAGER);
        User cm1 = createUser("it.cm1@leadflow.test", Role.CAMPAIGN_MANAGER);
        User cm2 = createUser("it.cm2@leadflow.test", Role.CAMPAIGN_MANAGER);
        User agent1 = createUser("it.agent1@leadflow.test", Role.SALES_AGENT);
        User agent2 = createUser("it.agent2@leadflow.test", Role.SALES_AGENT);
        User uw = createUser("it.uw@leadflow.test", Role.UNDERWRITER);

        String adminToken = jwtService.generateToken(admin);
        String mmToken = jwtService.generateToken(mm);
        String cm1Token = jwtService.generateToken(cm1);
        String cm2Token = jwtService.generateToken(cm2);
        String agent1Token = jwtService.generateToken(agent1);
        String agent2Token = jwtService.generateToken(agent2);
        String uwToken = jwtService.generateToken(uw);

        // Negative security checks
        mockMvc.perform(get("/api/leads")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/audit-logs").header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isForbidden());

        // 1. Campaign Manager 1 creates LIFE campaign and submits for approval
        String campaignPayload = """
                {
                  "campaignCode": "IT-LIFE-01",
                  "name": "MySQL IT Life Campaign",
                  "productCode": "LIFE",
                  "description": "Integration test campaign",
                  "budget": 50000.00,
                  "emailSubject": "Life Secure Offer",
                  "emailBody": "<p>Hello {{fullName}}</p>",
                  "startDate": "%s",
                  "endDate": "%s"
                }
                """.formatted(LocalDate.now(), LocalDate.now().plusDays(15));

        String createdCampaignJson = mockMvc.perform(post("/api/campaigns")
                        .header("Authorization", "Bearer " + cm1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(campaignPayload))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long campaignId = jsonMapper.readTree(createdCampaignJson).get("id").asLong();

        // Ownership check: CM2 cannot submit CM1's campaign
        mockMvc.perform(post("/api/campaigns/{id}/submit", campaignId)
                        .header("Authorization", "Bearer " + cm2Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/campaigns/{id}/submit", campaignId)
                        .header("Authorization", "Bearer " + cm1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        // 2. Marketing Manager approves -> APPROVED, Campaign Manager activates -> ACTIVE
        mockMvc.perform(post("/api/campaigns/{id}/approve", campaignId)
                        .header("Authorization", "Bearer " + mmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/campaigns/{id}/activate", campaignId)
                        .header("Authorization", "Bearer " + cm1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 3. CSV Import (1 accepted, 1 duplicate, 1 rejected)
        String csv = String.join("\n",
                "full_name,email,phone,age,state,postal_code",
                "Riya Patel,riya.it@example.com,+919876543210,52,KA,560001",
                "Riya Dup,riya.it@example.com,+919876543210,52,KA,560001",
                "Minor User,minor.it@example.com,+919876543211,16,KA,560001");
        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "it-contacts.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/campaigns/{id}/imports", campaignId)
                        .file(csvFile)
                        .header("Authorization", "Bearer " + cm1Token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1));

        // 4. Issue valid response token for imported recipient & submit public response
        CampaignRecipient recipient = recipientRepository.findByCampaignId(campaignId,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent().getFirst();
        String rawResponseToken = tokenService.issueResponseToken(
                recipient, Instant.now().plus(5, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/public/campaigns/respond")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "fullName": "Riya Patel",
                                  "email": "riya.it@example.com",
                                  "phone": "+919876543210",
                                  "age": 52,
                                  "coverageAmount": 8000000.00,
                                  "consentGiven": true
                                }
                                """.formatted(rawResponseToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadyResponded").value(false));

        // Find assigned agent from MySQL leads
        String agent1LeadsJson = mockMvc.perform(get("/api/leads")
                        .header("Authorization", "Bearer " + agent1Token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode agent1Items = jsonMapper.readTree(agent1LeadsJson).get("items");

        String assignedToken;
        String otherToken;
        long leadId;
        if (!agent1Items.isEmpty()) {
            leadId = agent1Items.get(0).get("id").asLong();
            assignedToken = agent1Token;
            otherToken = agent2Token;
        } else {
            String agent2LeadsJson = mockMvc.perform(get("/api/leads")
                            .header("Authorization", "Bearer " + agent2Token))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            leadId = jsonMapper.readTree(agent2LeadsJson).get("items").get(0).get("id").asLong();
            assignedToken = agent2Token;
            otherToken = agent1Token;
        }

        // Negative ownership check: non-assigned agent cannot quote
        mockMvc.perform(post("/api/leads/{id}/quotes", leadId)
                        .header("Authorization", "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coverageAmount\":8000000.00}"))
                .andExpect(status().isForbidden());

        // 5. Admin lowers LIFE approval threshold to 25000.00; assigned agent generates quote -> PENDING_UNDERWRITING
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/pricing/thresholds")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"thresholds\":{\"LIFE\":25000.00}}"))
                .andExpect(status().isOk());

        String quoteJson = mockMvc.perform(post("/api/leads/{id}/quotes", leadId)
                        .header("Authorization", "Bearer " + assignedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"coverageAmount\":8000000.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING_UNDERWRITING"))
                .andReturn().getResponse().getContentAsString();
        long quoteId = jsonMapper.readTree(quoteJson).get("id").asLong();

        // 6. Underwriter approves quote
        mockMvc.perform(get("/api/underwriting/queue")
                        .header("Authorization", "Bearer " + uwToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quote.id").value(quoteId));

        mockMvc.perform(post("/api/quotes/{id}/underwriting-decision", quoteId)
                        .header("Authorization", "Bearer " + uwToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\",\"reason\":\"Approved in MySQL IT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("APPROVED"));

        // 7. Assigned agent converts lead -> Customer & Conversion persisted, duplicate prevented
        mockMvc.perform(post("/api/leads/{id}/convert", leadId)
                        .header("Authorization", "Bearer " + assignedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":" + quoteId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.leadId").value(leadId))
                .andExpect(jsonPath("$.quoteId").value(quoteId));

        mockMvc.perform(post("/api/leads/{id}/convert", leadId)
                        .header("Authorization", "Bearer " + assignedToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quoteId\":" + quoteId + "}"))
                .andExpect(status().isConflict());

        // 8. Admin verifies audit log recorded LEAD_CONVERTED
        String auditJson = mockMvc.perform(get("/api/audit-logs")
                        .param("action", "LEAD_CONVERTED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(jsonMapper.readTree(auditJson).get("items")).isNotEmpty();
    }

    private User createUser(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            User user = new User();
            user.setFullName(role.name() + " IT");
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode("Password@123"));
            user.setRole(role);
            user.setActive(true);
            return userRepository.save(user);
        });
    }
}
