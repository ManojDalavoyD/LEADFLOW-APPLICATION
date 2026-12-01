package com.leadflow.lead;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.contact.Contact;
import com.leadflow.product.Product;
import com.leadflow.response.CampaignResponse;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LeadAssignmentServiceTest {

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private LeadActivityRepository leadActivityRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SystemSettingRepository systemSettingRepository;

    @Mock
    private AuditService auditService;

    private LeadAssignmentService service;

    @BeforeEach
    void setUp() {
        service = new LeadAssignmentService(
                leadRepository,
                leadActivityRepository,
                userRepository,
                systemSettingRepository,
                auditService
        );
    }

    @Test
    void reusesExistingActiveLeadWithoutAdvancingRoundRobinCursor() {
        CampaignResponse response = buildResponse(10L, 20L);
        Lead existingLead = new Lead();
        setId(existingLead, 99L);
        when(leadRepository.findFirstByContactIdAndCampaignIdAndStatusNot(10L, 20L, LeadStatus.LOST))
                .thenReturn(Optional.of(existingLead));

        LeadCreationResult result = service.createOrReuseLeadFromResponse(response);

        assertThat(result.created()).isFalse();
        assertThat(result.lead().getId()).isEqualTo(99L);
        verify(leadRepository, never()).save(any());
        verify(systemSettingRepository, never()).findBySettingKeyForUpdate(any());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void assignsAgentsDeterministicallyInRoundRobinAndWrapsAround() {
        User agent1 = buildAgent(101L, "Agent One");
        User agent2 = buildAgent(102L, "Agent Two");

        SystemSetting cursor = new SystemSetting();
        cursor.setSettingKey(LeadAssignmentService.ROUND_ROBIN_CURSOR_KEY);
        cursor.setSettingValue(Map.of(LeadAssignmentService.LAST_ASSIGNED_AGENT_ID_FIELD, 101L));

        when(leadRepository.findFirstByContactIdAndCampaignIdAndStatusNot(10L, 20L, LeadStatus.LOST))
                .thenReturn(Optional.empty());
        when(userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true))
                .thenReturn(List.of(agent1, agent2));
        when(systemSettingRepository.findBySettingKeyForUpdate(LeadAssignmentService.ROUND_ROBIN_CURSOR_KEY))
                .thenReturn(Optional.of(cursor));
        when(leadRepository.save(any(Lead.class))).thenAnswer(invocation -> {
            Lead saved = invocation.getArgument(0);
            setId(saved, 501L);
            return saved;
        });

        LeadCreationResult first = service.createOrReuseLeadFromResponse(buildResponse(10L, 20L));
        assertThat(first.created()).isTrue();
        assertThat(first.lead().getAssignedAgent().getId()).isEqualTo(102L);
        assertThat(cursor.getSettingValue().get(LeadAssignmentService.LAST_ASSIGNED_AGENT_ID_FIELD))
                .isEqualTo(102L);

        // Next call wraps around to agent1
        when(leadRepository.findFirstByContactIdAndCampaignIdAndStatusNot(11L, 20L, LeadStatus.LOST))
                .thenReturn(Optional.empty());
        LeadCreationResult second = service.createOrReuseLeadFromResponse(buildResponse(11L, 20L));
        assertThat(second.created()).isTrue();
        assertThat(second.lead().getAssignedAgent().getId()).isEqualTo(101L);
        assertThat(cursor.getSettingValue().get(LeadAssignmentService.LAST_ASSIGNED_AGENT_ID_FIELD))
                .isEqualTo(101L);
    }

    @Test
    void leavesAssignedAgentNullWhenNoActiveSalesAgentsExist() {
        CampaignResponse response = buildResponse(10L, 20L);
        when(leadRepository.findFirstByContactIdAndCampaignIdAndStatusNot(10L, 20L, LeadStatus.LOST))
                .thenReturn(Optional.empty());
        when(userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true))
                .thenReturn(List.of());
        when(leadRepository.save(any(Lead.class))).thenAnswer(invocation -> {
            Lead saved = invocation.getArgument(0);
            setId(saved, 502L);
            return saved;
        });

        LeadCreationResult result = service.createOrReuseLeadFromResponse(response);

        assertThat(result.created()).isTrue();
        assertThat(result.lead().getAssignedAgent()).isNull();
        assertThat(result.lead().getStatus()).isEqualTo(LeadStatus.NEW);
        verify(systemSettingRepository, never()).save(any());
        verify(auditService).record(eq(null), eq("LEAD"), eq(502L), eq("LEAD_CREATED"), eq(null), any());
    }

    private CampaignResponse buildResponse(Long contactId, Long campaignId) {
        Contact contact = new Contact();
        setId(contact, contactId);

        Product product = new Product();
        setId(product, 1L);

        Campaign campaign = new Campaign();
        setId(campaign, campaignId);
        campaign.setProduct(product);

        CampaignResponse response = new CampaignResponse();
        response.setContact(contact);
        response.setCampaign(campaign);
        return response;
    }

    private User buildAgent(Long id, String fullName) {
        User user = new User();
        setId(user, id);
        user.setFullName(fullName);
        user.setRole(Role.SALES_AGENT);
        user.setActive(true);
        return user;
    }

    private void setId(Object target, Long id) {
        try {
            Field field = target.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(target, id);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
