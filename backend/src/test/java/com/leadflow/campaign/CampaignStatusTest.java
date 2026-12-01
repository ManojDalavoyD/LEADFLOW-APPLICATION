package com.leadflow.campaign;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CampaignStatusTest {

    @Test
    void verifiesEveryAllowedAndDisallowedStateTransition() {
        Map<CampaignStatus, Set<CampaignStatus>> expected = new EnumMap<>(CampaignStatus.class);
        expected.put(CampaignStatus.DRAFT, EnumSet.of(CampaignStatus.PENDING_APPROVAL));
        expected.put(
                CampaignStatus.PENDING_APPROVAL,
                EnumSet.of(CampaignStatus.APPROVED, CampaignStatus.REJECTED, CampaignStatus.REQUESTED_CHANGES)
        );
        expected.put(CampaignStatus.REQUESTED_CHANGES, EnumSet.of(CampaignStatus.PENDING_APPROVAL));
        expected.put(CampaignStatus.APPROVED, EnumSet.of(CampaignStatus.ACTIVE, CampaignStatus.CANCELLED));
        expected.put(CampaignStatus.ACTIVE, EnumSet.of(CampaignStatus.COMPLETED, CampaignStatus.CANCELLED));
        expected.put(CampaignStatus.REJECTED, EnumSet.noneOf(CampaignStatus.class));
        expected.put(CampaignStatus.COMPLETED, EnumSet.noneOf(CampaignStatus.class));
        expected.put(CampaignStatus.CANCELLED, EnumSet.noneOf(CampaignStatus.class));

        for (CampaignStatus from : CampaignStatus.values()) {
            assertThat(from.canTransitionTo(null)).isFalse();
            Set<CampaignStatus> allowedForFrom = expected.get(from);
            assertThat(from.allowedNextStates()).containsExactlyInAnyOrderElementsOf(allowedForFrom);
            for (CampaignStatus to : CampaignStatus.values()) {
                assertThat(from.canTransitionTo(to))
                        .as("Transition %s -> %s", from, to)
                        .isEqualTo(allowedForFrom.contains(to));
            }
        }
    }
}
