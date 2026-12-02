package com.leadflow.underwriting;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for append-only {@link UnderwritingReview} records.
 */
public interface UnderwritingReviewRepository extends JpaRepository<UnderwritingReview, Long> {

    @Query("""
            select r from UnderwritingReview r
            join fetch r.underwriter u
            where r.quote.id = :quoteId
            order by r.reviewedAt desc, r.id desc
            """)
    List<UnderwritingReview> findWithUnderwriterByQuoteIdOrderByReviewedAtDesc(@Param("quoteId") Long quoteId);

    @Query("""
            select r from UnderwritingReview r
            join fetch r.quote q
            join fetch q.lead l
            join fetch l.contact c
            join fetch q.product p
            join fetch r.underwriter u
            order by r.reviewedAt desc, r.id desc
            """)
    List<UnderwritingReview> findRecentWithDetails(Pageable pageable);

    long countByDecision(UnderwritingDecision decision);
}
