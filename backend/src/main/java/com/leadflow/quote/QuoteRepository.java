package com.leadflow.quote;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for {@link Quote} records.
 */
public interface QuoteRepository extends JpaRepository<Quote, Long> {

    @Query("""
            select q from Quote q
            join fetch q.lead l
            join fetch l.contact c
            left join fetch l.assignedAgent a
            left join fetch l.campaign camp
            left join fetch camp.createdBy campMgr
            join fetch q.product p
            join fetch q.createdBy cb
            where l.id = :leadId
            order by q.createdAt desc, q.id desc
            """)
    List<Quote> findWithDetailsByLeadIdOrderByCreatedAtDesc(@Param("leadId") Long leadId);

    @Query("""
            select q from Quote q
            join fetch q.lead l
            join fetch l.contact c
            left join fetch l.assignedAgent a
            left join fetch l.campaign camp
            left join fetch camp.createdBy campMgr
            join fetch q.product p
            join fetch q.createdBy cb
            where q.id = :id
            """)
    Optional<Quote> findWithDetailsById(@Param("id") Long id);

    @Query("""
            select q from Quote q
            join fetch q.lead l
            join fetch l.contact c
            left join fetch l.assignedAgent a
            left join fetch l.campaign camp
            left join fetch camp.createdBy campMgr
            join fetch q.product p
            join fetch q.createdBy cb
            where q.status = :status
            order by q.createdAt asc, q.id asc
            """)
    List<Quote> findWithDetailsByStatusOrderByCreatedAtAsc(@Param("status") QuoteStatus status);

    long countByLeadCampaignId(Long campaignId);

    long countByLeadAssignedAgentId(Long assignedAgentId);

    long countByStatus(QuoteStatus status);
}
