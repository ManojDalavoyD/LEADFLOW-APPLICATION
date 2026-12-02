package com.leadflow.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.email.CampaignEvent;
import com.leadflow.email.CampaignEventRepository;
import com.leadflow.email.CampaignEventType;
import com.leadflow.lead.LeadRepository;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private ConversionRepository conversionRepository;

    @Mock
    private CampaignEventRepository campaignEventRepository;

    private DashboardService service;

    @BeforeEach
    void setUp() {
        service = new DashboardService(
                userRepository,
                campaignRepository,
                leadRepository,
                quoteRepository,
                conversionRepository,
                campaignEventRepository);
    }

    @Test
    void getAdminDashboardAggregatesTotalsAndRecentActivity() {
        when(userRepository.count()).thenReturn(12L);
        when(userRepository.countByActiveTrue()).thenReturn(10L);
        when(campaignRepository.count()).thenReturn(4L);
        when(leadRepository.count()).thenReturn(25L);
        when(quoteRepository.count()).thenReturn(18L);
        when(conversionRepository.count()).thenReturn(6L);

        Campaign campaign = new Campaign();
        campaign.setId(3L);
        campaign.setName("Health Q4");

        CampaignEvent event = new CampaignEvent();
        event.setCampaign(campaign);
        event.setEventType(CampaignEventType.QUOTE_GENERATED);
        event.setEventSource("QUOTE_SERVICE");
        event.setEventReference("LFQ-H-001");
        event.setOccurredAt(Instant.now());

        when(campaignEventRepository.findRecentWithCampaign(any())).thenReturn(List.of(event));

        AdminDashboardDto dto = service.getAdminDashboard();

        assertThat(dto.totalUsers()).isEqualTo(12L);
        assertThat(dto.activeUsers()).isEqualTo(10L);
        assertThat(dto.totalCampaigns()).isEqualTo(4L);
        assertThat(dto.totalLeads()).isEqualTo(25L);
        assertThat(dto.totalQuotes()).isEqualTo(18L);
        assertThat(dto.totalConversions()).isEqualTo(6L);
        assertThat(dto.recentCampaignActivity()).hasSize(1);
        assertThat(dto.recentCampaignActivity().getFirst().campaignName()).isEqualTo("Health Q4");
    }
}
