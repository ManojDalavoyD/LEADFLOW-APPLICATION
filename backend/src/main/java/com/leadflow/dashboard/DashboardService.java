package com.leadflow.dashboard;

import com.leadflow.campaign.CampaignRepository;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.lead.LeadRepository;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.user.UserRepository;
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
    private final LeadRepository leadRepository;
    private final QuoteRepository quoteRepository;
    private final ConversionRepository conversionRepository;
    private final CampaignEventRepository campaignEventRepository;

    public DashboardService(
            UserRepository userRepository,
            CampaignRepository campaignRepository,
            LeadRepository leadRepository,
            QuoteRepository quoteRepository,
            ConversionRepository conversionRepository,
            CampaignEventRepository campaignEventRepository) {
        this.userRepository = userRepository;
        this.campaignRepository = campaignRepository;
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
}
