package com.leadflow.lead;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for {@link LeadActivity} timeline entries.
 */
public interface LeadActivityRepository extends JpaRepository<LeadActivity, Long> {

    List<LeadActivity> findByLeadIdOrderByCreatedAtAsc(Long leadId);

    @Query("""
            select a from LeadActivity a
            join fetch a.lead l
            join fetch l.contact c
            where l.assignedAgent.id = :agentId
            order by a.createdAt desc, a.id desc
            """)
    List<LeadActivity> findRecentByAssignedAgentId(@Param("agentId") Long agentId, Pageable pageable);
}
