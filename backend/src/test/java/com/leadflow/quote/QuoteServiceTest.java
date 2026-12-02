package com.leadflow.quote;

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
import com.leadflow.pricing.PremiumCalculationResult;
import com.leadflow.pricing.PremiumCalculationService;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PremiumCalculationService premiumCalculationService;

    @Mock
    private OwnershipService ownershipService;

    @Mock
    private CampaignEventRepository campaignEventRepository;

    @Mock
    private AuditService auditService;

    private QuoteService service;

    @BeforeEach
    void setUp() {
        service = new QuoteService(
                quoteRepository,
                leadRepository,
                productRepository,
                userRepository,
                premiumCalculationService,
                ownershipService,
                campaignEventRepository,
                auditService);
    }

    @Test
    void generateQuoteAutoApprovesBelowThresholdAndSets30DayExpiry() {
        User agent = user(10L, "Agent One", Role.SALES_AGENT);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Product product = product(1L, ProductCode.HEALTH);
        Lead lead = lead(5L, LeadStatus.CONTACTED, product, agent, 30, true);

        when(leadRepository.findByIdWithDetails(5L)).thenReturn(Optional.of(lead));
        when(productRepository.findByProductCode(ProductCode.HEALTH)).thenReturn(Optional.of(product));
        when(userRepository.findById(10L)).thenReturn(Optional.of(agent));
        when(premiumCalculationService.calculate(
                eq(ProductCode.HEALTH), eq(30), eq(new BigDecimal("500000.00")), any()))
                .thenReturn(new PremiumCalculationResult(
                        ProductCode.HEALTH,
                        30,
                        new BigDecimal("500000.00"),
                        new BigDecimal("6500.00"),
                        new BigDecimal("1.0000"),
                        new BigDecimal("1.0000"),
                        new BigDecimal("6500.00"),
                        2,
                        new BigDecimal("25000.00"),
                        false));
        when(quoteRepository.save(any(Quote.class))).thenAnswer(inv -> {
            Quote q = inv.getArgument(0);
            q.setId(44L);
            return q;
        });

        QuoteDto dto = service.generateQuote(
                5L, new CreateQuoteRequest(null, new BigDecimal("500000.00"), null), actor);

        assertThat(dto.id()).isEqualTo(44L);
        assertThat(dto.quoteNumber()).startsWith("LFQ-H-");
        assertThat(dto.status()).isEqualTo(QuoteStatus.APPROVED);
        assertThat(dto.pricingRuleVersion()).isEqualTo(2);
        assertThat(dto.thresholdSnapshot()).isEqualByComparingTo("25000.00");
        assertThat(ChronoUnit.DAYS.between(dto.createdAt(), dto.expiresAt())).isEqualTo(30);
        assertThat(lead.getStatus()).isEqualTo(LeadStatus.QUOTED);
        verify(campaignEventRepository).save(any());
        verify(auditService).record(eq(10L), eq("QUOTE"), eq(44L), eq("QUOTE_GENERATED"), eq(null), any());
    }

    @Test
    void generateQuoteMarksPendingUnderwritingAboveThreshold() {
        User agent = user(10L, "Agent One", Role.SALES_AGENT);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Product product = product(2L, ProductCode.LIFE);
        Lead lead = lead(6L, LeadStatus.NEW, product, agent, 55, false);

        when(leadRepository.findByIdWithDetails(6L)).thenReturn(Optional.of(lead));
        when(productRepository.findByProductCode(ProductCode.LIFE)).thenReturn(Optional.of(product));
        when(userRepository.findById(10L)).thenReturn(Optional.of(agent));
        when(premiumCalculationService.calculate(
                eq(ProductCode.LIFE), eq(55), eq(new BigDecimal("8000000.00")), any()))
                .thenReturn(new PremiumCalculationResult(
                        ProductCode.LIFE,
                        55,
                        new BigDecimal("8000000.00"),
                        new BigDecimal("12500.00"),
                        new BigDecimal("1.5500"),
                        new BigDecimal("1.6000"),
                        new BigDecimal("31000.00"),
                        1,
                        new BigDecimal("30000.00"),
                        true));
        when(quoteRepository.save(any(Quote.class))).thenAnswer(inv -> {
            Quote q = inv.getArgument(0);
            q.setId(45L);
            return q;
        });

        QuoteDto dto = service.generateQuote(
                6L, new CreateQuoteRequest(55, new BigDecimal("8000000.00"), ProductCode.LIFE), actor);

        assertThat(dto.status()).isEqualTo(QuoteStatus.PENDING_UNDERWRITING);
    }

    @Test
    void generateQuoteRejectsConvertedOrLostLead() {
        User agent = user(10L, "Agent One", Role.SALES_AGENT);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(agent);
        Product product = product(1L, ProductCode.HEALTH);
        Lead lostLead = lead(7L, LeadStatus.LOST, product, agent, 30, false);

        when(leadRepository.findByIdWithDetails(7L)).thenReturn(Optional.of(lostLead));

        assertThatThrownBy(() -> service.generateQuote(
                7L, new CreateQuoteRequest(30, new BigDecimal("500000.00"), null), actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("converted or lost");
    }

    private User user(Long id, String name, Role role) {
        User u = new User();
        u.setId(id);
        u.setFullName(name);
        u.setEmail(name.toLowerCase().replace(" ", "") + "@leadflow.test");
        u.setRole(role);
        u.setActive(true);
        return u;
    }

    private Product product(Long id, ProductCode code) {
        Product p = new Product();
        p.setId(id);
        p.setProductCode(code);
        p.setProductName(code.name() + " Plan");
        p.setActive(true);
        return p;
    }

    private Lead lead(Long id, LeadStatus status, Product product, User agent, int age, boolean withCampaign) {
        Contact contact = new Contact();
        contact.setAge(age);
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
        lead.setProduct(product);
        lead.setAssignedAgent(agent);
        lead.setStatus(status);
        lead.setSource("CAMPAIGN_RESPONSE");
        if (withCampaign) {
            Campaign campaign = new Campaign();
            campaign.setId(88L);
            lead.setCampaign(campaign);
        }
        return lead;
    }
}
