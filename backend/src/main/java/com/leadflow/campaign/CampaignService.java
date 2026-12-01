package com.leadflow.campaign;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages campaign creation, scoped queries, and editable-state updates.
 */
@Service
public class CampaignService {

    private static final SecureRandom CODE_RANDOM = new SecureRandom();

    private final CampaignRepository campaignRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OwnershipService ownershipService;
    private final AuditService auditService;

    public CampaignService(
            CampaignRepository campaignRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            OwnershipService ownershipService,
            AuditService auditService
    ) {
        this.campaignRepository = campaignRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<CampaignDto> listCampaigns(
            LeadFlowUserDetails actor,
            CampaignStatus status,
            ProductCode productCode,
            String search,
            int page,
            int size
    ) {
        Long ownerFilter = ownershipService.resolveCampaignOwnerFilter(actor).orElse(null);
        String trimmedSearch = search != null && !search.isBlank() ? search.trim() : null;
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
        Page<Campaign> results = campaignRepository.searchCampaigns(
                ownerFilter, status, productCode, trimmedSearch, pageable
        );
        return PageResponse.from(results.map(CampaignDto::from));
    }

    @Transactional(readOnly = true)
    public CampaignDto getCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        ownershipService.requireCampaignViewAccess(actor, campaign.getCreatedBy().getId());
        return CampaignDto.from(campaign);
    }

