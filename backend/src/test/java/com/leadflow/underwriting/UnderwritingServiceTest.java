package com.leadflow.underwriting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.quote.Quote;
import com.leadflow.quote.QuoteRepository;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UnderwritingServiceTest {

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private UnderwritingReviewRepository reviewRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private OwnershipService ownershipService;

    @Mock
    private AuditService auditService;

    private UnderwritingService service;

    @BeforeEach
    void setUp() {
        service = new UnderwritingService(
                quoteRepository,
                reviewRepository,
                userRepository,
                ownershipService,
                auditService);
    }

    @Test
    void submitDecisionApprovesPendingQuoteAppendsReviewAndAudits() {
        User uw = underwriter(20L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(uw);
        Quote quote = pendingQuote(11L);

        when(quoteRepository.findWithDetailsById(11L)).thenReturn(Optional.of(quote));
        when(userRepository.findById(20L)).thenReturn(Optional.of(uw));
        when(reviewRepository.save(any(UnderwritingReview.class))).thenAnswer(inv -> {
            UnderwritingReview r = inv.getArgument(0);
            r.setId(5L);
            r.setReviewedAt(Instant.now());
            return r;
        });

        UnderwritingReviewDto result = service.submitDecision(
                11L, new UnderwritingDecisionRequest(UnderwritingDecision.APPROVED, "Risk acceptable"), actor);

        assertThat(result.id()).isEqualTo(5L);
        assertThat(result.decision()).isEqualTo(UnderwritingDecision.APPROVED);
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.APPROVED);
        verify(quoteRepository).save(quote);
        verify(reviewRepository).save(any(UnderwritingReview.class));
        verify(auditService).record(
                eq(20L), eq("QUOTE"), eq(11L), eq("UNDERWRITING_APPROVED"), any(), any());
    }

    @Test
    void submitDecisionRequiresReasonWhenRejecting() {
        User uw = underwriter(20L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(uw);
        Quote quote = pendingQuote(12L);

        when(quoteRepository.findWithDetailsById(12L)).thenReturn(Optional.of(quote));

        assertThatThrownBy(() -> service.submitDecision(
                12L, new UnderwritingDecisionRequest(UnderwritingDecision.REJECTED, "   "), actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("reason is required");
    }

    @Test
    void submitDecisionRejectsNonPendingQuote() {
        User uw = underwriter(20L);
        LeadFlowUserDetails actor = new LeadFlowUserDetails(uw);
        Quote quote = pendingQuote(13L);
        quote.setStatus(QuoteStatus.APPROVED);

        when(quoteRepository.findWithDetailsById(13L)).thenReturn(Optional.of(quote));

        assertThatThrownBy(() -> service.submitDecision(
                13L, new UnderwritingDecisionRequest(UnderwritingDecision.APPROVED, null), actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("PENDING_UNDERWRITING");
    }

    private User underwriter(Long id) {
        User u = new User();
        u.setId(id);
        u.setFullName("Underwriter One");
        u.setEmail("uw@leadflow.test");
        u.setRole(Role.UNDERWRITER);
        u.setActive(true);
        return u;
    }

    private Quote pendingQuote(Long id) {
        Quote q = new Quote();
        q.setId(id);
        q.setQuoteNumber("LFQ-L-20261202-UW" + id);
        q.setStatus(QuoteStatus.PENDING_UNDERWRITING);
        q.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        return q;
    }
}
