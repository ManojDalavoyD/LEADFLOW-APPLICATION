package com.leadflow.campaign;

import com.leadflow.product.ProductCode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence and role-scoped query support for {@link Campaign} records.
 */
public interface CampaignRepository extends JpaRepository<Campaign, Long> {

    boolean existsByCampaignCode(String campaignCode);

    long countByStatus(CampaignStatus status);

    @EntityGraph(attributePaths = {"product"})
    List<Campaign> findByCreatedByIdOrderByCreatedAtDesc(Long createdById);

    @EntityGraph(attributePaths = {"product"})
    List<Campaign> findByStatusOrderByCreatedAtDesc(CampaignStatus status);

    @EntityGraph(attributePaths = {"product"})
    Optional<Campaign> findByCampaignCodeIgnoreCase(String campaignCode);

    @EntityGraph(attributePaths = {"product", "createdBy", "approvedBy"})
    @Query("""
            SELECT c FROM Campaign c
            WHERE (:ownerId IS NULL OR c.createdBy.id = :ownerId)
              AND (:status IS NULL OR c.status = :status)
              AND (:productCode IS NULL OR c.product.productCode = :productCode)
              AND (:search IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.campaignCode) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Campaign> searchCampaigns(
            @Param("ownerId") Long ownerId,
            @Param("status") CampaignStatus status,
            @Param("productCode") ProductCode productCode,
            @Param("search") String search,
            Pageable pageable
    );
}
