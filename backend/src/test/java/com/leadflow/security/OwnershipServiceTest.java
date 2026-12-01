package com.leadflow.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadflow.common.BusinessException;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class OwnershipServiceTest {

    private final OwnershipService ownershipService = new OwnershipService();

    private final LeadFlowUserDetails admin = principal(1L, Role.ADMIN);
    private final LeadFlowUserDetails marketingManager = principal(2L, Role.MARKETING_MANAGER);
    private final LeadFlowUserDetails cmA = principal(3L, Role.CAMPAIGN_MANAGER);
    private final LeadFlowUserDetails cmB = principal(4L, Role.CAMPAIGN_MANAGER);
    private final LeadFlowUserDetails agent1 = principal(5L, Role.SALES_AGENT);
    private final LeadFlowUserDetails agent2 = principal(6L, Role.SALES_AGENT);
    private final LeadFlowUserDetails underwriter = principal(7L, Role.UNDERWRITER);

    @Test
    void enforcesCampaignViewEditAndApprovalRules() {
        assertThatCode(() -> ownershipService.requireCampaignViewAccess(cmA, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireCampaignViewAccess(marketingManager, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireCampaignViewAccess(admin, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireCampaignEditAccess(cmA, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireCampaignApprovalAccess(marketingManager, 3L)).doesNotThrowAnyException();

        // Cross-Campaign Manager IDOR blocked
        assertForbidden(() -> ownershipService.requireCampaignViewAccess(cmB, 3L));
        assertForbidden(() -> ownershipService.requireCampaignEditAccess(cmB, 3L));

        // Sales Agent & Underwriter cannot view/edit campaigns
        assertForbidden(() -> ownershipService.requireCampaignViewAccess(agent1, 3L));
        assertForbidden(() -> ownershipService.requireCampaignViewAccess(underwriter, 3L));

        // Self-approval & unauthorized approval blocked
        assertForbidden(() -> ownershipService.requireCampaignApprovalAccess(cmA, 3L));
        assertForbidden(() -> ownershipService.requireCampaignApprovalAccess(marketingManager, 2L));
        assertForbidden(() -> ownershipService.requireCampaignApprovalAccess(admin, 3L));
    }

    @Test
    void enforcesLeadOwnershipAndCampaignOwnerScopeNotManagerId() {
        // Agent 1 handles lead from CM-A (campaignOwner=3) and lead from CM-B (campaignOwner=4)
        assertThatCode(() -> ownershipService.requireLeadViewAccess(agent1, 5L, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireLeadWriteAccess(agent1, 5L)).doesNotThrowAnyException();

        // Cross-agent access blocked
        assertForbidden(() -> ownershipService.requireLeadViewAccess(agent2, 5L, 3L));
        assertForbidden(() -> ownershipService.requireLeadWriteAccess(agent2, 5L));

        // CM-A sees only leads from CM-A's campaign, never CM-B's campaign even for same agent
        assertThatCode(() -> ownershipService.requireLeadViewAccess(cmA, 5L, 3L)).doesNotThrowAnyException();
        assertForbidden(() -> ownershipService.requireLeadViewAccess(cmA, 5L, 4L));
        assertForbidden(() -> ownershipService.requireLeadWriteAccess(cmA, 5L));

        // Underwriter cannot view or modify sales leads
        assertForbidden(() -> ownershipService.requireLeadViewAccess(underwriter, 5L, 3L));
        assertForbidden(() -> ownershipService.requireLeadWriteAccess(underwriter, 5L));

        // Scope filter helpers
        assertThat(ownershipService.resolveCampaignOwnerFilter(cmA)).isEqualTo(Optional.of(3L));
        assertThat(ownershipService.resolveCampaignOwnerFilter(marketingManager)).isEmpty();
        assertThat(ownershipService.resolveCampaignOwnerFilter(admin)).isEmpty();
        assertForbidden(() -> ownershipService.resolveCampaignOwnerFilter(agent1));

        assertThat(ownershipService.resolveAssignedAgentFilter(agent1)).isEqualTo(Optional.of(5L));
        assertThat(ownershipService.resolveAssignedAgentFilter(admin)).isEmpty();
        assertForbidden(() -> ownershipService.resolveAssignedAgentFilter(underwriter));
    }

    @Test
    void enforcesQuoteViewAndUnderwritingDecisionAccess() {
        assertThatCode(() -> ownershipService.requireQuoteViewAccess(underwriter, 5L, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireQuoteViewAccess(agent1, 5L, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireQuoteViewAccess(cmA, 5L, 3L)).doesNotThrowAnyException();
        assertThatCode(() -> ownershipService.requireUnderwritingDecisionAccess(underwriter)).doesNotThrowAnyException();

        assertForbidden(() -> ownershipService.requireQuoteViewAccess(agent2, 5L, 3L));
        assertForbidden(() -> ownershipService.requireQuoteViewAccess(cmB, 5L, 3L));
        assertForbidden(() -> ownershipService.requireUnderwritingDecisionAccess(agent1));
        assertForbidden(() -> ownershipService.requireUnderwritingDecisionAccess(marketingManager));
    }

    private void assertForbidden(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    private LeadFlowUserDetails principal(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setFullName(role.name() + "-" + id);
        user.setEmail(role.name().toLowerCase() + id + "@leadflow.test");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setActive(true);
        return new LeadFlowUserDetails(user);
    }
}
