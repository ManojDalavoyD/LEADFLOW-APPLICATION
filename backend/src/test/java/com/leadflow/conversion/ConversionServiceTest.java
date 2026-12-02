package com.leadflow.conversion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.common.BusinessException;
import com.leadflow.contact.Contact;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ConversionServiceTest {

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private ConversionRepository conversionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnershipService ownershipService;

    @Mock
    private CampaignEventRepository campaignEventRepository;

    @Mock
    private AuditService auditService;

    private ConversionService service;

    @BeforeEach
    void setUp() {
        service = new ConversionService(
                leadRepository,
                quoteRepository,
                customerRepository,
                conversionRepository,
                userRepository,
                ownershipService,
                campaignEventRepository,
                auditService);
    }

    @Test
    void convertLeadCreatesCustomerAndConversionAndUpdatesStatuses() {
        User agent = agent(10L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Lead lead = lead(5L, LeadStatus.QUOTED, agent, true);
        Quote quote = quote(44L, lead, QuoteStatus.APPROVED, Instant.now().plus(10, ChronoUnit.DAYS));

        when(leadRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(lead));
        when(conversionRepository.existsByLeadId(5L)).thenReturn(false);
        when(quoteRepository.findWithDetailsById(44L)).thenReturn(Optional.of(quote));
        when(conversionRepository.existsByQuoteId(44L)).thenReturn(false);
        when(userRepository.findById(10L)).thenReturn(Optional.of(agent));
        when(customerRepository.findByContactId(lead.getContact().getId())).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> {
            Customer c = inv.getArgument(0);
            c.setId(88L);
            return c;
        });
        when(conversionRepository.save(any(Conversion.class))).thenAnswer(inv -> {
            Conversion c = inv.getArgument(0);
            c.setId(99L);
            return c;
        });

        ConversionResultDto result = service.convertLead(5L, 44L, actor);

        assertThat(result.conversionId()).isEqualTo(99L);
        assertThat(result.customerId()).isEqualTo(88L);
        assertThat(result.customerNumber()).startsWith("LFC-");
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.ACCEPTED);
        assertThat(lead.getStatus()).isEqualTo(LeadStatus.CONVERTED);
        verify(campaignEventRepository).save(any());
        verify(auditService).record(eq(10L), eq("CONVERSION"), eq(99L), eq("LEAD_CONVERTED"), eq(null), any());
    }

    @Test
    void convertLeadRejectsExpiredQuote() {
        User agent = agent(10L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Lead lead = lead(5L, LeadStatus.QUOTED, agent, false);
        Quote expired = quote(45L, lead, QuoteStatus.APPROVED, Instant.now().minus(1, ChronoUnit.DAYS));

        when(leadRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(lead));
        when(conversionRepository.existsByLeadId(5L)).thenReturn(false);
        when(quoteRepository.findWithDetailsById(45L)).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.convertLead(5L, 45L, actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void convertLeadRejectsDuplicateConversion() {
        User agent = agent(10L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Lead converted = lead(6L, LeadStatus.CONVERTED, agent, false);

        when(leadRepository.findByIdWithDetails(6L)).thenReturn(Optional.of(converted));

        assertThatThrownBy(() -> service.convertLead(6L, 46L, actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already been converted");
    }

    private User agent(Long id) {
        User u = new User();
        u.setId(id);
        u.setFullName("Agent One");
        u.setEmail("agent@leadflow.test");
        u.setRole(Role.SALES_AGENT);
        u.setActive(true);
        return u;
    }

    private Lead lead(Long id, LeadStatus status, User agent, boolean withCampaign) {
        Contact contact = new Contact();
        contact.setId(77L);
        contact.setFullName("Jane Doe");
        contact.setEmail("jane@example.com");

        Lead lead = new Lead();
        try {
            var field = Lead.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(lead, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
        lead.setContact(contact);
        lead.setAssignedAgent(agent);
        lead.setStatus(status);
        if (withCampaign) {
            Campaign campaign = new Campaign();
            campaign.setId(33L);
            lead.setCampaign(campaign);
        }
        return lead;
    }

    private Quote quote(Long id, Lead lead, QuoteStatus status, Instant expiresAt) {
        Quote q = new Quote();
        q.setId(id);
        q.setQuoteNumber("LFQ-H-20261202-TEST" + id);
        q.setLead(lead);
        q.setStatus(status);
        q.setExpiresAt(expiresAt);
        return q;
    }
}
