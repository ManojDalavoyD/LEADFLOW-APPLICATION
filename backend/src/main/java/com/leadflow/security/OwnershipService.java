package com.leadflow.security;

import com.leadflow.common.BusinessException;
import com.leadflow.user.Role;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Centralized record-ownership and data-scope verification service.
 *
 * <p>Enforces the core LeadFlow ownership rules:
 * <ul>
 *   <li>Campaign ownership is determined strictly by {@code campaigns.created_by}.</li>
 *   <li>Lead ownership for Sales Agents is determined strictly by {@code leads.assigned_agent_id}.</li>
 *   <li>Campaign Manager access to leads and agent performance is derived strictly via
 *       {@code lead -> campaign -> campaign.created_by} (never {@code users.manager_id}).</li>
 * </ul>
 */
@Service("ownership")
public class OwnershipService {

    public void requireCampaignViewAccess(LeadFlowUserDetails actor, Long campaignCreatedById) {
        Role role = actor.getRole();
        if (role == Role.ADMIN || role == Role.MARKETING_MANAGER) {
            return;
        }
        if (role == Role.CAMPAIGN_MANAGER && Objects.equals(actor.getId(), campaignCreatedById)) {
            return;
        }
        throw forbidden("You do not have permission to view this campaign");
    }

    public void requireCampaignRelationshipViewAccess(
            LeadFlowUserDetails actor,
            Long campaignCreatedById,
            boolean assignedToCampaign
    ) {
        Role role = actor.getRole();
        if (role == Role.ADMIN || role == Role.MARKETING_MANAGER) {
            return;
        }
        if (role == Role.CAMPAIGN_MANAGER && Objects.equals(actor.getId(), campaignCreatedById)) {
            return;
        }
        if (role == Role.SALES_AGENT && assignedToCampaign) {
            return;
        }
        throw forbidden("You do not have permission to view relationships for this campaign");
    }

    public void requireCampaignEditAccess(LeadFlowUserDetails actor, Long campaignCreatedById) {
        if (actor.getRole() == Role.CAMPAIGN_MANAGER && Objects.equals(actor.getId(), campaignCreatedById)) {
            return;
        }
        throw forbidden("Only the owning Campaign Manager can modify this campaign");
    }

    public void requireCampaignApprovalAccess(LeadFlowUserDetails actor, Long campaignCreatedById) {
        if (actor.getRole() != Role.MARKETING_MANAGER) {
            throw forbidden("Only a Marketing Manager can review or approve campaigns");
        }
        if (Objects.equals(actor.getId(), campaignCreatedById)) {
            throw forbidden("A user cannot approve or reject their own campaign");
        }
    }

    public void requireLeadViewAccess(
            LeadFlowUserDetails actor,
            Long assignedAgentId,
            Long campaignCreatedById
    ) {
        Role role = actor.getRole();
        if (role == Role.ADMIN || role == Role.MARKETING_MANAGER) {
            return;
        }
        if (role == Role.SALES_AGENT && Objects.equals(actor.getId(), assignedAgentId)) {
            return;
        }
        if (role == Role.CAMPAIGN_MANAGER
                && campaignCreatedById != null
                && Objects.equals(actor.getId(), campaignCreatedById)) {
            return;
        }
        throw forbidden("You do not have permission to access this lead");
    }

    public void requireLeadWriteAccess(LeadFlowUserDetails actor, Long assignedAgentId) {
        if (actor.getRole() == Role.SALES_AGENT && Objects.equals(actor.getId(), assignedAgentId)) {
            return;
        }
        throw forbidden("Only the assigned Sales Agent can update this lead");
    }

    public void requireQuoteViewAccess(
            LeadFlowUserDetails actor,
            Long assignedAgentId,
            Long campaignCreatedById
    ) {
        if (actor.getRole() == Role.UNDERWRITER) {
            return;
        }
        requireLeadViewAccess(actor, assignedAgentId, campaignCreatedById);
    }

    public void requireUnderwritingDecisionAccess(LeadFlowUserDetails actor) {
        if (actor.getRole() != Role.UNDERWRITER) {
            throw forbidden("Only an Underwriter can submit underwriting decisions");
        }
    }

    /**
     * Returns the campaign-owner filter to apply when querying leads or agent performance metrics.
     *
     * @return {@code Optional.of(actor.getId())} for {@link Role#CAMPAIGN_MANAGER} (must filter by
     * {@code campaign.created_by}), or {@code Optional.empty()} for global/department viewers.
     */
    public Optional<Long> resolveCampaignOwnerFilter(LeadFlowUserDetails actor) {
        Role role = actor.getRole();
        if (role == Role.ADMIN || role == Role.MARKETING_MANAGER) {
            return Optional.empty();
        }
        if (role == Role.CAMPAIGN_MANAGER) {
            return Optional.of(actor.getId());
        }
        throw forbidden("You do not have access to campaign-level agent performance");
    }

    /**
     * Returns the assigned-agent filter to apply when querying leads for a Sales Agent.
     */
    public Optional<Long> resolveAssignedAgentFilter(LeadFlowUserDetails actor) {
        if (actor.getRole() == Role.SALES_AGENT) {
            return Optional.of(actor.getId());
        }
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.MARKETING_MANAGER) {
            return Optional.empty();
        }
        throw forbidden("Use campaign-owner scope or authorized role for lead listing");
    }

    private BusinessException forbidden(String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", message);
    }
}
