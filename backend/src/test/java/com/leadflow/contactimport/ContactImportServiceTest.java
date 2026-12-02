package com.leadflow.contactimport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientTokenService;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.storage.StorageService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ContactImportServiceTest {

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ContactImportRepository contactImportRepository;

    @Mock
    private ContactRepository contactRepository;

    @Mock
    private CampaignRecipientRepository campaignRecipientRepository;

    @Mock
    private RecipientTokenService recipientTokenService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnershipService ownershipService;

    @Mock
    private StorageService storageService;

    @Mock
    private AuditService auditService;

    private ContactImportService service;

    @BeforeEach
    void setUp() {
        CsvRowValidator csvRowValidator = new CsvRowValidator(new IndiaContactValidator(), 18, 100);
        service = new ContactImportService(
                campaignRepository,
                contactImportRepository,
                contactRepository,
                campaignRecipientRepository,
                recipientTokenService,
                userRepository,
                ownershipService,
                storageService,
                auditService,
                csvRowValidator,
                5_242_880L);
    }

    @Test
    void uploadCsvCategorizesAcceptedRejectedAndDuplicates() {
        User owner = new User();
        owner.setId(3L);
        owner.setEmail("cm@leadflow.test");
        owner.setRole(Role.CAMPAIGN_MANAGER);
        owner.setActive(true);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(owner);

        Campaign campaign = new Campaign();
        campaign.setId(10L);
        campaign.setCreatedBy(owner);
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setEndDate(LocalDate.now().plusDays(10));

        String csv = String.join("\n",
                "full_name,email,phone,age,state,postal_code",
                "Asha Rao,asha@example.com,+919876543210,32,KA,560001",
                "Asha Dup,asha@example.com,+919876543210,32,KA,560001",
                "Bad Age,bad@example.com,+919876543211,15,KA,560001");
        MockMultipartFile file = new MockMultipartFile(
                "file", "contacts.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));
        when(userRepository.findById(3L)).thenReturn(Optional.of(owner));
        when(storageService.store(anyString(), anyString(), any())).thenReturn("imports/10/contacts.csv");
        when(contactRepository.findByNormalizedEmailOrNormalizedPhone(anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(contactRepository.save(any(Contact.class))).thenAnswer(inv -> {
            Contact c = inv.getArgument(0);
            c.setId(100L);
            return c;
        });
        when(campaignRecipientRepository.existsByCampaignIdAndContactId(10L, 100L)).thenReturn(false);
        when(recipientTokenService.generateToken())
                .thenReturn(new RecipientTokenService.GeneratedToken("raw-tok", "hash-tok"));
        when(campaignRecipientRepository.save(any(CampaignRecipient.class))).thenAnswer(inv -> inv.getArgument(0));
        when(contactImportRepository.save(any(ContactImport.class))).thenAnswer(inv -> {
            ContactImport ci = inv.getArgument(0);
            ci.setId(77L);
            return ci;
        });

        ContactImportDto dto = service.uploadCsv(actor, 10L, file);

        assertThat(dto.acceptedCount()).isEqualTo(1);
        assertThat(dto.duplicateCount()).isEqualTo(1);
        assertThat(dto.rejectedCount()).isEqualTo(1);
        verify(auditService).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void uploadCsvRejectsEmptyFile() {
        User owner = new User();
        owner.setId(3L);
        owner.setEmail("cm@leadflow.test");
        owner.setRole(Role.CAMPAIGN_MANAGER);
        owner.setActive(true);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(owner);

        Campaign campaign = new Campaign();
        campaign.setId(10L);
        campaign.setCreatedBy(owner);
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setEndDate(LocalDate.now().plusDays(10));

        when(campaignRepository.findById(10L)).thenReturn(Optional.of(campaign));

        MockMultipartFile empty = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);

        assertThatThrownBy(() -> service.uploadCsv(actor, 10L, empty))
                .isInstanceOf(BusinessException.class);
    }
}
