package com.leadflow.dashboard;

import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.contactimport.ContactImport;
import com.leadflow.contactimport.ContactImportRepository;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.LeadActivityRepository;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.underwriting.UnderwritingDecision;
import com.leadflow.underwriting.UnderwritingReviewRepository;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role-specific dashboard aggregation service.
 */
@Service
public class DashboardService {

    private static final int RECENT_ACTIVITY_LIMIT = 15;

    private final UserRepository userRepository;
    private final CampaignRepository campaignRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final ContactImportRepository contactImportRepository;
    private final LeadRepository leadRepository;
    private final LeadActivityRepository leadActivityRepository;
    private final QuoteRepository quoteRepository;
    private final UnderwritingReviewRepository underwritingReviewRepository;
    private final ConversionRepository conversionRepository;
    private final CampaignEventRepository campaignEventRepository;

    public DashboardService(
            UserRepository userRepository,
            CampaignRepository campaignRepository,
            CampaignRecipientRepository campaignRecipientRepository,
            ContactImportRepository contactImportRepository,
            LeadRepository leadRepository,
            LeadActivityRepository leadActivityRepository,
            QuoteRepository quoteRepository,
            UnderwritingReviewRepository underwritingReviewRepository,
            ConversionRepository conversionRepository,
            CampaignEventRepository campaignEventRepository) {
        this.userRepository = userRepository;
        this.campaignRepository = campaignRepository;
        this.campaignRecipientRepository = campaignRecipientRepository;
        this.contactImportRepository = contactImportRepository;
        this.leadRepository = leadRepository;
        this.leadActivityRepository = leadActivityRepository;
        this.quoteRepository = quoteRepository;
        this.underwritingReviewRepository = underwritingReviewRepository;
        this.conversionRepository = conversionRepository;
        this.campaignEventRepository = campaignEventRepository;
    }

    /**
     * Aggregates platform-wide totals and recent campaign activity for {@code ADMIN}.
     */
    @Transactional(readOnly = true)
    public AdminDashboardDto getAdminDashboard() {
        List<AdminDashboardDto.CampaignActivityItem> recentActivity = campaignEventRepository
                .findRecentWithCampaign(PageRequest.of(0, RECENT_ACTIVITY_LIMIT))
                .stream()
                .map(event -> new AdminDashboardDto.CampaignActivityItem(
                        event.getId(),
                        event.getCampaign().getId(),
                        event.getCampaign().getName(),
                        event.getEventType().name(),
                        event.getEventSource(),
                        event.getEventReference(),
                        event.getOccurredAt()
                ))
                .toList();

        return new AdminDashboardDto(
                userRepository.count(),
                userRepository.countByActiveTrue(),
                campaignRepository.count(),
                leadRepository.count(),
                quoteRepository.count(),
                conversionRepository.count(),
                recentActivity);
    }

    /**
     * Aggregates department funnel counts, rates, and agent performance for {@code MARKETING_MANAGER}.
     */
    @Transactional(readOnly = true)
    public MarketingManagerDashboardDto getMarketingManagerDashboard() {
        long totalCampaigns = campaignRepository.count();
        long pendingApprovals = campaignRepository.countByStatus(CampaignStatus.PENDING_APPROVAL);
        long contactsImported = campaignRecipientRepository.count();
        long emailsSent = campaignEventRepository.countByEventType(CampaignEventType.EMAIL_SENT);
        long emailsDelivered = campaignEventRepository.countByEventType(CampaignEventType.EMAIL_DELIVERED);
        long emailsBounced = campaignEventRepository.countByEventType(CampaignEventType.EMAIL_BOUNCED);
        long uniqueClicks = campaignEventRepository.countDistinctRecipientByEventType(
                CampaignEventType.LINK_CLICKED);
        long validResponses = campaignEventRepository.countDistinctRecipientByEventType(
                CampaignEventType.FORM_SUBMITTED);
        long totalLeads = leadRepository.count();
        long totalQuotes = quoteRepository.count();
        long totalConversions = conversionRepository.count();

        double deliveryRate = percentage(emailsDelivered, emailsSent);
        double bounceRate = percentage(emailsBounced, emailsSent);
        double uniqueClickRate = percentage(uniqueClicks, emailsDelivered);
        double responseRate = percentage(validResponses, contactsImported);
        double leadGenerationRate = percentage(totalLeads, validResponses);
        double conversionRate = percentage(totalConversions, totalLeads);

        List<User> agents = userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true);
        List<MarketingManagerDashboardDto.AgentPerformanceItem> agentPerformance = agents.stream()
                .map(agent -> {
                    long assigned = leadRepository.countByAssignedAgentId(agent.getId());
                    long converted = leadRepository.countByAssignedAgentIdAndStatus(
                            agent.getId(), LeadStatus.CONVERTED);
                    return new MarketingManagerDashboardDto.AgentPerformanceItem(
                            agent.getId(),
                            agent.getFullName(),
                            assigned,
                            converted,
                            percentage(converted, assigned));
                })
                .toList();

