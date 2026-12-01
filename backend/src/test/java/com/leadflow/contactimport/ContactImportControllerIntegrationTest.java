package com.leadflow.contactimport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadflow.audit.AuditLogRepository;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.security.JwtService;
import com.leadflow.storage.StorageService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContactImportControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ContactImportRepository contactImportRepository;

    @Autowired
    private CampaignRecipientRepository campaignRecipientRepository;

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
    private StorageService storageService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User ownerCm;
    private User otherCm;
    private Campaign campaign;

    @BeforeEach
    void setUp() {
        auditLogRepository.deleteAll();
        campaignRecipientRepository.deleteAll();
        contactImportRepository.deleteAll();
        contactRepository.deleteAll();
        campaignRepository.deleteAll();
        productRepository.deleteAll();
        userRepository.deleteAll();

        ownerCm = saveUser("Owner CM", "owner.cm@leadflow.test", Role.CAMPAIGN_MANAGER);
        otherCm = saveUser("Other CM", "other.cm@leadflow.test", Role.CAMPAIGN_MANAGER);

        Product health = new Product();
        health.setProductCode(ProductCode.HEALTH);
        health.setProductName("Health Shield Insurance");
        health.setActive(true);
        productRepository.save(health);

        campaign = new Campaign();
        campaign.setCampaignCode("LF-HLT-2026-401");
        campaign.setName("CSV Import Campaign");
        campaign.setProduct(health);
        campaign.setBudget(new BigDecimal("50000.00"));
        campaign.setStartDate(LocalDate.now());
        campaign.setEndDate(LocalDate.now().plusDays(15));
        campaign.setStatus(CampaignStatus.APPROVED);
        campaign.setCreatedBy(ownerCm);
        campaign = campaignRepository.save(campaign);
    }

    @Test
    void ownerCanUploadValidCsvAndFileIsStored() throws Exception {
        String token = jwtService.generateToken(ownerCm);
        String csvContent = "full_name,email,phone,age,state,postal_code\n"
                + "Asha Nair,asha@example.com,9876543210,32,KA,560001\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "contacts.csv",
                "text/csv",
                csvContent.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult result = mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.campaignId").value(campaign.getId()))
                .andExpect(jsonPath("$.originalFileName").value("contacts.csv"))
                .andExpect(jsonPath("$.importStatus").value("COMPLETED"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String storedKey = body.get("storedFileKey").asText();
        assertThat(storedKey).startsWith("campaigns/" + campaign.getId() + "/");
        assertThat(new String(storageService.load(storedKey), StandardCharsets.UTF_8)).isEqualTo(csvContent);
        storageService.delete(storedKey);

        assertThat(auditLogRepository.findAll())
                .extracting(log -> log.getAction())
                .contains("CONTACT_IMPORT_COMPLETED");

        // Owner can list imported campaign contacts; another Campaign Manager is forbidden
        mockMvc.perform(get("/api/campaigns/" + campaign.getId() + "/contacts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].fullName").value("Asha Nair"))
                .andExpect(jsonPath("$.items[0].email").value("asha@example.com"))
                .andExpect(jsonPath("$.items[0].phone").value("+919876543210"))
                .andExpect(jsonPath("$.items[0].recipientStatus").value("PENDING"));

        String otherToken = jwtService.generateToken(otherCm);
        mockMvc.perform(get("/api/campaigns/" + campaign.getId() + "/contacts")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsNonCsvMissingHeadersMalformedCsvAndUnauthorizedOwner() throws Exception {
        String ownerToken = jwtService.generateToken(ownerCm);
        String otherToken = jwtService.generateToken(otherCm);

        // Other Campaign Manager is forbidden
        MockMultipartFile validFile = new MockMultipartFile(
                "file",
                "contacts.csv",
                "text/csv",
                "full_name,email,phone,age,state,postal_code\n".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(validFile)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Non-CSV extension
        MockMultipartFile txtFile = new MockMultipartFile(
                "file",
                "contacts.txt",
                "text/plain",
                "full_name,email,phone,age,state,postal_code\n".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(txtFile)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"));

        // Missing required headers
        MockMultipartFile missingHeaders = new MockMultipartFile(
                "file",
                "bad-headers.csv",
                "text/csv",
                "full_name,email\nAsha,asha@example.com\n".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(missingHeaders)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MISSING_CSV_HEADERS"));

        // Malformed CSV (unclosed quote in header)
        MockMultipartFile malformed = new MockMultipartFile(
                "file",
                "malformed.csv",
                "text/csv",
                "\"full_name,email,phone,age,state,postal_code\n".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(malformed)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_CSV"));
    }

    @Test
    void recordsRowLevelValidationErrorsWithoutFailingValidRows() throws Exception {
        String token = jwtService.generateToken(ownerCm);
        String csvContent = """
                full_name,email,phone,age,state,postal_code
                Aarav Sharma,aarav@example.com,+91 9876501001,31,KA,560001
                Bad Row,not-an-email,12345,15,ZZ,5600
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "mixed.csv",
                "text/csv",
                csvContent.getBytes(StandardCharsets.UTF_8)
        );

        MvcResult result = mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.validationReport.errors[0].rowNumber").value(3))
                .andExpect(jsonPath("$.validationReport.errors[0].errorCode").value("INVALID_EMAIL"))
                .andReturn();

        String storedKey = objectMapper.readTree(result.getResponse().getContentAsString()).get("storedFileKey").asText();
        storageService.delete(storedKey);
    }

    @Test
    void detectsIntraCsvAndDatabaseDuplicatesWithoutOverwritingExistingContacts() throws Exception {
        String token = jwtService.generateToken(ownerCm);

        String firstCsv = """
                full_name,email,phone,age,state,postal_code
                Aarav Sharma,aarav.sharma@example.test,+919876501001,31,KA,560001
                Aarav Duplicate Email,AARAV.SHARMA@example.test,9876501099,31,KA,560001
                Aarav Duplicate Phone,other.email@example.test,9876501001,29,KL,682001
                Meera Nair,meera.nair@example.test,9876501002,28,KL,682001
                """;

        MvcResult firstResult = mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(new MockMultipartFile(
                                "file",
                                "duplicates.csv",
                                "text/csv",
                                firstCsv.getBytes(StandardCharsets.UTF_8)
                        ))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalRows").value(4))
                .andExpect(jsonPath("$.acceptedCount").value(2))
                .andExpect(jsonPath("$.duplicateCount").value(2))
                .andExpect(jsonPath("$.rejectedCount").value(0))
                .andExpect(jsonPath("$.validationReport.duplicates[0].errorCode").value("DUPLICATE_IN_FILE"))
                .andExpect(jsonPath("$.validationReport.duplicates[1].errorCode").value("DUPLICATE_IN_FILE"))
                .andReturn();

        storageService.delete(objectMapper.readTree(firstResult.getResponse().getContentAsString()).get("storedFileKey").asText());

        // Retry with modified name/age for existing contacts -> must be flagged DUPLICATE_IN_DATABASE and never overwrite
        String retryCsv = """
                full_name,email,phone,age,state,postal_code
                Changed Name,aarav.sharma@example.test,9876501088,55,MH,400001
                Another Name,new.email@example.test,+91 9876501002,45,TN,600001
                """;

        MvcResult retryResult = mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(new MockMultipartFile(
                                "file",
                                "retry.csv",
                                "text/csv",
                                retryCsv.getBytes(StandardCharsets.UTF_8)
                        ))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalRows").value(2))
                .andExpect(jsonPath("$.acceptedCount").value(0))
                .andExpect(jsonPath("$.duplicateCount").value(2))
                .andExpect(jsonPath("$.validationReport.duplicates[0].errorCode").value("DUPLICATE_IN_DATABASE"))
                .andExpect(jsonPath("$.validationReport.duplicates[1].errorCode").value("DUPLICATE_IN_DATABASE"))
                .andReturn();

        storageService.delete(objectMapper.readTree(retryResult.getResponse().getContentAsString()).get("storedFileKey").asText());

        assertThat(contactRepository.count()).isEqualTo(2);
        assertThat(campaignRecipientRepository.count()).isEqualTo(2);
        Contact aarav = contactRepository.findByNormalizedEmailOrNormalizedPhone("aarav.sharma@example.test", "").orElseThrow();
        assertThat(aarav.getFullName()).isEqualTo("Aarav Sharma");
        assertThat(aarav.getAge()).isEqualTo(31);
    }

    @Test
    void listsImportsPersistsFullReportAndSanitizesCsvDownloads() throws Exception {
        String token = jwtService.generateToken(ownerCm);
        String otherToken = jwtService.generateToken(otherCm);

        String csvContent = """
                full_name,email,phone,age,state,postal_code
                Aarav Sharma,aarav@example.com,9876501001,31,KA,560001
                =HYPERLINK("http://evil"),bad-email,12345,15,ZZ,5600
                +Duplicate,aarav@example.com,9876501009,31,KA,560001
                """;

        MvcResult uploadResult = mockMvc.perform(multipart("/api/campaigns/" + campaign.getId() + "/imports")
                        .file(new MockMultipartFile(
                                "file",
                                "formula-test.csv",
                                "text/csv",
                                csvContent.getBytes(StandardCharsets.UTF_8)
                        ))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.validationReport.rows.length()").value(3))
                .andReturn();

        JsonNode uploaded = objectMapper.readTree(uploadResult.getResponse().getContentAsString());
        long importId = uploaded.get("id").asLong();
        storageService.delete(uploaded.get("storedFileKey").asText());

        // List campaign imports
        mockMvc.perform(get("/api/campaigns/" + campaign.getId() + "/imports")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(importId));

        // Get persisted JSON report
        mockMvc.perform(get("/api/imports/" + importId + "/report")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.validationReport.rows[0].status").value("ACCEPTED"))
                .andExpect(jsonPath("$.validationReport.rows[1].status").value("REJECTED"))
                .andExpect(jsonPath("$.validationReport.rows[2].status").value("DUPLICATE"));

        // Other Campaign Manager is forbidden
        mockMvc.perform(get("/api/imports/" + importId + "/report")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Full CSV download escapes formula prefixes
        MvcResult fullDownload = mockMvc.perform(get("/api/imports/" + importId + "/report/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String fullCsv = fullDownload.getResponse().getContentAsString();
        assertThat(fullCsv).contains("ACCEPTED");
        assertThat(fullCsv).contains("REJECTED");
        assertThat(fullCsv).contains("DUPLICATE");
        assertThat(fullCsv).contains("'=HYPERLINK");
        assertThat(fullCsv).contains("'+Duplicate");

        // Rejected/duplicate-only CSV download excludes ACCEPTED rows
        MvcResult rejectedDownload = mockMvc.perform(get("/api/imports/" + importId + "/report/rejected/download")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();

        String rejectedCsv = rejectedDownload.getResponse().getContentAsString();
        assertThat(rejectedCsv).doesNotContain("ACCEPTED");
        assertThat(rejectedCsv).contains("REJECTED");
        assertThat(rejectedCsv).contains("DUPLICATE");
        assertThat(rejectedCsv).contains("'=HYPERLINK");
    }

    private User saveUser(String fullName, String email, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("Password@123"));
        user.setRole(role);
        user.setActive(true);
        return userRepository.save(user);
    }
}
