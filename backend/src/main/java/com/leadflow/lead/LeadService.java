package com.leadflow.lead;

import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role-scoped lead query and detail service enforcing strict ownership boundaries.
 */
@Service
public class LeadService {

    private final LeadRepository leadRepository;
    private final LeadActivityRepository leadActivityRepository;
    private final OwnershipService ownershipService;

    public LeadService(
            LeadRepository leadRepository,
            LeadActivityRepository leadActivityRepository,
            OwnershipService ownershipService
    ) {
        this.leadRepository = leadRepository;
        this.leadActivityRepository = leadActivityRepository;
        this.ownershipService = ownershipService;
    }

    @Transactional(readOnly = true)
    public PageResponse<LeadDto> listLeads(
            LeadFlowUserDetails actor,
            LeadStatus status,
            ProductCode productCode,
            Long campaignId,
            boolean unassignedOnly,
            String search,
            int page,
            int size
    ) {
        Long assignedAgentId = null;
        Long campaignOwnerId = null;
        Role role = actor.getRole();

        if (role == Role.SALES_AGENT) {
            assignedAgentId = actor.getId();
        } else if (role == Role.CAMPAIGN_MANAGER) {
            campaignOwnerId = actor.getId();
        } else if (role != Role.ADMIN && role != Role.MARKETING_MANAGER) {
            throw new BusinessException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN",
                    "You do not have permission to access leads"
            );
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        String trimmedSearch = search != null && !search.isBlank() ? search.trim() : null;
        Page<Lead> results = leadRepository.searchLeads(
                assignedAgentId,
                campaignOwnerId,
                unassignedOnly,
                status,
                productCode,
                campaignId,
                trimmedSearch,
                pageable
        );
        return PageResponse.from(results.map(LeadDto::from));
    }

    @Transactional(readOnly = true)
    public LeadDetailDto getLead(LeadFlowUserDetails actor, Long leadId) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        Long campaignCreatedById = lead.getCampaign() != null && lead.getCampaign().getCreatedBy() != null
                ? lead.getCampaign().getCreatedBy().getId()
                : null;
        ownershipService.requireLeadViewAccess(actor, assignedAgentId, campaignCreatedById);

        List<LeadActivity> activities = leadActivityRepository.findByLeadIdOrderByCreatedAtAsc(lead.getId());
        return LeadDetailDto.from(lead, activities);
    }
}
