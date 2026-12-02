package com.leadflow.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for {@link PremiumRateRule} records.
 */
public interface PremiumRateRuleRepository extends JpaRepository<PremiumRateRule, Long> {

    @Query("""
            select r from PremiumRateRule r
            join fetch r.product p
            where p.id = :productId
              and r.active = true
              and r.ageMin <= :age and r.ageMax >= :age
              and r.coverageMin <= :coverage and r.coverageMax >= :coverage
              and r.effectiveFrom <= :asOfDate
              and (r.effectiveTo is null or r.effectiveTo >= :asOfDate)
            order by r.version desc, r.effectiveFrom desc, r.id desc
            """)
    List<PremiumRateRule> findMatchingActiveRules(
            @Param("productId") Long productId,
            @Param("age") int age,
            @Param("coverage") BigDecimal coverage,
            @Param("asOfDate") LocalDate asOfDate);

    @Query("""
            select r from PremiumRateRule r
            join fetch r.product p
            where p.id = :productId and r.active = true
            order by r.version desc, r.effectiveFrom desc, r.id desc
            """)
    List<PremiumRateRule> findActiveByProductId(@Param("productId") Long productId);

    @Query("""
            select r from PremiumRateRule r
            join fetch r.product p
            where r.active = true
            order by p.id asc, r.version desc, r.ageMin asc, r.id desc
            """)
    List<PremiumRateRule> findAllActive();

    Optional<PremiumRateRule> findTopByProductIdOrderByVersionDesc(Long productId);
}
