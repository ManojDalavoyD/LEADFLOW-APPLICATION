package com.leadflow.conversion;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.contact.Contact;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional quote acceptance and lead-to-customer conversion with duplicate prevention.
 */
@Service
public class ConversionService {

    private static final DateTimeFormatter CUSTOMER_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final LeadRepository leadRepository;
    private final QuoteRepository quoteRepository;
    private final CustomerRepository customerRepository;
    private final ConversionRepository conversionRepository;
    private final UserRepository userRepository;
    private final OwnershipService ownershipService;
    private final CampaignEventRepository campaignEventRepository;
    private final AuditService auditService;

    public ConversionService(
            LeadRepository leadRepository,
            QuoteRepository quoteRepository,
            CustomerRepository customerRepository,
            ConversionRepository conversionRepository,
            UserRepository userRepository,
            OwnershipService ownershipService,
            CampaignEventRepository campaignEventRepository,
            AuditService auditService) {
        this.leadRepository = leadRepository;
        this.quoteRepository = quoteRepository;
        this.customerRepository = customerRepository;
        this.conversionRepository = conversionRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.campaignEventRepository = campaignEventRepository;
        this.auditService = auditService;
    }

    /**
     * Accepts an approved, unexpired quote and converts the lead into a customer atomically.
     */
    @Transactional
    public ConversionResultDto convertLead(
            Long leadId,
            Long quoteId,
            LeadFlowUserDetails actor) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found: " + leadId));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        ownershipService.requireLeadWriteAccess(actor, assignedAgentId);

        if (lead.getStatus() == LeadStatus.CONVERTED || conversionRepository.existsByLeadId(leadId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "LEAD_ALREADY_CONVERTED",
                    "Lead has already been converted");
        }
        if (lead.getStatus() == LeadStatus.LOST) {
            throw new BusinessException(HttpStatus.CONFLICT, "LEAD_LOST",
                    "Cannot convert a lost lead");
        }

        Quote quote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found: " + quoteId));

        if (!quote.getLead().getId().equals(leadId)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "QUOTE_LEAD_MISMATCH",
                    "Quote does not belong to the specified lead");
        }
        if (quote.getStatus() != QuoteStatus.APPROVED) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTE_NOT_APPROVED",
                    "Only APPROVED quotes can be accepted for conversion");
        }
        Instant now = Instant.now();
        if (quote.getExpiresAt() == null || !quote.getExpiresAt().isAfter(now)) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTE_EXPIRED",
                    "Cannot convert using an expired quote");
        }
        if (conversionRepository.existsByQuoteId(quoteId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTE_ALREADY_CONVERTED",
                    "Quote has already been used for conversion");
        }

        User converter = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        quote.setStatus(QuoteStatus.ACCEPTED);
        quoteRepository.save(quote);

        lead.setStatus(LeadStatus.CONVERTED);
        lead.setConvertedAt(now);
        leadRepository.save(lead);

        Contact contact = lead.getContact();
        Customer customer = customerRepository.findByContactId(contact.getId())
                .orElseGet(() -> {
                    Customer created = new Customer();
                    created.setContact(contact);
                    created.setCustomerNumber(generateCustomerNumber(now));
                    created.setConvertedAt(now);
                    return customerRepository.save(created);
                });

        Conversion conversion = new Conversion();
        conversion.setLead(lead);
        conversion.setQuote(quote);
        conversion.setCustomer(customer);
        conversion.setConvertedBy(converter);
        conversion.setConvertedAt(now);
        Conversion savedConversion = conversionRepository.save(conversion);

        if (lead.getCampaign() != null) {
            CampaignEvent event = new CampaignEvent();
            event.setCampaign(lead.getCampaign());
            event.setEventType(CampaignEventType.CONVERTED);
            event.setEventSource("CONVERSION_SERVICE");
            event.setEventReference(customer.getCustomerNumber());
            event.setMetadata(Map.of(
                    "leadId", lead.getId(),
                    "quoteId", quote.getId(),
                    "customerId", customer.getId(),
                    "customerNumber", customer.getCustomerNumber()
            ));
            campaignEventRepository.save(event);
        }

        auditService.record(
                actor.getId(),
                "CONVERSION",
                savedConversion.getId(),
                "LEAD_CONVERTED",
                null,
                Map.of(
                        "leadId", lead.getId(),
                        "quoteId", quote.getId(),
                        "customerId", customer.getId(),
                        "customerNumber", customer.getCustomerNumber()
                ));

        return new ConversionResultDto(
                savedConversion.getId(),
                lead.getId(),
                quote.getId(),
                customer.getId(),
                customer.getCustomerNumber(),
                quote.getQuoteNumber(),
                savedConversion.getConvertedAt());
    }

    private String generateCustomerNumber(Instant now) {
        String datePart = LocalDate.ofInstant(now, ZoneOffset.UTC).format(CUSTOMER_DATE_FORMAT);
        String randomPart = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "LFC-" + datePart + "-" + randomPart;
    }
}
