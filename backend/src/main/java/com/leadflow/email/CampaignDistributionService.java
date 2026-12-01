package com.leadflow.email;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.recipient.ActionTokenPurpose;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.recipient.RecipientTokenService;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates campaign email distribution to eligible non-unsubscribed recipients and email statistics.
 */
@Service
public class CampaignDistributionService {

    private final CampaignRepository campaignRepository;
    private final CampaignRecipientRepository recipientRepository;
    private final EmailMessageRepository emailMessageRepository;
    private final CampaignEventRepository campaignEventRepository;
    private final RecipientTokenService tokenService;
    private final CampaignEmailTemplateService templateService;
    private final EmailService emailService;
    private final OwnershipService ownershipService;
    private final AuditService auditService;

    public CampaignDistributionService(
            CampaignRepository campaignRepository,
            CampaignRecipientRepository recipientRepository,
            EmailMessageRepository emailMessageRepository,
            CampaignEventRepository campaignEventRepository,
            RecipientTokenService tokenService,
            CampaignEmailTemplateService templateService,
            EmailService emailService,
            OwnershipService ownershipService,
            AuditService auditService
    ) {
        this.campaignRepository = campaignRepository;
        this.recipientRepository = recipientRepository;
        this.emailMessageRepository = emailMessageRepository;
        this.campaignEventRepository = campaignEventRepository;
        this.tokenService = tokenService;
        this.templateService = templateService;
        this.emailService = emailService;
        this.ownershipService = ownershipService;
        this.auditService = auditService;
    }

    @Transactional
    public EmailDistributionResult sendCampaignEmails(LeadFlowUserDetails actor, Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found"));
        ownershipService.requireCampaignEditAccess(actor, campaign.getCreatedBy().getId());

        if (campaign.getStatus() != CampaignStatus.APPROVED && campaign.getStatus() != CampaignStatus.ACTIVE) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CAMPAIGN_NOT_SENDABLE",
                    "Emails can only be sent for APPROVED or ACTIVE campaigns"
            );
        }
        if (LocalDate.now().isAfter(campaign.getEndDate())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CAMPAIGN_EXPIRED",
                    "Emails cannot be sent for an expired campaign"
            );
        }

        List<CampaignRecipient> eligible = recipientRepository.findByCampaignIdAndStatus(
                campaignId,
                RecipientStatus.PENDING
        );

        Instant expiresAt = campaign.getEndDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        String subject = templateService.buildSubject(campaign.getProduct().getProductCode(), campaign.getName());

        int sentCount = 0;
        int failedCount = 0;

        for (CampaignRecipient recipient : eligible) {
            String rawResponseToken = tokenService.issueResponseToken(recipient, expiresAt);
            String rawUnsubToken = tokenService.issueActionToken(recipient, ActionTokenPurpose.UNSUBSCRIBE, expiresAt);

            String htmlBody = templateService.renderCampaignHtml(new CampaignEmailTemplateRequest(
                    campaign.getProduct().getProductCode(),
                    campaign.getCampaignCode(),
                    campaign.getName(),
                    campaign.getDescription(),
                    recipient.getContact().getFullName(),
                    rawResponseToken,
                    rawUnsubToken
            ));

            EmailMessage emailMessage = new EmailMessage();
            emailMessage.setRecipient(recipient);
            emailMessage.setProvider(EmailProvider.MAILPIT);
            emailMessage.setRecipientEmail(recipient.getEmailAddressSnapshot());
            emailMessage.setSubject(subject);
            emailMessage.setStatus(EmailMessageStatus.QUEUED);
            emailMessage = emailMessageRepository.save(emailMessage);

            recordEvent(campaign, recipient, CampaignEventType.EMAIL_QUEUED, "EMAIL_DISTRIBUTION", emailMessage.getId().toString());

            try {
                EmailDispatchResult dispatch = emailService.sendCampaignEmail(
                        new EmailDispatchRequest(recipient.getEmailAddressSnapshot(), subject, htmlBody)
                );
                emailMessage.setProvider(EmailProvider.valueOf(dispatch.provider()));
                emailMessage.setProviderMessageId(dispatch.providerMessageId());
                emailMessage.setStatus(EmailMessageStatus.SENT);
                emailMessage.setSentAt(Instant.now());
                emailMessageRepository.save(emailMessage);

                recipient.setStatus(RecipientStatus.SENT);
                recipientRepository.save(recipient);

                recordEvent(
                        campaign,
                        recipient,
                        CampaignEventType.EMAIL_SENT,
                        dispatch.provider(),
                        dispatch.providerMessageId()
                );
                sentCount++;
            } catch (RuntimeException ex) {
                emailMessage.setStatus(EmailMessageStatus.FAILED);
                emailMessage.setErrorMessage(ex.getMessage());
                emailMessageRepository.save(emailMessage);
                failedCount++;
            }
        }

        Map<String, Object> auditData = new LinkedHashMap<>();
        auditData.put("campaignId", campaignId);
        auditData.put("eligibleCount", eligible.size());
        auditData.put("sentCount", sentCount);
        auditData.put("failedCount", failedCount);
        auditService.record(actor.getId(), "CAMPAIGN", campaignId, "CAMPAIGN_EMAILS_SENT", null, auditData);

        return new EmailDistributionResult(campaignId, eligible.size(), sentCount, failedCount);
    }

    @Transactional(readOnly = true)
    public CampaignEmailStatsDto getEmailStatistics(LeadFlowUserDetails actor, Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found"));
        ownershipService.requireCampaignViewAccess(actor, campaign.getCreatedBy().getId());

        return new CampaignEmailStatsDto(
                campaignId,
                recipientRepository.countByCampaignId(campaignId),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.PENDING),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.SENT),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.DELIVERED),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.BOUNCED),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.RESPONDED),
                recipientRepository.countByCampaignIdAndStatus(campaignId, RecipientStatus.UNSUBSCRIBED),
                emailMessageRepository.countByRecipientCampaignIdAndStatus(campaignId, EmailMessageStatus.FAILED)
        );
    }

    private void recordEvent(
            Campaign campaign,
            CampaignRecipient recipient,
            CampaignEventType eventType,
            String source,
            String reference
    ) {
        CampaignEvent event = new CampaignEvent();
        event.setCampaign(campaign);
        event.setRecipient(recipient);
        event.setEventType(eventType);
        event.setEventSource(source);
        event.setEventReference(reference);
        campaignEventRepository.save(event);
    }
}
