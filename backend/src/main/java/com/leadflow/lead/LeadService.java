package com.leadflow.lead;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.product.ProductCode;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    private static final Set<String> ALLOWED_ACTIVITY_TYPES = Set.of(
            "CALL",
            "NOTE",
            "FOLLOW_UP",
            "EMAIL",
            "MEETING"
    );

    private final LeadRepository leadRepository;
    private final LeadActivityRepository leadActivityRepository;
    private final UserRepository userRepository;
    private final OwnershipService ownershipService;
    private final AuditService auditService;

    public LeadService(
            LeadRepository leadRepository,
            LeadActivityRepository leadActivityRepository,
            UserRepository userRepository,
            OwnershipService ownershipService,
            AuditService auditService
    ) {
        this.leadRepository = leadRepository;
        this.leadActivityRepository = leadActivityRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.auditService = auditService;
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

    @Transactional
    public LeadDetailDto updateLeadStatus(
            LeadFlowUserDetails actor,
            Long leadId,
            UpdateLeadStatusRequest request
    ) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        ownershipService.requireLeadWriteAccess(actor, assignedAgentId);

        LeadStatus currentStatus = lead.getStatus();
        LeadStatus targetStatus = request.status();
        if (currentStatus == LeadStatus.CONVERTED) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LEAD_TRANSITION",
                    "Converted leads cannot change status"
            );
        }
        if (targetStatus == LeadStatus.CONVERTED) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_LEAD_TRANSITION",
                    "Leads can only be converted through quote acceptance"
            );
        }

        String trimmedLostReason = request.lostReason() != null && !request.lostReason().isBlank()
                ? request.lostReason().trim()
                : null;
        if (targetStatus == LeadStatus.LOST && trimmedLostReason == null) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "LOST_REASON_REQUIRED",
                    "A reason is required when marking a lead as LOST"
            );
        }

        Map<String, Object> oldValues = new LinkedHashMap<>();
        oldValues.put("status", currentStatus.name());
        oldValues.put("lostReason", lead.getLostReason());

        lead.setStatus(targetStatus);
        lead.setLostReason(targetStatus == LeadStatus.LOST ? trimmedLostReason : null);
        Lead savedLead = leadRepository.save(lead);

        User actorRef = userRepository.getReferenceById(actor.getId());
        LeadActivity statusActivity = new LeadActivity();
        statusActivity.setLead(savedLead);
        statusActivity.setActivityType("STATUS_CHANGED");
        statusActivity.setDescription(targetStatus == LeadStatus.LOST
                ? "Status changed from " + currentStatus + " to LOST: " + trimmedLostReason
                : "Status changed from " + currentStatus + " to " + targetStatus);
        statusActivity.setCreatedBy(actorRef);
        leadActivityRepository.save(statusActivity);

        Map<String, Object> newValues = new LinkedHashMap<>();
        newValues.put("status", savedLead.getStatus().name());
        newValues.put("lostReason", savedLead.getLostReason());
        auditService.record(actor.getId(), "LEAD", savedLead.getId(), "LEAD_STATUS_UPDATED", oldValues, newValues);

        List<LeadActivity> activities = leadActivityRepository.findByLeadIdOrderByCreatedAtAsc(savedLead.getId());
        return LeadDetailDto.from(savedLead, activities);
    }

    @Transactional
    public LeadActivityDto addLeadActivity(
            LeadFlowUserDetails actor,
            Long leadId,
            CreateLeadActivityRequest request
    ) {
        Lead lead = leadRepository.findByIdWithDetails(leadId)
                .orElseThrow(() -> new ResourceNotFoundException("Lead not found"));

        Long assignedAgentId = lead.getAssignedAgent() != null ? lead.getAssignedAgent().getId() : null;
        ownershipService.requireLeadWriteAccess(actor, assignedAgentId);

        String normalizedType = request.activityType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_ACTIVITY_TYPES.contains(normalizedType)) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_ACTIVITY_TYPE",
                    "Activity type must be one of: CALL, NOTE, FOLLOW_UP, EMAIL, MEETING"
            );
        }

        User actorRef = userRepository.getReferenceById(actor.getId());
        LeadActivity activity = new LeadActivity();
        activity.setLead(lead);
        activity.setActivityType(normalizedType);
        activity.setDescription(request.description().trim());
        activity.setCreatedBy(actorRef);
        LeadActivity savedActivity = leadActivityRepository.save(activity);

        auditService.record(
                actor.getId(),
                "LEAD_ACTIVITY",
                savedActivity.getId(),
                "LEAD_ACTIVITY_ADDED",
                null,
                Map.of("leadId", lead.getId(), "activityType", normalizedType)
        );

        return LeadActivityDto.from(savedActivity);
    }
}
