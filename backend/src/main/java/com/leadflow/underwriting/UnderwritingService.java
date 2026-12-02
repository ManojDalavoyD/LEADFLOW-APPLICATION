package com.leadflow.underwriting;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteDto;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Underwriting queue and append-only decision workflow for above-threshold quotes.
 */
@Service
public class UnderwritingService {

    private final QuoteRepository quoteRepository;
    private final UnderwritingReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final OwnershipService ownershipService;
    private final AuditService auditService;

    public UnderwritingService(
            QuoteRepository quoteRepository,
            UnderwritingReviewRepository reviewRepository,
            UserRepository userRepository,
            OwnershipService ownershipService,
            AuditService auditService) {
        this.quoteRepository = quoteRepository;
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.auditService = auditService;
    }

    /**
     * Lists all quotes currently awaiting underwriting review.
     */
    @Transactional(readOnly = true)
    public List<UnderwritingQueueItemDto> getQueue(LeadFlowUserDetails actor) {
        ownershipService.requireUnderwritingDecisionAccess(actor);
        List<Quote> pendingQuotes = quoteRepository.findWithDetailsByStatusOrderByCreatedAtAsc(
                QuoteStatus.PENDING_UNDERWRITING);
        return pendingQuotes.stream()
                .map(quote -> {
                    List<UnderwritingReviewDto> reviews = reviewRepository
                            .findWithUnderwriterByQuoteIdOrderByReviewedAtDesc(quote.getId())
                            .stream()
                            .map(UnderwritingReviewDto::from)
                            .toList();
                    String contactName = quote.getLead().getContact().getFullName();
                    String assignedAgentName = quote.getLead().getAssignedAgent() != null
                            ? quote.getLead().getAssignedAgent().getFullName()
                            : null;
                    var campaign = quote.getLead().getCampaign();
                    var campaignManager = campaign != null ? campaign.getCreatedBy() : null;
                    boolean exceedsThreshold = quote.getCalculatedPremium() != null
                            && quote.getThresholdSnapshot() != null
                            && quote.getCalculatedPremium().compareTo(quote.getThresholdSnapshot()) > 0;
                    return new UnderwritingQueueItemDto(
                            QuoteDto.from(quote),
                            contactName,
                            assignedAgentName,
                            campaign != null ? campaign.getId() : null,
                            campaign != null ? campaign.getCampaignCode() : null,
                            campaign != null ? campaign.getName() : null,
                            campaignManager != null ? campaignManager.getId() : null,
                            campaignManager != null ? campaignManager.getFullName() : null,
                            campaignManager != null ? campaignManager.getEmail() : null,
                            exceedsThreshold,
                            reviews);
                })
                .toList();
    }

    /**
     * Records an underwriter approval or rejection, permanently appending to {@code underwriting_reviews}.
     */
    @Transactional
    public UnderwritingReviewDto submitDecision(
            Long quoteId,
            UnderwritingDecisionRequest request,
            LeadFlowUserDetails actor) {
        ownershipService.requireUnderwritingDecisionAccess(actor);

        Quote quote = quoteRepository.findWithDetailsById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found: " + quoteId));

        if (quote.getStatus() != QuoteStatus.PENDING_UNDERWRITING) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTE_NOT_PENDING_UNDERWRITING",
                    "Only quotes in PENDING_UNDERWRITING status can be reviewed");
        }
        if (quote.getExpiresAt() != null && quote.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.CONFLICT, "QUOTE_EXPIRED",
                    "Cannot review an expired quote");
        }

        String trimmedReason = request.reason() != null ? request.reason().trim() : null;
        if (request.decision() == UnderwritingDecision.REJECTED
                && (trimmedReason == null || trimmedReason.isEmpty())) {
            throw new BusinessException("A decision reason is required when rejecting a quote");
        }

        User underwriter = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + actor.getId()));

        QuoteStatus previousStatus = quote.getStatus();
        QuoteStatus nextStatus = request.decision() == UnderwritingDecision.APPROVED
                ? QuoteStatus.APPROVED
                : QuoteStatus.REJECTED;
        quote.setStatus(nextStatus);
        quoteRepository.save(quote);

        UnderwritingReview review = new UnderwritingReview();
        review.setQuote(quote);
        review.setUnderwriter(underwriter);
        review.setDecision(request.decision());
        review.setDecisionReason(trimmedReason != null && !trimmedReason.isEmpty() ? trimmedReason : null);
        UnderwritingReview savedReview = reviewRepository.save(review);

        Map<String, Object> newValues = new LinkedHashMap<>();
        newValues.put("status", nextStatus.name());
        newValues.put("decision", request.decision().name());
        if (review.getDecisionReason() != null) {
            newValues.put("reason", review.getDecisionReason());
        }

        auditService.record(
                actor.getId(),
                "QUOTE",
                quote.getId(),
                request.decision() == UnderwritingDecision.APPROVED
                        ? "UNDERWRITING_APPROVED"
                        : "UNDERWRITING_REJECTED",
                Map.of("status", previousStatus.name()),
                newValues);

        return UnderwritingReviewDto.from(savedReview);
    }
}
