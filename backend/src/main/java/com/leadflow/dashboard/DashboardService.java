package com.leadflow.dashboard;

import com.leadflow.campaign.CampaignRepository;
import com.leadflow.campaign.CampaignStatus;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final LeadRepository leadRepository;
    private final QuoteRepository quoteRepository;
    private final ConversionRepository conversionRepository;
    private final CampaignEventRepository campaignEventRepository;

    public DashboardService(
            UserRepository userRepository,
            CampaignRepository campaignRepository,
            CampaignRecipientRepository campaignRecipientRepository,
            LeadRepository leadRepository,
            QuoteRepository quoteRepository,
            ConversionRepository conversionRepository,
            CampaignEventRepository campaignEventRepository) {
        this.userRepository = userRepository;
        this.campaignRepository = campaignRepository;
        this.campaignRecipientRepository = campaignRecipientRepository;
        this.leadRepository = leadRepository;
        this.quoteRepository = quoteRepository;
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

    static double percentage(long numerator, long denominator) {
        if (denominator <= 0 || numerator <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(numerator * 100.0 / denominator)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
