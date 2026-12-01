package com.leadflow.lead;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link LeadActivity} timeline entries.
 */
public interface LeadActivityRepository extends JpaRepository<LeadActivity, Long> {

    List<LeadActivity> findByLeadIdOrderByCreatedAtAsc(Long leadId);
}
