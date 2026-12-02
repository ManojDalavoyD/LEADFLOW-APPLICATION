package com.leadflow.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.contact.Contact;
import com.leadflow.contactimport.ContactImport;
import com.leadflow.contactimport.ContactImportRepository;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadActivity;
import com.leadflow.lead.LeadActivityRepository;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.underwriting.UnderwritingDecision;
import com.leadflow.underwriting.UnderwritingReview;
import com.leadflow.underwriting.UnderwritingReviewRepository;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private CampaignRecipientRepository campaignRecipientRepository;

    @Mock
    private ContactImportRepository contactImportRepository;

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private LeadActivityRepository leadActivityRepository;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private UnderwritingReviewRepository underwritingReviewRepository;

    @Mock
    private ConversionRepository conversionRepository;

    @Mock
    private CampaignEventRepository campaignEventRepository;

    private DashboardService service;

    @BeforeEach
    void setUp() {
        service = new DashboardService(
                userRepository,
                campaignRepository,
                campaignRecipientRepository,
                contactImportRepository,
                leadRepository,
                leadActivityRepository,
                quoteRepository,
                underwritingReviewRepository,
                conversionRepository,
                campaignEventRepository);
    }

    @Test
    void getAdminDashboardAggregatesTotalsAndRecentActivity() {
        when(userRepository.count()).thenReturn(12L);
        when(userRepository.countByActiveTrue()).thenReturn(10L);
        when(campaignRepository.count()).thenReturn(4L);
        when(leadRepository.count()).thenReturn(25L);
        when(quoteRepository.count()).thenReturn(18L);
        when(conversionRepository.count()).thenReturn(6L);

        Campaign campaign = new Campaign();
        campaign.setId(3L);
        campaign.setName("Health Q4");

        CampaignEvent event = new CampaignEvent();
        event.setCampaign(campaign);
        event.setEventType(CampaignEventType.QUOTE_GENERATED);
        event.setEventSource("QUOTE_SERVICE");
        event.setEventReference("LFQ-H-001");
        event.setOccurredAt(Instant.now());

        when(campaignEventRepository.findRecentWithCampaign(any())).thenReturn(List.of(event));

        AdminDashboardDto dto = service.getAdminDashboard();

        assertThat(dto.totalUsers()).isEqualTo(12L);
        assertThat(dto.activeUsers()).isEqualTo(10L);
        assertThat(dto.totalCampaigns()).isEqualTo(4L);
        assertThat(dto.totalLeads()).isEqualTo(25L);
        assertThat(dto.totalQuotes()).isEqualTo(18L);
        assertThat(dto.totalConversions()).isEqualTo(6L);
        assertThat(dto.recentCampaignActivity()).hasSize(1);
        assertThat(dto.recentCampaignActivity().getFirst().campaignName()).isEqualTo("Health Q4");
    }

    @Test
    void getMarketingManagerDashboardCalculatesRatesWithoutCountingRawClicksAsResponses() {
        when(campaignRepository.count()).thenReturn(5L);
        when(campaignRepository.countByStatus(CampaignStatus.PENDING_APPROVAL)).thenReturn(2L);
        when(campaignRecipientRepository.count()).thenReturn(200L);
        when(campaignEventRepository.countByEventType(CampaignEventType.EMAIL_SENT)).thenReturn(100L);
        when(campaignEventRepository.countByEventType(CampaignEventType.EMAIL_DELIVERED)).thenReturn(90L);
        when(campaignEventRepository.countByEventType(CampaignEventType.EMAIL_BOUNCED)).thenReturn(10L);
        when(campaignEventRepository.countDistinctRecipientByEventType(CampaignEventType.LINK_CLICKED))
                .thenReturn(45L);
        when(campaignEventRepository.countDistinctRecipientByEventType(CampaignEventType.FORM_SUBMITTED))
                .thenReturn(20L);
        when(leadRepository.count()).thenReturn(16L);
        when(quoteRepository.count()).thenReturn(10L);
        when(conversionRepository.count()).thenReturn(4L);

        User agent = new User();
        agent.setId(7L);
        agent.setFullName("Agent One");
        agent.setRole(Role.SALES_AGENT);
        when(userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true))
                .thenReturn(List.of(agent));
        when(leadRepository.countByAssignedAgentId(7L)).thenReturn(16L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.CONVERTED)).thenReturn(4L);

        MarketingManagerDashboardDto dto = service.getMarketingManagerDashboard();

        assertThat(dto.deliveryRate()).isEqualTo(90.0);
        assertThat(dto.bounceRate()).isEqualTo(10.0);
        assertThat(dto.uniqueClickRate()).isEqualTo(50.0);
        assertThat(dto.responseRate()).isEqualTo(10.0);
        assertThat(dto.leadGenerationRate()).isEqualTo(80.0);
        assertThat(dto.conversionRate()).isEqualTo(25.0);
        assertThat(dto.agentPerformance()).hasSize(1);
        assertThat(dto.agentPerformance().getFirst().conversionRate()).isEqualTo(25.0);
    }

    @Test
    void getCampaignManagerDashboardScopesStrictlyToOwnCampaigns() {
        Product product = new Product();
        product.setProductCode(ProductCode.HEALTH);

        Campaign ownCampaign = new Campaign();
        ownCampaign.setId(15L);
        ownCampaign.setCampaignCode("CAMP-OWN");
        ownCampaign.setName("Own Campaign");
        ownCampaign.setProduct(product);
        ownCampaign.setStatus(CampaignStatus.ACTIVE);

        ContactImport batch = new ContactImport();
        batch.setAcceptedCount(40);
        batch.setRejectedCount(3);
        batch.setDuplicateCount(2);

        when(campaignRepository.findByCreatedByIdOrderByCreatedAtDesc(99L))
                .thenReturn(List.of(ownCampaign));
        when(contactImportRepository.findByCampaignIdOrderByCreatedAtDesc(15L))
                .thenReturn(List.of(batch));
        when(campaignEventRepository.countByCampaignIdAndEventType(15L, CampaignEventType.EMAIL_SENT))
                .thenReturn(35L);
        when(campaignEventRepository.countByCampaignIdAndEventType(15L, CampaignEventType.EMAIL_DELIVERED))
                .thenReturn(33L);
        when(campaignEventRepository.countByCampaignIdAndEventType(15L, CampaignEventType.EMAIL_BOUNCED))
                .thenReturn(2L);
        when(campaignEventRepository.countDistinctRecipientByCampaignIdAndEventType(
                15L, CampaignEventType.LINK_CLICKED)).thenReturn(14L);
        when(campaignEventRepository.countDistinctRecipientByCampaignIdAndEventType(
                15L, CampaignEventType.FORM_SUBMITTED)).thenReturn(9L);
        when(leadRepository.countByCampaignId(15L)).thenReturn(8L);
        when(quoteRepository.countByLeadCampaignId(15L)).thenReturn(5L);
        when(conversionRepository.countByLeadCampaignId(15L)).thenReturn(2L);

        User agent = new User();
        agent.setId(7L);
        agent.setFullName("Agent One");
        agent.setRole(Role.SALES_AGENT);
        when(userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true))
                .thenReturn(List.of(agent));
        when(leadRepository.countByCampaignCreatedByIdAndAssignedAgentId(99L, 7L)).thenReturn(8L);
        when(leadRepository.countByCampaignCreatedByIdAndAssignedAgentIdAndStatus(
                99L, 7L, LeadStatus.CONVERTED)).thenReturn(2L);

        CampaignManagerDashboardDto dto = service.getCampaignManagerDashboard(99L);

        assertThat(dto.totalCampaigns()).isEqualTo(1L);
        assertThat(dto.csvAcceptedCount()).isEqualTo(40L);
        assertThat(dto.csvRejectedCount()).isEqualTo(3L);
        assertThat(dto.csvDuplicateCount()).isEqualTo(2L);
        assertThat(dto.totalLeads()).isEqualTo(8L);
        assertThat(dto.totalConversions()).isEqualTo(2L);
        assertThat(dto.campaigns()).hasSize(1);
        assertThat(dto.agentPerformance().getFirst().conversionRate()).isEqualTo(25.0);
    }

    @Test
    void getSalesAgentDashboardAggregatesPersonalMetricsAndFollowUps() {
        when(leadRepository.countByAssignedAgentId(7L)).thenReturn(10L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.NEW)).thenReturn(2L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.CONTACTED)).thenReturn(3L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.QUOTED)).thenReturn(2L);
        when(quoteRepository.countByLeadAssignedAgentId(7L)).thenReturn(4L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.CONVERTED)).thenReturn(2L);
        when(leadRepository.countByAssignedAgentIdAndStatus(7L, LeadStatus.LOST)).thenReturn(1L);

        Contact contact = new Contact();
        contact.setFullName("Asha Rao");
        Lead lead = new Lead();
        lead.setContact(contact);

        LeadActivity activity = new LeadActivity();
        activity.setLead(lead);
        activity.setActivityType("FOLLOW_UP");
        activity.setDescription("Call back tomorrow");

        when(leadActivityRepository.findRecentByAssignedAgentId(any(), any())).thenReturn(List.of(activity));

        SalesAgentDashboardDto dto = service.getSalesAgentDashboard(7L);

        assertThat(dto.assignedLeads()).isEqualTo(10L);
        assertThat(dto.newLeads()).isEqualTo(2L);
        assertThat(dto.contactedLeads()).isEqualTo(3L);
        assertThat(dto.quotesGenerated()).isEqualTo(4L);
        assertThat(dto.convertedLeads()).isEqualTo(2L);
        assertThat(dto.lostLeads()).isEqualTo(1L);
        assertThat(dto.conversionRate()).isEqualTo(20.0);
        assertThat(dto.recentFollowUps()).hasSize(1);
        assertThat(dto.recentFollowUps().getFirst().contactName()).isEqualTo("Asha Rao");
    }

    @Test
    void getUnderwriterDashboardReturnsCountsAndImmutableHistory() {
        when(quoteRepository.countByStatus(QuoteStatus.PENDING_UNDERWRITING)).thenReturn(3L);
        when(underwritingReviewRepository.countByDecision(UnderwritingDecision.APPROVED)).thenReturn(5L);
        when(underwritingReviewRepository.countByDecision(UnderwritingDecision.REJECTED)).thenReturn(2L);

        Product product = new Product();
        product.setProductCode(ProductCode.LIFE);
        Contact contact = new Contact();
        contact.setFullName("Vikram Nair");
        Lead lead = new Lead();
        lead.setContact(contact);
        Quote quote = new Quote();
        quote.setId(77L);
        quote.setQuoteNumber("LFQ-L-077");
        quote.setProduct(product);
        quote.setLead(lead);
        User uw = new User();
        uw.setFullName("Underwriter One");

        UnderwritingReview review = new UnderwritingReview();
        review.setId(9L);
        review.setQuote(quote);
        review.setUnderwriter(uw);
        review.setDecision(UnderwritingDecision.REJECTED);
        review.setDecisionReason("Risk limit exceeded");
        review.setReviewedAt(Instant.now());

        when(underwritingReviewRepository.findRecentWithDetails(any())).thenReturn(List.of(review));

        UnderwriterDashboardDto dto = service.getUnderwriterDashboard();

        assertThat(dto.pendingUnderwritingCount()).isEqualTo(3L);
        assertThat(dto.approvedQuotesCount()).isEqualTo(5L);
        assertThat(dto.rejectedQuotesCount()).isEqualTo(2L);
        assertThat(dto.reviewHistory()).hasSize(1);
        assertThat(dto.reviewHistory().getFirst().quoteNumber()).isEqualTo("LFQ-L-077");
    }
}
