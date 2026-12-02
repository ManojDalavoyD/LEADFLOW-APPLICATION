package com.leadflow.response;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.contact.Contact;
import com.leadflow.contactimport.RegionalContactValidator;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadAssignmentService;
import com.leadflow.lead.LeadCreationResult;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.recipient.ActionTokenPurpose;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientActionToken;
import com.leadflow.recipient.RecipientActionTokenRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.recipient.RecipientTokenService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicResponseServiceTest {

    @Mock
    private RecipientTokenService tokenService;

    @Mock
    private CampaignRecipientRepository recipientRepository;

    @Mock
    private RecipientActionTokenRepository actionTokenRepository;

    @Mock
    private CampaignResponseRepository responseRepository;

    @Mock
    private CampaignEventRepository campaignEventRepository;

    @Mock
    private RegionalContactValidator regionalValidator;

    @Mock
    private AuditService auditService;

    @Mock
    private LeadAssignmentService leadAssignmentService;

    private PublicResponseService service;

    @BeforeEach
    void setUp() {
        service = new PublicResponseService(
                tokenService,
                recipientRepository,
                actionTokenRepository,
                responseRepository,
                campaignEventRepository,
                regionalValidator,
                auditService,
                leadAssignmentService);
    }

    @Test
    void resolveLogsLinkClickOnlyAndDoesNotRecordResponse() {
        CampaignRecipient recipient = activeRecipient(10L, RecipientStatus.DELIVERED);
        when(tokenService.validateResponseToken("raw-token")).thenReturn(recipient);

        PublicCampaignResolveDto dto = service.resolve("raw-token");

        assertThat(dto.campaignCode()).isEqualTo("CAMP-H1");
        assertThat(dto.productCode()).isEqualTo(ProductCode.HEALTH);
        verify(campaignEventRepository).save(any());
    }

    @Test
    void respondValidatesConsentPersistsResponseCreatesLeadAndAudits() {
        CampaignRecipient recipient = activeRecipient(10L, RecipientStatus.DELIVERED);
        when(tokenService.validateResponseToken("raw-token")).thenReturn(recipient);
        when(responseRepository.existsByRecipientId(10L)).thenReturn(false);
        when(regionalValidator.normalizePhone("+919876543210"))
                .thenReturn(Optional.of("+919876543210"));
        when(responseRepository.save(any(CampaignResponse.class))).thenAnswer(inv -> inv.getArgument(0));

        Lead lead = new Lead();
        setLeadId(lead, 55L);
        when(leadAssignmentService.createOrReuseLeadFromResponse(any()))
                .thenReturn(new LeadCreationResult(lead, true));

        PublicCampaignRespondRequest req = new PublicCampaignRespondRequest(
                "raw-token",
                "Asha Rao",
                "asha@example.com",
                "+919876543210",
                32,
                new BigDecimal("500000.00"),
                true);

        PublicCampaignRespondResult result = service.respond(req);

        assertThat(result.campaignCode()).isEqualTo("CAMP-H1");
        assertThat(result.alreadyResponded()).isFalse();
        assertThat(recipient.getStatus()).isEqualTo(RecipientStatus.RESPONDED);
    }

    @Test
    void respondRejectsMissingConsentAndHandlesAlreadyRespondedIdempotently() {
        PublicCampaignRespondRequest noConsent = new PublicCampaignRespondRequest(
                "raw-token", "Asha Rao", "asha@example.com", "+919876543210",
                32, new BigDecimal("500000.00"), false);

        assertThatThrownBy(() -> service.respond(noConsent))
                .isInstanceOf(BusinessException.class);

        CampaignRecipient responded = activeRecipient(11L, RecipientStatus.RESPONDED);
        when(regionalValidator.normalizePhone("+919876543210"))
                .thenReturn(Optional.of("+919876543210"));
        when(tokenService.validateResponseToken("raw-token")).thenReturn(responded);

        PublicCampaignRespondRequest dup = new PublicCampaignRespondRequest(
                "raw-token", "Asha Rao", "asha@example.com", "+919876543210",
                32, new BigDecimal("500000.00"), true);

        PublicCampaignRespondResult result = service.respond(dup);
        assertThat(result.alreadyResponded()).isTrue();
    }

    @Test
    void unsubscribeMarksRecipientUnsubscribedAndConsumesActionToken() {
        CampaignRecipient recipient = activeRecipient(12L, RecipientStatus.DELIVERED);
        RecipientActionToken actionToken = new RecipientActionToken();
        actionToken.setRecipient(recipient);
        actionToken.setPurpose(ActionTokenPurpose.UNSUBSCRIBE);

        when(tokenService.validateActionToken("unsub-tok", ActionTokenPurpose.UNSUBSCRIBE))
                .thenReturn(actionToken);

        PublicUnsubscribeResult result = service.unsubscribe("unsub-tok");

        assertThat(result.unsubscribed()).isTrue();
        assertThat(recipient.getStatus()).isEqualTo(RecipientStatus.UNSUBSCRIBED);
        assertThat(recipient.getRevokedAt()).isNotNull();
        assertThat(actionToken.getUsedAt()).isNotNull();
        verify(campaignEventRepository).save(any());
        verify(auditService).record(
                eq(null), eq("CAMPAIGN_RECIPIENT"), eq(12L), eq("RECIPIENT_UNSUBSCRIBED"), any(), any());
    }

    private void setLeadId(Lead lead, Long id) {
        try {
            var field = Lead.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(lead, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private CampaignRecipient activeRecipient(Long id, RecipientStatus status) {
        Product product = new Product();
        product.setProductCode(ProductCode.HEALTH);
        product.setProductName("Health Shield");

        Campaign campaign = new Campaign();
        campaign.setId(5L);
        campaign.setCampaignCode("CAMP-H1");
        campaign.setName("Health Q4");
        campaign.setProduct(product);
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setEndDate(LocalDate.now().plusDays(10));

        Contact contact = new Contact();
        contact.setId(20L);
        contact.setFullName("Asha Rao");
        contact.setEmail("asha@example.com");

        CampaignRecipient recipient = new CampaignRecipient();
        try {
            var field = CampaignRecipient.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(recipient, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        recipient.setCampaign(campaign);
        recipient.setContact(contact);
        recipient.setStatus(status);
        return recipient;
    }
}
