package com.leadflow.campaign;

import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.conversion.Conversion;
import com.leadflow.conversion.ConversionRepository;
import com.leadflow.lead.Lead;
import com.leadflow.lead.LeadRepository;
import com.leadflow.lead.LeadStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides role-scoped relationship tracking across campaigns, campaign managers,
 * assigned sales agents, leads, and converted customers.
 */
@Service
public class CampaignRelationshipService {

    private final CampaignRepository campaignRepository;
    private final LeadRepository leadRepository;
    private final ConversionRepository conversionRepository;
    private final OwnershipService ownershipService;

    public CampaignRelationshipService(
            CampaignRepository campaignRepository,
            LeadRepository leadRepository,
            ConversionRepository conversionRepository,
            OwnershipService ownershipService
    ) {
        this.campaignRepository = campaignRepository;
        this.leadRepository = leadRepository;
        this.conversionRepository = conversionRepository;
        this.ownershipService = ownershipService;
    }

    @Transactional(readOnly = true)
    public CampaignRelationshipsDto getCampaignRelationships(LeadFlowUserDetails actor, Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found: " + campaignId));

        boolean isSalesAgentAssigned = actor.getRole() == Role.SALES_AGENT
                && leadRepository.existsByCampaignIdAndAssignedAgentId(campaignId, actor.getId());

        ownershipService.requireCampaignRelationshipViewAccess(
                actor,
                campaign.getCreatedBy().getId(),
                isSalesAgentAssigned
        );

        List<Lead> allCampaignLeads = leadRepository.findAllWithDetailsByCampaignIdOrderByCreatedAtDesc(campaignId);
        List<Conversion> allCampaignConversions = conversionRepository
                .findAllWithDetailsByLeadCampaignIdOrderByConvertedAtDesc(campaignId);

        // Sales agents only see their own leads and conversions within the campaign.
        List<Lead> visibleLeads = actor.getRole() == Role.SALES_AGENT
                ? allCampaignLeads.stream()
                        .filter(l -> l.getAssignedAgent() != null
                                && Objects.equals(l.getAssignedAgent().getId(), actor.getId()))
                        .toList()
                : allCampaignLeads;

        List<Conversion> visibleConversions = actor.getRole() == Role.SALES_AGENT
                ? allCampaignConversions.stream()
                        .filter(c -> c.getLead().getAssignedAgent() != null
                                && Objects.equals(c.getLead().getAssignedAgent().getId(), actor.getId()))
                        .toList()
                : allCampaignConversions;

        Map<Long, String> customerNumberByLeadId = new LinkedHashMap<>();
        for (Conversion conversion : visibleConversions) {
            customerNumberByLeadId.put(
                    conversion.getLead().getId(),
                    conversion.getCustomer().getCustomerNumber()
            );
        }

        List<CampaignRelationshipsDto.CampaignAgentSummary> agents = buildAgentSummaries(visibleLeads);
        List<CampaignRelationshipsDto.CampaignLeadSummary> leadSummaries = visibleLeads.stream()
                .map(lead -> new CampaignRelationshipsDto.CampaignLeadSummary(
                        lead.getId(),
                        lead.getStatus(),
                        lead.getContact().getFullName(),
                        lead.getContact().getEmail(),
                        lead.getContact().getPhone(),
                        lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null,
                        lead.getAssignedAgent() != null ? lead.getAssignedAgent().getFullName() : null,
                        lead.getAssignedAgent() != null ? lead.getAssignedAgent().getEmail() : null,
                        lead.getCreatedAt(),
                        lead.getConvertedAt(),
                        customerNumberByLeadId.get(lead.getId())
                ))
                .toList();

        List<CampaignRelationshipsDto.CampaignCustomerSummary> customerSummaries = visibleConversions.stream()
                .map(conv -> new CampaignRelationshipsDto.CampaignCustomerSummary(
                        conv.getCustomer().getId(),
                        conv.getCustomer().getCustomerNumber(),
                        conv.getLead().getContact().getFullName(),
                        conv.getLead().getContact().getEmail(),
                        conv.getLead().getContact().getPhone(),
                        conv.getLead().getId(),
                        conv.getQuote().getQuoteNumber(),
                        conv.getQuote().getCalculatedPremium(),
                        conv.getLead().getAssignedAgent() != null
                                ? conv.getLead().getAssignedAgent().getFullName()
                                : null,
                        conv.getConvertedAt(),
                        conv.getConvertedBy() != null ? conv.getConvertedBy().getFullName() : null
                ))
                .toList();

        User manager = campaign.getCreatedBy();
        CampaignRelationshipsDto.CampaignUserSummary managerSummary = new CampaignRelationshipsDto.CampaignUserSummary(
                manager.getId(),
                manager.getFullName(),
                manager.getEmail()
        );

        return new CampaignRelationshipsDto(
                CampaignDto.from(campaign),
                managerSummary,
                agents,
                leadSummaries,
                customerSummaries
        );
    }

