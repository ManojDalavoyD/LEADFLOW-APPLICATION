package com.leadflow.quote;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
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
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quote generation, immutable pricing snapshots, and 30-day expiry management.
 */
@Service
public class QuoteService {

    public static final int DEFAULT_EXPIRY_DAYS = 30;
    private static final DateTimeFormatter QUOTE_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final QuoteRepository quoteRepository;
    private final LeadRepository leadRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final PremiumCalculationService premiumCalculationService;
    private final OwnershipService ownershipService;
    private final CampaignEventRepository campaignEventRepository;
    private final AuditService auditService;

    public QuoteService(
            QuoteRepository quoteRepository,
            LeadRepository leadRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            PremiumCalculationService premiumCalculationService,
            OwnershipService ownershipService,
            CampaignEventRepository campaignEventRepository,
            AuditService auditService) {
        this.quoteRepository = quoteRepository;
        this.leadRepository = leadRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.premiumCalculationService = premiumCalculationService;
        this.ownershipService = ownershipService;
        this.campaignEventRepository = campaignEventRepository;
        this.auditService = auditService;
    }

    /**
     * Generates an immutable quote snapshot for an assigned lead.
     */
    @Transactional
    public QuoteDto generateQuote(
            Long leadId,
            CreateQuoteRequest request,
            LeadFlowUserDetails actor) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + leadId));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        ownershipService.requireLeadWriteAccess(actor, assignedAgentId);

        if (lead.getStatus() == LeadStatus.CONVERTED || lead.getStatus() == LeadStatus.LOST) {
            throw new BusinessException(HttpStatus.CONFLICT, "LEAD_NOT_QUOTABLE",
                    "Cannot generate a quote for a converted or lost lead");
        }

        int customerAge = request.customerAge() != null
                ? request.customerAge()
                : lead.getContact().getAge();
        ProductCode productCode = request.productCode() != null
                ? request.productCode()
                : lead.getProduct().getProductCode();

        Product product = productRepository.findByProductCode(productCode)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productCode));
        User creator = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        PremiumCalculationResult calculation = premiumCalculationService.calculate(
                productCode, customerAge, request.coverageAmount(), LocalDate.now(ZoneOffset.UTC));

        Instant now = Instant.now();
        QuoteStatus initialStatus = calculation.requiresUnderwriting()
                ? QuoteStatus.PENDING_UNDERWRITING
                : QuoteStatus.APPROVED;

        Quote quote = new Quote();
        quote.setQuoteNumber(generateQuoteNumber(productCode, now));
        quote.setLead(lead);
        quote.setProduct(product);
        quote.setCreatedBy(creator);
        quote.setCustomerAgeSnapshot(customerAge);
        quote.setCoverageAmount(request.coverageAmount());
        quote.setBasePremium(calculation.basePremium());
        quote.setAgeFactor(calculation.ageFactor());
        quote.setCoverageFactor(calculation.coverageFactor());
        quote.setCalculatedPremium(calculation.calculatedPremium());
        quote.setThresholdSnapshot(calculation.threshold());
        quote.setPricingRuleVersion(calculation.ruleVersion());
        quote.setStatus(initialStatus);
        quote.setCreatedAt(now);
        quote.setExpiresAt(now.plus(DEFAULT_EXPIRY_DAYS, ChronoUnit.DAYS));

        Quote saved = quoteRepository.save(quote);

        if (lead.getStatus() != LeadStatus.QUOTED) {
            lead.setStatus(LeadStatus.QUOTED);
            leadRepository.save(lead);
        }

        if (lead.getCampaign() != null) {
            CampaignEvent event = new CampaignEvent();
            event.setCampaign(lead.getCampaign());
            event.setEventType(CampaignEventType.QUOTE_GENERATED);
            event.setEventSource("QUOTE_SERVICE");
            event.setEventReference(saved.getQuoteNumber());
            event.setMetadata(Map.of(
                    "leadId", lead.getId(),
                    "quoteId", saved.getId(),
                    "status", saved.getStatus().name(),
                    "calculatedPremium", saved.getCalculatedPremium()
            ));
            campaignEventRepository.save(event);
        }

        auditService.record(
                actor.getId(),
                "QUOTE",
                saved.getId(),
                "QUOTE_GENERATED",
                null,
                Map.of(
                        "leadId", lead.getId(),
                        "quoteNumber", saved.getQuoteNumber(),
                        "status", saved.getStatus().name(),
                        "calculatedPremium", saved.getCalculatedPremium(),
                        "pricingRuleVersion", saved.getPricingRuleVersion()
                ));

        return QuoteDto.from(saved);
    }

    /**
     * Lists quotes for a lead visible to an authorized viewer.
     */
    @Transactional(readOnly = true)
    public List<QuoteDto> listLeadQuotes(Long leadId, LeadFlowUserDetails actor) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + leadId));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        Long campaignOwnerId = lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                ? lead.getCampaign().getCreatedBy().getId()
                : null;
        ownershipService.requireLeadViewAccess(actor, assignedAgentId, campaignOwnerId);

        return quoteRepository.findWithDetailsByLeadIdOrderByCreatedAtDesc(leadId)
                .stream()
                .map(QuoteDto::from)
                .toList();
    }

    /**
     * Loads a single quote for an authorized lead viewer or underwriter.
     */
    @Transactional(readOnly = true)
    public QuoteDto getQuote(Long quoteId, LeadFlowUserDetails actor) {
        Quote quote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found: " + quoteId));

        Lead lead = quote.getLead();
        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        Long campaignOwnerId = lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                ? lead.getCampaign().getCreatedBy().getId()
                : null;
        ownershipService.requireQuoteViewAccess(actor, assignedAgentId, campaignOwnerId);

        return QuoteDto.from(quote);
    }

    private String generateQuoteNumber(ProductCode productCode, Instant now) {
        String datePart = LocalDate.ofInstant(now, ZoneOffset.UTC).format(QUOTE_DATE_FORMAT);
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "LFQ-" + productCode.name().charAt(0) + "-" + datePart + "-" + randomPart;
    }
}