        return new MarketingManagerDashboardDto(
                totalCampaigns,
                pendingApprovals,
                contactsImported,
                emailsSent,
                emailsDelivered,
                emailsBounced,
                uniqueClicks,
                validResponses,
                totalLeads,
                totalQuotes,
                totalConversions,
                deliveryRate,
                bounceRate,
                uniqueClickRate,
                responseRate,
                leadGenerationRate,
                conversionRate,
                agentPerformance);
    }

    /**
     * Aggregates metrics strictly for campaigns created by {@code ownerId}.
     */
    @Transactional(readOnly = true)
    public CampaignManagerDashboardDto getCampaignManagerDashboard(Long ownerId) {
        List<Campaign> ownedCampaigns = campaignRepository.findByCreatedByIdOrderByCreatedAtDesc(ownerId);
        List<CampaignManagerDashboardDto.CampaignSummaryItem> summaries = new ArrayList<>(ownedCampaigns.size());

        long csvAcceptedTotal = 0;
        long csvRejectedTotal = 0;
        long csvDuplicateTotal = 0;
        long sentTotal = 0;
        long deliveredTotal = 0;
        long bouncedTotal = 0;
        long uniqueClicksTotal = 0;
        long validResponsesTotal = 0;
        long leadsTotal = 0;
        long quotesTotal = 0;
        long conversionsTotal = 0;

        for (Campaign campaign : ownedCampaigns) {
            Long cid = campaign.getId();
            List<ContactImport> imports = contactImportRepository.findByCampaignIdOrderByCreatedAtDesc(cid);
            long accepted = imports.stream().mapToLong(ContactImport::getAcceptedCount).sum();
            long rejected = imports.stream().mapToLong(ContactImport::getRejectedCount).sum();
            long duplicate = imports.stream().mapToLong(ContactImport::getDuplicateCount).sum();

            long sent = campaignEventRepository.countByCampaignIdAndEventType(cid, CampaignEventType.EMAIL_SENT);
            long delivered = campaignEventRepository.countByCampaignIdAndEventType(
                    cid, CampaignEventType.EMAIL_DELIVERED);
            long bounced = campaignEventRepository.countByCampaignIdAndEventType(
                    cid, CampaignEventType.EMAIL_BOUNCED);
            long clicks = campaignEventRepository.countDistinctRecipientByCampaignIdAndEventType(
                    cid, CampaignEventType.LINK_CLICKED);
            long responses = campaignEventRepository.countDistinctRecipientByCampaignIdAndEventType(
                    cid, CampaignEventType.FORM_SUBMITTED);
            long leads = leadRepository.countByCampaignId(cid);
            long quotes = quoteRepository.countByLeadCampaignId(cid);
            long conversions = conversionRepository.countByLeadCampaignId(cid);

            csvAcceptedTotal += accepted;
            csvRejectedTotal += rejected;
            csvDuplicateTotal += duplicate;
            sentTotal += sent;
            deliveredTotal += delivered;
            bouncedTotal += bounced;
            uniqueClicksTotal += clicks;
            validResponsesTotal += responses;
            leadsTotal += leads;
            quotesTotal += quotes;
            conversionsTotal += conversions;

            summaries.add(new CampaignManagerDashboardDto.CampaignSummaryItem(
                    cid,
                    campaign.getCampaignCode(),
                    campaign.getName(),
                    campaign.getProduct().getProductCode(),
                    campaign.getStatus(),
                    accepted,
                    rejected,
                    duplicate,
                    sent,
                    delivered,
                    bounced,
                    clicks,
                    responses,
                    leads,
                    quotes,
                    conversions));
        }

        List<User> agents = userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true);
        List<MarketingManagerDashboardDto.AgentPerformanceItem> agentPerformance = agents.stream()
                .map(agent -> {
                    long assigned = leadRepository.countByCampaignCreatedByIdAndAssignedAgentId(
                            ownerId, agent.getId());
                    long converted = leadRepository.countByCampaignCreatedByIdAndAssignedAgentIdAndStatus(
                            ownerId, agent.getId(), LeadStatus.CONVERTED);
                    return new MarketingManagerDashboardDto.AgentPerformanceItem(
                            agent.getId(),
                            agent.getFullName(),
                            assigned,
                            converted,
                            percentage(converted, assigned));
                })
                .toList();

        return new CampaignManagerDashboardDto(
                ownedCampaigns.size(),
                csvAcceptedTotal,
                csvRejectedTotal,
                csvDuplicateTotal,
                sentTotal,
                deliveredTotal,
                bouncedTotal,
                uniqueClicksTotal,
                validResponsesTotal,
                leadsTotal,
                quotesTotal,
                conversionsTotal,
                summaries,
                agentPerformance);
    }

    /**
     * Aggregates personal lead, quote, conversion, and follow-up metrics for a {@code SALES_AGENT}.
     */
    @Transactional(readOnly = true)
    public SalesAgentDashboardDto getSalesAgentDashboard(Long agentId) {
        long assigned = leadRepository.countByAssignedAgentId(agentId);
        long newLeads = leadRepository.countByAssignedAgentIdAndStatus(agentId, LeadStatus.NEW);
        long contacted = leadRepository.countByAssignedAgentIdAndStatus(agentId, LeadStatus.CONTACTED);
        long quoted = leadRepository.countByAssignedAgentIdAndStatus(agentId, LeadStatus.QUOTED);
        long quotesGenerated = quoteRepository.countByLeadAssignedAgentId(agentId);
        long converted = leadRepository.countByAssignedAgentIdAndStatus(agentId, LeadStatus.CONVERTED);
        long lost = leadRepository.countByAssignedAgentIdAndStatus(agentId, LeadStatus.LOST);

        List<SalesAgentDashboardDto.FollowUpItem> followUps = leadActivityRepository
                .findRecentByAssignedAgentId(agentId, PageRequest.of(0, 10))
                .stream()
                .map(a -> new SalesAgentDashboardDto.FollowUpItem(
                        a.getId(),
                        a.getLead().getId(),
                        a.getLead().getContact().getFullName(),
                        a.getActivityType(),
                        a.getDescription(),
                        a.getCreatedAt()))
                .toList();

        return new SalesAgentDashboardDto(
                assigned,
                newLeads,
                contacted,
                quoted,
                quotesGenerated,
                converted,
                lost,
                percentage(converted, assigned),
                followUps);
    }

    /**
     * Aggregates pending underwriting count, decision totals, and immutable review history.
     */
    @Transactional(readOnly = true)
    public UnderwriterDashboardDto getUnderwriterDashboard() {
        long pendingCount = quoteRepository.countByStatus(com.leadflow.quote.QuoteStatus.PENDING_UNDERWRITING);
        long approvedCount = underwritingReviewRepository.countByDecision(UnderwritingDecision.APPROVED);
        long rejectedCount = underwritingReviewRepository.countByDecision(UnderwritingDecision.REJECTED);

        List<UnderwriterDashboardDto.ReviewHistoryItem> history = underwritingReviewRepository
                .findRecentWithDetails(PageRequest.of(0, 20))
                .stream()
                .map(r -> new UnderwriterDashboardDto.ReviewHistoryItem(
                        r.getId(),
                        r.getQuote().getId(),
                        r.getQuote().getQuoteNumber(),
                        r.getQuote().getProduct().getProductCode(),
                        r.getQuote().getLead().getContact().getFullName(),
                        r.getUnderwriter().getFullName(),
                        r.getDecision(),
                        r.getDecisionReason(),
                        r.getReviewedAt()))
                .toList();

        return new UnderwriterDashboardDto(
                pendingCount,
                approvedCount,
                rejectedCount,
                history);
    }

    static double percentage(long numerator, long denominator) {
        if (denominator <= 0 || numerator <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(numerator * 100.0 / denominator)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
