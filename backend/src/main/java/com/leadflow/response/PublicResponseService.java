package com.leadflow.response;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.contactimport.RegionalContactValidator;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.LeadAssignmentService;
import com.leadflow.lead.LeadCreationResult;
import com.leadflow.recipient.ActionTokenPurpose;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientActionToken;
import com.leadflow.recipient.RecipientActionTokenRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.recipient.RecipientTokenService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles public campaign link resolution (click tracking only) and consented response submission.
 */
@Service
public class PublicResponseService {

    private final RecipientTokenService tokenService;
    private final CampaignRecipientRepository recipientRepository;
    private final RecipientActionTokenRepository actionTokenRepository;
    private final CampaignResponseRepository responseRepository;
    private final CampaignEventRepository campaignEventRepository;
    private final RegionalContactValidator regionalValidator;
    private final AuditService auditService;
    private final LeadAssignmentService leadAssignmentService;

    public PublicResponseService(
            RecipientTokenService tokenService,
            CampaignRecipientRepository recipientRepository,
            RecipientActionTokenRepository actionTokenRepository,
            CampaignResponseRepository responseRepository,
            CampaignEventRepository campaignEventRepository,
            RegionalContactValidator regionalValidator,
            AuditService auditService,
            LeadAssignmentService leadAssignmentService
    ) {
        this.tokenService = tokenService;
        this.recipientRepository = recipientRepository;
        this.actionTokenRepository = actionTokenRepository;
        this.responseRepository = responseRepository;
        this.campaignEventRepository = campaignEventRepository;
        this.regionalValidator = regionalValidator;
        this.auditService = auditService;
        this.leadAssignmentService = leadAssignmentService;
    }

    @Transactional
    public PublicCampaignResolveDto resolve(String rawToken) {
        CampaignRecipient recipient = tokenService.validateResponseToken(rawToken);
        Campaign campaign = recipient.getCampaign();
        ensureCampaignActiveOrApproved(campaign);

        if (recipient.getFirstClickedAt() == null) {
            recipient.setFirstClickedAt(Instant.now());
            recipientRepository.save(recipient);
        }

        recordEvent(campaign, recipient, CampaignEventType.LINK_CLICKED, "PUBLIC_LINK", null);

        boolean alreadyResponded = recipient.getStatus() == RecipientStatus.RESPONDED
                || responseRepository.existsByRecipientId(recipient.getId());

        return new PublicCampaignResolveDto(
                campaign.getCampaignCode(),
                campaign.getName(),
                campaign.getProduct().getProductCode(),
                campaign.getProduct().getProductName(),
                campaign.getDescription(),
                recipient.getContact().getFullName(),
                recipient.getEmailAddressSnapshot(),
                alreadyResponded,
                alreadyResponded ? "Thank you! Your response for this campaign has already been recorded." : null
        );
    }

    @Transactional
    public PublicCampaignRespondResult respond(PublicCampaignRespondRequest request) {
        if (!Boolean.TRUE.equals(request.consentGiven())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CONSENT_REQUIRED",
                    "Explicit consent is required before submitting"
            );
        }

        String normalizedPhone = regionalValidator.normalizePhone(request.phone())
                .orElseThrow(() -> new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_PHONE",
                        "Phone must be a valid 10-digit Indian mobile number"
                ));

        CampaignRecipient recipient = tokenService.validateResponseToken(request.token());
        Campaign campaign = recipient.getCampaign();
        ensureCampaignActiveOrApproved(campaign);

        if (recipient.getStatus() == RecipientStatus.RESPONDED
                || responseRepository.existsByRecipientId(recipient.getId())) {
            return new PublicCampaignRespondResult(
                    campaign.getCampaignCode(),
                    true,
                    "Your response for this campaign has already been recorded."
            );
        }

        Instant now = Instant.now();
        CampaignResponse response = new CampaignResponse();
        response.setCampaign(campaign);
        response.setRecipient(recipient);
        response.setContact(recipient.getContact());
        response.setSubmittedName(request.fullName().trim());
        response.setSubmittedEmail(request.email().trim().toLowerCase(Locale.ROOT));
        response.setSubmittedPhone(normalizedPhone);
        response.setSubmittedAge(request.age());
        response.setSubmittedCoverage(request.coverageAmount());
        response.setConsentGiven(true);
        response.setConsentAt(now);
        responseRepository.save(response);

        recipient.setStatus(RecipientStatus.RESPONDED);
        recipient.setRespondedAt(now);
        recipientRepository.save(recipient);

        recordEvent(campaign, recipient, CampaignEventType.FORM_SUBMITTED, "PUBLIC_FORM", null);

        LeadCreationResult leadResult = leadAssignmentService.createOrReuseLeadFromResponse(response);
        response.setLeadId(leadResult.lead().getId());
        responseRepository.save(response);

        if (leadResult.created()) {
            recordEvent(
                    campaign,
                    recipient,
                    CampaignEventType.LEAD_CREATED,
                    "PUBLIC_FORM",
                    Map.of("leadId", leadResult.lead().getId())
            );
        }

        return new PublicCampaignRespondResult(
                campaign.getCampaignCode(),
                false,
                "Thank you! Your insurance inquiry has been received."
        );
    }

    @Transactional
    public PublicUnsubscribeResult unsubscribe(String rawToken) {
        RecipientActionToken actionToken = tokenService.validateActionToken(rawToken, ActionTokenPurpose.UNSUBSCRIBE);
        Instant now = Instant.now();

        actionToken.setUsedAt(now);
        actionTokenRepository.save(actionToken);

        CampaignRecipient recipient = actionToken.getRecipient();
        recipient.setStatus(RecipientStatus.UNSUBSCRIBED);
        recipient.setRevokedAt(now);
        recipientRepository.save(recipient);

        Campaign campaign = recipient.getCampaign();
        recordEvent(campaign, recipient, CampaignEventType.UNSUBSCRIBED, "PUBLIC_UNSUBSCRIBE", null);
        auditService.record(
                null,
                "CAMPAIGN_RECIPIENT",
                recipient.getId(),
                "RECIPIENT_UNSUBSCRIBED",
                null,
                Map.of("campaignId", campaign.getId(), "status", RecipientStatus.UNSUBSCRIBED.name())
        );

        return new PublicUnsubscribeResult(true, "You have been unsubscribed from future campaign emails.");
    }

    private void ensureCampaignActiveOrApproved(Campaign campaign) {
        if (campaign.getStatus() != CampaignStatus.APPROVED && campaign.getStatus() != CampaignStatus.ACTIVE) {
            throw new BusinessException(
                    HttpStatus.GONE,
                    "CAMPAIGN_UNAVAILABLE",
                    "This campaign is no longer accepting responses"
            );
        }
        if (LocalDate.now().isAfter(campaign.getEndDate())) {
            throw new BusinessException(
                    HttpStatus.GONE,
                    "CAMPAIGN_EXPIRED",
                    "This campaign has ended"
            );
        }
    }

    private void recordEvent(
            Campaign campaign,
            CampaignRecipient recipient,
            CampaignEventType eventType,
            String source,
            Map<String, Object> metadata
    ) {
        CampaignEvent event = new CampaignEvent();
        event.setCampaign(campaign);
        event.setRecipient(recipient);
        event.setEventType(eventType);
        event.setEventSource(source);
        event.setMetadata(metadata);
        campaignEventRepository.save(event);
    }
}