    @Transactional(readOnly = true)
    public List<AssignedCampaignDto> getAssignedCampaignsForAgent(LeadFlowUserDetails actor) {
        List<Lead> agentLeads = leadRepository
                .findAllWithDetailsByAssignedAgentIdAndCampaignIsNotNullOrderByCreatedAtDesc(actor.getId());
        if (agentLeads.isEmpty()) {
            return List.of();
        }

        List<Long> leadIds = agentLeads.stream().map(Lead::getId).toList();
        Map<Long, String> customerNumberByLeadId = new LinkedHashMap<>();
        for (Conversion conversion : conversionRepository.findAllWithCustomerByLeadIdIn(leadIds)) {
            customerNumberByLeadId.put(
                    conversion.getLead().getId(),
                    conversion.getCustomer().getCustomerNumber()
            );
        }

        Map<Long, List<Lead>> leadsByCampaignId = new LinkedHashMap<>();
        for (Lead lead : agentLeads) {
            leadsByCampaignId
                    .computeIfAbsent(lead.getCampaign().getId(), ignored -> new ArrayList<>())
                    .add(lead);
        }

        List<AssignedCampaignDto> result = new ArrayList<>();
        for (List<Lead> campaignLeads : leadsByCampaignId.values()) {
            Campaign campaign = campaignLeads.get(0).getCampaign();
            User manager = campaign.getCreatedBy();
            long convertedCount = campaignLeads.stream()
                    .filter(l -> l.getStatus() == LeadStatus.CONVERTED)
                    .count();

            List<AssignedCampaignDto.AssignedCampaignCustomerItem> items = campaignLeads.stream()
                    .map(lead -> new AssignedCampaignDto.AssignedCampaignCustomerItem(
                            lead.getId(),
                            lead.getStatus(),
                            customerNumberByLeadId.get(lead.getId()),
                            lead.getContact().getFullName(),
                            lead.getContact().getEmail(),
                            lead.getContact().getPhone(),
                            lead.getCreatedAt(),
                            lead.getConvertedAt()
                    ))
                    .toList();

            result.add(new AssignedCampaignDto(
                    campaign.getId(),
                    campaign.getCampaignCode(),
                    campaign.getName(),
                    campaign.getProduct().getProductCode(),
                    campaign.getProduct().getProductName(),
                    campaign.getStatus(),
                    campaign.getStartDate(),
                    campaign.getEndDate(),
                    manager.getId(),
                    manager.getFullName(),
                    manager.getEmail(),
                    campaignLeads.size(),
                    convertedCount,
                    items
            ));
        }

        return result;
    }

    private List<CampaignRelationshipsDto.CampaignAgentSummary> buildAgentSummaries(List<Lead> leads) {
        Map<Long, AgentCounter> counters = new LinkedHashMap<>();
        for (Lead lead : leads) {
            User agent = lead.getAssignedAgent();
            if (agent == null) {
                continue;
            }
            AgentCounter counter = counters.computeIfAbsent(
                    agent.getId(),
                    ignored -> new AgentCounter(agent)
            );
            counter.leadCount++;
            if (lead.getStatus() == LeadStatus.CONVERTED) {
                counter.convertedCount++;
            }
        }
        return counters.values().stream()
                .map(c -> new CampaignRelationshipsDto.CampaignAgentSummary(
                        c.agent.getId(),
                        c.agent.getFullName(),
                        c.agent.getEmail(),
                        c.leadCount,
                        c.convertedCount
                ))
                .toList();
    }

    private static final class AgentCounter {
        private final User agent;
        private long leadCount;
        private long convertedCount;

        private AgentCounter(User agent) {
            this.agent = agent;
        }
    }
}
