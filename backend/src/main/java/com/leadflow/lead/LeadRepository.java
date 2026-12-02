package com.leadflow.lead;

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
 * Persistence and role-scoped query access for {@link Lead} entities.
 */
public interface LeadRepository extends JpaRepository<Lead, Long> {

    Optional<Lead> findFirstByContactIdAndCampaignIdAndStatusNot(
            Long contactId,
            Long campaignId,
            LeadStatus excludedStatus
    );

    long countByContactIdAndCampaignId(Long contactId, Long campaignId);

    @EntityGraph(attributePaths = {"contact", "campaign", "campaign.createdBy", "product", "assignedAgent"})
    @Query("SELECT l FROM Lead l WHERE l.id = :id")
    Optional<Lead> findByIdWithDetails(@Param("id") Long id);

    @EntityGraph(attributePaths = {"contact", "campaign", "campaign.createdBy", "product", "assignedAgent"})
    @Query("""
            SELECT l FROM Lead l
            LEFT JOIN l.campaign c
            WHERE (:assignedAgentId IS NULL OR l.assignedAgent.id = :assignedAgentId)
              AND (:campaignOwnerId IS NULL OR c.createdBy.id = :campaignOwnerId)
              AND (:unassignedOnly = false OR l.assignedAgent IS NULL)
              AND (:status IS NULL OR l.status = :status)
              AND (:productCode IS NULL OR l.product.productCode = :productCode)
              AND (:campaignId IS NULL OR c.id = :campaignId)
              AND (:search IS NULL
                   OR LOWER(l.contact.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.contact.email) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.contact.phone) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR (c.campaignCode IS NOT NULL AND LOWER(c.campaignCode) LIKE LOWER(CONCAT('%', :search, '%'))))
            """)
    Page<Lead> searchLeads(
            @Param("assignedAgentId") Long assignedAgentId,
            @Param("campaignOwnerId") Long campaignOwnerId,
            @Param("unassignedOnly") boolean unassignedOnly,
            @Param("status") LeadStatus status,
            @Param("productCode") ProductCode productCode,
            @Param("campaignId") Long campaignId,
            @Param("search") String search,
            Pageable pageable
    );

    long countByAssignedAgentId(Long assignedAgentId);

    long countByAssignedAgentIdAndStatus(Long assignedAgentId, LeadStatus status);

    long countByCampaignId(Long campaignId);

    long countByCampaignCreatedByIdAndAssignedAgentId(Long ownerId, Long assignedAgentId);

    long countByCampaignCreatedByIdAndAssignedAgentIdAndStatus(
            Long ownerId,
            Long assignedAgentId,
            LeadStatus status);

    boolean existsByCampaignIdAndAssignedAgentId(Long campaignId, Long assignedAgentId);

    @EntityGraph(attributePaths = {"contact", "campaign", "campaign.createdBy", "product", "assignedAgent"})
    List<Lead> findAllWithDetailsByCampaignIdOrderByCreatedAtDesc(Long campaignId);

    @EntityGraph(attributePaths = {"contact", "campaign", "campaign.createdBy", "product", "assignedAgent"})
    List<Lead> findAllWithDetailsByAssignedAgentIdAndCampaignIsNotNullOrderByCreatedAtDesc(Long assignedAgentId);
}