    @Transactional
    public CampaignDto createCampaign(LeadFlowUserDetails actor, CampaignRequest request) {
        validateDateRange(request);
        Product product = findActiveProduct(request.productCode());
        User creator = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Creator account not found"));

        Campaign campaign = new Campaign();
        campaign.setCampaignCode(generateUniqueCode(product.getProductCode()));
        campaign.setName(request.name().trim());
        campaign.setDescription(trimNullable(request.description()));
        campaign.setProduct(product);
        campaign.setBudget(request.budget());
        campaign.setStartDate(request.startDate());
        campaign.setEndDate(request.endDate());
        campaign.setStatus(CampaignStatus.DRAFT);
        campaign.setCreatedBy(creator);

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_CREATED", null, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto updateCampaign(LeadFlowUserDetails actor, Long id, CampaignRequest request) {
        validateDateRange(request);
        Campaign campaign = findCampaignOrThrow(id);
        ownershipService.requireCampaignEditAccess(actor, campaign.getCreatedBy().getId());

        if (!campaign.getStatus().isEditable()) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CAMPAIGN_NOT_EDITABLE",
                    "Campaigns in status " + campaign.getStatus() + " cannot be edited directly"
            );
        }

        Map<String, Object> oldValues = snapshot(campaign);
        Product product = findActiveProduct(request.productCode());

        campaign.setName(request.name().trim());
        campaign.setDescription(trimNullable(request.description()));
        campaign.setProduct(product);
        campaign.setBudget(request.budget());
        campaign.setStartDate(request.startDate());
        campaign.setEndDate(request.endDate());

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_UPDATED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto submitCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        ownershipService.requireCampaignEditAccess(actor, campaign.getCreatedBy().getId());
        assertTransitionAllowed(campaign.getStatus(), CampaignStatus.PENDING_APPROVAL);

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(CampaignStatus.PENDING_APPROVAL);
        campaign.setRejectionReason(null);

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_SUBMITTED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto approveCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        ownershipService.requireCampaignApprovalAccess(actor, campaign.getCreatedBy().getId());
        assertTransitionAllowed(campaign.getStatus(), CampaignStatus.APPROVED);

        User approver = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Approver account not found"));

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(CampaignStatus.APPROVED);
        campaign.setApprovedBy(approver);
        campaign.setApprovedAt(Instant.now());
        campaign.setRejectionReason(null);

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_APPROVED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto rejectCampaign(LeadFlowUserDetails actor, Long id, String reason) {
        return reviewWithFeedback(actor, id, reason, CampaignStatus.REJECTED, "CAMPAIGN_REJECTED");
    }

    @Transactional
    public CampaignDto requestChanges(LeadFlowUserDetails actor, Long id, String reason) {
        return reviewWithFeedback(actor, id, reason, CampaignStatus.REQUESTED_CHANGES, "CAMPAIGN_CHANGES_REQUESTED");
    }

    @Transactional
    public CampaignDto activateCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        requireOwnerOrMarketingManager(actor, campaign);
        assertTransitionAllowed(campaign.getStatus(), CampaignStatus.ACTIVE);

        if (LocalDate.now().isBefore(campaign.getStartDate())) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "CAMPAIGN_NOT_READY_TO_ACTIVATE",
                    "Campaign cannot be activated before its start date"
            );
        }

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setActivatedAt(Instant.now());

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_ACTIVATED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto completeCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        requireOwnerOrMarketingManager(actor, campaign);
        assertTransitionAllowed(campaign.getStatus(), CampaignStatus.COMPLETED);

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(CampaignStatus.COMPLETED);
        campaign.setCompletedAt(Instant.now());

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_COMPLETED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    @Transactional
    public CampaignDto cancelCampaign(LeadFlowUserDetails actor, Long id) {
        Campaign campaign = findCampaignOrThrow(id);
        requireOwnerOrMarketingManager(actor, campaign);
        assertTransitionAllowed(campaign.getStatus(), CampaignStatus.CANCELLED);

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(CampaignStatus.CANCELLED);

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), "CAMPAIGN_CANCELLED", oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    private CampaignDto reviewWithFeedback(
            LeadFlowUserDetails actor,
            Long id,
            String reason,
            CampaignStatus targetStatus,
            String auditAction
    ) {
        Campaign campaign = findCampaignOrThrow(id);
        ownershipService.requireCampaignApprovalAccess(actor, campaign.getCreatedBy().getId());
        assertTransitionAllowed(campaign.getStatus(), targetStatus);

        String trimmedReason = trimNullable(reason);
        if (trimmedReason == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "REASON_REQUIRED", "A non-empty reason is required");
        }

        Map<String, Object> oldValues = snapshot(campaign);
        campaign.setStatus(targetStatus);
        campaign.setRejectionReason(trimmedReason);

        Campaign saved = campaignRepository.save(campaign);
        auditService.record(actor.getId(), "CAMPAIGN", saved.getId(), auditAction, oldValues, snapshot(saved));
        return CampaignDto.from(saved);
    }

    private void requireOwnerOrMarketingManager(LeadFlowUserDetails actor, Campaign campaign) {
        if (actor.getRole() == com.leadflow.user.Role.MARKETING_MANAGER) {
            return;
        }
        ownershipService.requireCampaignEditAccess(actor, campaign.getCreatedBy().getId());
    }

    private void assertTransitionAllowed(CampaignStatus current, CampaignStatus target) {
        if (!current.canTransitionTo(target)) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_CAMPAIGN_TRANSITION",
                    "Cannot transition campaign from " + current + " to " + target
            );
        }
    }

    private Campaign findCampaignOrThrow(Long id) {
        return campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found"));
    }

    private Product findActiveProduct(ProductCode productCode) {
        Product product = productRepository.findByProductCode(productCode)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productCode));
        if (!product.isActive()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PRODUCT_INACTIVE", "Selected product is inactive");
        }
        return product;
    }

    private void validateDateRange(CampaignRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "End date must be after start date");
        }
    }

    private String generateUniqueCode(ProductCode productCode) {
        int year = Year.now().getValue();
        for (int attempt = 0; attempt < 20; attempt++) {
            int seq = 100 + CODE_RANDOM.nextInt(900);
            String candidate = String.format("LF-%s-%d-%03d", productCode.getCampaignPrefix(), year, seq);
            if (!campaignRepository.existsByCampaignCode(candidate)) {
                return candidate;
            }
        }
        return String.format("LF-%s-%d-%06d", productCode.getCampaignPrefix(), year, System.nanoTime() % 1_000_000L);
    }

    private String trimNullable(String value) {
        return value != null && !value.isBlank() ? value.trim() : null;
    }

    private Map<String, Object> snapshot(Campaign campaign) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("campaignCode", campaign.getCampaignCode());
        data.put("name", campaign.getName());
        data.put("productCode", campaign.getProduct().getProductCode().name());
        data.put("budget", campaign.getBudget());
        data.put("startDate", campaign.getStartDate().toString());
        data.put("endDate", campaign.getEndDate().toString());
        data.put("status", campaign.getStatus().name());
        data.put("rejectionReason", campaign.getRejectionReason());
        data.put("approvedById", campaign.getApprovedBy() != null ? campaign.getApprovedBy().getId() : null);
        data.put("approvedAt", campaign.getApprovedAt() != null ? campaign.getApprovedAt().toString() : null);
        data.put("activatedAt", campaign.getActivatedAt() != null ? campaign.getActivatedAt().toString() : null);
        data.put("completedAt", campaign.getCompletedAt() != null ? campaign.getCompletedAt().toString() : null);
        return data;
    }
}
