package com.leadflow.lead;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.contact.Contact;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class LeadServiceTest {

    @Mock
    private LeadRepository leadRepository;

    @Mock
    private LeadActivityRepository leadActivityRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private OwnershipService ownershipService;
    private LeadService leadService;

    @BeforeEach
    void setUp() {
        ownershipService = new OwnershipService();
        leadService = new LeadService(
                leadRepository,
                leadActivityRepository,
                userRepository,
                ownershipService,
                auditService
        );
    }

    @Test
    void listLeadsScopesSalesAgentToAssignedAgentId() {
        LeadFlowUserDetails agent = userDetails(11L, Role.SALES_AGENT);
        Lead lead = buildLead(101L, 11L, 21L);
        when(leadRepository.searchLeads(
                eq(11L), isNull(), eq(false), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(lead)));

        PageResponse<LeadDto> response = leadService.listLeads(agent, null, null, null, false, null, 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).assignedAgentId()).isEqualTo(11L);
        verify(leadRepository).searchLeads(
                eq(11L), isNull(), eq(false), isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    void listLeadsScopesCampaignManagerToOwnCampaignsAndRejectsUnderwriter() {
        LeadFlowUserDetails cm = userDetails(21L, Role.CAMPAIGN_MANAGER);
        when(leadRepository.searchLeads(
                isNull(), eq(21L), eq(false), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        PageResponse<LeadDto> response = leadService.listLeads(cm, null, null, null, false, null, 0, 20);
        assertThat(response.items()).isEmpty();

        LeadFlowUserDetails underwriter = userDetails(31L, Role.UNDERWRITER);
        assertThatThrownBy(() -> leadService.listLeads(underwriter, null, null, null, false, null, 0, 20))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void getLeadEnforcesOwnershipAndThrowsWhenMissing() {
        when(leadRepository.findByIdWithDetails(999L)).thenReturn(Optional.empty());
        LeadFlowUserDetails admin = userDetails(1L, Role.ADMIN);
        assertThatThrownBy(() -> leadService.getLead(admin, 999L))
                .isInstanceOf(ResourceNotFoundException.class);

        Lead lead = buildLead(101L, 11L, 21L);
        when(leadRepository.findByIdWithDetails(101L)).thenReturn(Optional.of(lead));
        when(leadActivityRepository.findByLeadIdOrderByCreatedAtAsc(101L)).thenReturn(List.of());

        LeadDetailDto dto = leadService.getLead(userDetails(11L, Role.SALES_AGENT), 101L);
        assertThat(dto.id()).isEqualTo(101L);
        assertThat(dto.contactName()).isEqualTo("Asha Nair");

        assertThatThrownBy(() -> leadService.getLead(userDetails(12L, Role.SALES_AGENT), 101L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void updateLeadStatusEnforcesLostReasonAndRecordsActivityAndAudit() {
        Lead lead = buildLead(101L, 11L, 21L);
        LeadFlowUserDetails agent = userDetails(11L, Role.SALES_AGENT);
        when(leadRepository.findByIdWithDetails(101L)).thenReturn(Optional.of(lead));

        assertThatThrownBy(() -> leadService.updateLeadStatus(
                agent, 101L, new UpdateLeadStatusRequest(LeadStatus.LOST, "   ")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("LOST_REASON_REQUIRED"));

        assertThatThrownBy(() -> leadService.updateLeadStatus(
                agent, 101L, new UpdateLeadStatusRequest(LeadStatus.CONVERTED, null)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_LEAD_TRANSITION"));

        when(leadRepository.save(any(Lead.class))).thenAnswer(inv -> inv.getArgument(0));
        when(userRepository.getReferenceById(11L)).thenReturn(lead.getAssignedAgent());
        when(leadActivityRepository.findByLeadIdOrderByCreatedAtAsc(101L)).thenReturn(List.of());

        LeadDetailDto updated = leadService.updateLeadStatus(
                agent, 101L, new UpdateLeadStatusRequest(LeadStatus.LOST, "Customer chose competitor"));

        assertThat(updated.status()).isEqualTo(LeadStatus.LOST);
        assertThat(updated.lostReason()).isEqualTo("Customer chose competitor");
        verify(leadActivityRepository).save(any(LeadActivity.class));
        verify(auditService).record(eq(11L), eq("LEAD"), eq(101L), eq("LEAD_STATUS_UPDATED"), any(), any());
    }

    @Test
    void addLeadActivityValidatesTypeEnforcesOwnershipAndAudits() {
        Lead lead = buildLead(101L, 11L, 21L);
        LeadFlowUserDetails agent = userDetails(11L, Role.SALES_AGENT);
        LeadFlowUserDetails otherAgent = userDetails(12L, Role.SALES_AGENT);
        when(leadRepository.findByIdWithDetails(101L)).thenReturn(Optional.of(lead));

        assertThatThrownBy(() -> leadService.addLeadActivity(
                otherAgent, 101L, new CreateLeadActivityRequest("CALL", "Called customer")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> leadService.addLeadActivity(
                agent, 101L, new CreateLeadActivityRequest("INVALID", "Invalid")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_ACTIVITY_TYPE"));

        when(userRepository.getReferenceById(11L)).thenReturn(lead.getAssignedAgent());
        when(leadActivityRepository.save(any(LeadActivity.class))).thenAnswer(inv -> {
            LeadActivity saved = inv.getArgument(0);
            setId(saved, 555L);
            return saved;
        });

        LeadActivityDto dto = leadService.addLeadActivity(
                agent, 101L, new CreateLeadActivityRequest("follow_up", "Scheduled callback for Friday"));

        assertThat(dto.id()).isEqualTo(555L);
        assertThat(dto.activityType()).isEqualTo("FOLLOW_UP");
        assertThat(dto.description()).isEqualTo("Scheduled callback for Friday");
        verify(auditService).record(eq(11L), eq("LEAD_ACTIVITY"), eq(555L), eq("LEAD_ACTIVITY_ADDED"), isNull(), any());
    }

    private LeadFlowUserDetails userDetails(Long id, Role role) {
        User user = new User();
        setId(user, id);
        user.setEmail(role.name().toLowerCase() + "@leadflow.test");
        user.setFullName(role.name());
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setActive(true);
        return new LeadFlowUserDetails(user);
    }

    private Lead buildLead(Long leadId, Long agentId, Long campaignOwnerId) {
        Contact contact = new Contact();
        setId(contact, 50L);
        contact.setFullName("Asha Nair");
        contact.setEmail("asha@example.com");
        contact.setPhone("+919876501001");
        contact.setAge(32);
        contact.setStateCode("KA");
        contact.setPostalCode("560001");

        Product product = new Product();
        setId(product, 1L);
        product.setProductCode(ProductCode.HEALTH);
        product.setProductName("Health Shield Insurance");

        User owner = new User();
        setId(owner, campaignOwnerId);
        owner.setFullName("CM Owner");

        Campaign campaign = new Campaign();
        setId(campaign, 70L);
        campaign.setCampaignCode("LF-HLT-2026-601");
        campaign.setName("Health Campaign");
        campaign.setProduct(product);
        campaign.setCreatedBy(owner);

        User agent = new User();
        setId(agent, agentId);
        agent.setFullName("Sales Agent");
        agent.setEmail("agent@leadflow.test");

        Lead lead = new Lead();
        setId(lead, leadId);
        lead.setContact(contact);
        lead.setCampaign(campaign);
        lead.setProduct(product);
        lead.setAssignedAgent(agent);
        lead.setStatus(LeadStatus.NEW);
        lead.setSource("CAMPAIGN_RESPONSE");
        return lead;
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
