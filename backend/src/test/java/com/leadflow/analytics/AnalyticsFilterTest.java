package com.leadflow.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AnalyticsFilterTest {

    @Test
    void usesUtcInclusiveStartAndExclusiveDayAfterEnd() {
        AnalyticsFilter filter = new AnalyticsFilter(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), null, null, null);

        assertThat(filter.startInclusive()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
        assertThat(filter.endExclusive()).isEqualTo(Instant.parse("2026-12-03T00:00:00Z"));
    }

    @Test
    void rejectsInvalidDateOrderAndNonPositiveIds() {
        assertThatThrownBy(() -> new AnalyticsFilter(
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), null, null, null))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new AnalyticsFilter(null, null, null, 0L, null))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> new AnalyticsFilter(null, null, null, null, -3L))
                .isInstanceOf(RuntimeException.class);
    }
}
