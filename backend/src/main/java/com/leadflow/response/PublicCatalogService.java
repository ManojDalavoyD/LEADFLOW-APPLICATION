package com.leadflow.response;

import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.contactimport.RegionalContactValidator;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.LeadAssignmentService;
import com.leadflow.lead.LeadCreationResult;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serves active public campaigns on the marketing home page and processes direct customer inquiries.
 */
@Service
public class PublicCatalogService {

    private final CampaignRepository campaignRepository;
    private final ContactRepository contactRepository;
    private final RegionalContactValidator regionalValidator;
    private final LeadAssignmentService leadAssignmentService;
    private final CampaignEventRepository campaignEventRepository;

    public PublicCatalogService(
            CampaignRepository campaignRepository,
            ContactRepository contactRepository,
            RegionalContactValidator regionalValidator,
            LeadAssignmentService leadAssignmentService,
            CampaignEventRepository campaignEventRepository
    ) {
        this.campaignRepository = campaignRepository;
        this.contactRepository = contactRepository;
        this.regionalValidator = regionalValidator;
        this.leadAssignmentService = leadAssignmentService;
        this.campaignEventRepository = campaignEventRepository;
    }

    @Transactional(readOnly = true)
    public List<PublicActiveCampaignDto> listActiveCampaigns() {
        return campaignRepository.findByStatusOrderByCreatedAtDesc(CampaignStatus.ACTIVE).stream()
                .map(c -> new PublicActiveCampaignDto(
                        c.getCampaignCode(),
                        c.getName(),
                        c.getProduct().getProductCode(),
                        c.getProduct().getProductName(),
                        c.getDescription(),
                        c.getStartDate(),
                        c.getEndDate()
                ))
                .toList();
    }

    @Transactional
    public PublicCampaignRespondResult submitPublicInquiry(
            String campaignCode,
            PublicCampaignInquiryRequest request
    ) {
        if (!Boolean.TRUE.equals(request.consentGiven())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CONSENT_REQUIRED",
                    "Explicit customer consent is required before submitting"
            );
        }

        Campaign campaign = campaignRepository.findByCampaignCodeIgnoreCase(campaignCode)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found: " + campaignCode));

        if (campaign.getStatus() != CampaignStatus.ACTIVE) {
            throw new BusinessException(
                    HttpStatus.GONE,
                    "CAMPAIGN_NOT_ACTIVE",
                    "This campaign is no longer accepting public inquiries"
            );
        }

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        String normalizedPhone = regionalValidator.normalizePhone(request.phone())
                .orElseThrow(() -> new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_PHONE",
                        "Phone must be a valid 10-digit Indian mobile number"
                ));

        Contact contact = contactRepository
                .findByNormalizedEmailOrNormalizedPhone(normalizedEmail, normalizedPhone)
                .orElseGet(() -> {
                    Contact created = new Contact();
                    created.setFullName(request.fullName().trim());
                    created.setEmail(request.email().trim());
                    created.setNormalizedEmail(normalizedEmail);
                    created.setPhone(normalizedPhone);
                    created.setNormalizedPhone(normalizedPhone);
                    created.setAge(request.age());
                    created.setStateCode("IN");
                    created.setPostalCode("000000");
                    return contactRepository.save(created);
                });

        LeadCreationResult leadResult = leadAssignmentService.createOrReuseLeadFromPublicInquiry(contact, campaign);

        CampaignEvent event = new CampaignEvent();
        event.setCampaign(campaign);
        event.setEventType(CampaignEventType.FORM_SUBMITTED);
        event.setEventSource("PUBLIC_HOME");
        event.setEventReference("lead:" + leadResult.lead().getId());
        event.setOccurredAt(Instant.now());
        campaignEventRepository.save(event);

        String message = leadResult.created()
                ? "Thank you! Your inquiry has been received and a LeadFlow advisor will contact you shortly."
                : "Thank you! We already have your active inquiry for this campaign and an advisor will follow up shortly.";

        return new PublicCampaignRespondResult(
                campaign.getCampaignCode(),
                !leadResult.created(),
                message
        );
    }
}
