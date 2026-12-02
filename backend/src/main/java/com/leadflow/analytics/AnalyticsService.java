package com.leadflow.analytics;

import com.leadflow.analytics.RoleAnalyticsDto.BreakdownPointDto;
import com.leadflow.analytics.RoleAnalyticsDto.ChartPointDto;
import com.leadflow.analytics.RoleAnalyticsDto.FilterOption;
import com.leadflow.analytics.RoleAnalyticsDto.FilterOptions;
import com.leadflow.analytics.RoleAnalyticsDto.MetricCardDto;
import com.leadflow.analytics.RoleAnalyticsDto.TimelinePointDto;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.email.EmailMessageStatus;
import com.leadflow.lead.LeadStatus;
import com.leadflow.product.ProductCode;
import com.leadflow.quote.QuoteStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.underwriting.UnderwritingDecision;
import com.leadflow.user.Role;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes role-scoped analytics from persisted database records using explicit
 * numerators, denominators, zero-denominator guards, and date-range boundaries.
 */
@Service
public class AnalyticsService {

    private final EntityManager entityManager;
    private final CampaignRepository campaignRepository;
    private final OwnershipService ownershipService;

    public AnalyticsService(
            EntityManager entityManager,
            CampaignRepository campaignRepository,
            OwnershipService ownershipService
    ) {
        this.entityManager = entityManager;
        this.campaignRepository = campaignRepository;
        this.ownershipService = ownershipService;
    }

    @Transactional(readOnly = true)
    public RoleAnalyticsDto getAdminAnalytics(LeadFlowUserDetails actor, AnalyticsFilter filter) {
        return buildCampaignFunnelAnalytics(
                "ADMIN",
                "Platform-wide campaign, email, lead, quote, underwriting, and conversion analytics.",
                null,
                filter
        );
    }

    @Transactional(readOnly = true)
    public RoleAnalyticsDto getMarketingManagerAnalytics(LeadFlowUserDetails actor, AnalyticsFilter filter) {
        return buildCampaignFunnelAnalytics(
                "MARKETING_MANAGER",
                "Department-wide campaign performance, email delivery, lead assignment, and conversion analytics.",
                null,
                filter
        );
    }

    @Transactional(readOnly = true)
    public RoleAnalyticsDto getCampaignManagerAnalytics(LeadFlowUserDetails actor, AnalyticsFilter filter) {
        if (filter.campaignId() != null) {
            Campaign campaign = campaignRepository.findById(filter.campaignId())
                    .orElseThrow(() -> new ResourceNotFoundException("Campaign not found: " + filter.campaignId()));
            ownershipService.requireCampaignViewAccess(actor, campaign.getCreatedBy().getId());
        }
        return buildCampaignFunnelAnalytics(
                "CAMPAIGN_MANAGER",
                "Analytics scoped strictly to campaigns you created and their downstream leads, quotes, and conversions.",
                actor.getId(),
                filter
        );
    }

    @Transactional(readOnly = true)
    public RoleAnalyticsDto getSalesAgentAnalytics(LeadFlowUserDetails actor, AnalyticsFilter filter) {
        Long agentId = actor.getId();
        List<FilterOption> assignedCampaigns = entityManager.createQuery("""
                select distinct c.id, c.campaignCode, c.name
                from Lead l join l.campaign c
                where l.assignedAgent.id = :agentId
                order by c.name asc
                """, Object[].class)
                .setParameter("agentId", agentId)
                .getResultList()
                .stream()
                .map(row -> new FilterOption((Long) row[0], row[1] + " — " + row[2]))
                .toList();

        long leadsTotal = countLeads(null, agentId, filter);
        long leadsNew = countLeadsByStatus(null, agentId, LeadStatus.NEW, filter);
        long leadsContacted = countLeadsByStatus(null, agentId, LeadStatus.CONTACTED, filter);
        long leadsQuoted = countLeadsByStatus(null, agentId, LeadStatus.QUOTED, filter);
        long leadsConverted = countLeadsByStatus(null, agentId, LeadStatus.CONVERTED, filter);
        long leadsLost = countLeadsByStatus(null, agentId, LeadStatus.LOST, filter);
        long engagedLeads = leadsContacted + leadsQuoted + leadsConverted;

        long quotesTotal = countQuotesForLeadCohort(null, agentId, filter);
        long leadsWithQuotes = countLeadsWithQuotes(null, agentId, filter);
        long uwApproved = countUnderwritingReviews(null, agentId, null, UnderwritingDecision.APPROVED, filter);
        long uwRejected = countUnderwritingReviews(null, agentId, null, UnderwritingDecision.REJECTED, filter);
        long uwTotal = uwApproved + uwRejected;
        long conversions = countConversions(null, agentId, filter);

        List<MetricCardDto> kpis = List.of(
                countCard("assigned_leads", "Assigned Leads", leadsTotal, "Count of leads assigned to you in range"),
                rateCard("engagement_rate", "Pipeline Engagement Rate", engagedLeads, leadsTotal,
                        "(CONTACTED + QUOTED + CONVERTED) / Assigned Leads"),
                rateCard("quote_rate", "Lead Quote Rate", leadsWithQuotes, leadsTotal,
                        "Assigned Leads with at least one quote / Assigned Leads"),
                rateCard("uw_approval_rate", "Underwriting Approval Rate", uwApproved, uwTotal,
                        "Underwriting Approved / (Approved + Rejected)"),
                rateCard("conversion_rate", "Lead Conversion Rate", conversions, leadsTotal,
                        "Converted Customers / Assigned Leads")
        );

        List<ChartPointDto> funnel = List.of(
                new ChartPointDto("Assigned Leads", leadsTotal, "Leads routed to you"),
                new ChartPointDto("Engaged Pipeline", engagedLeads, "Contacted, Quoted, or Converted"),
                new ChartPointDto("Quotes Generated", quotesTotal, "Pricing quotes created"),
                new ChartPointDto("UW Approved", uwApproved, "Quotes approved by Underwriter"),
                new ChartPointDto("Converted Customers", conversions, "Finalized policy conversions")
        );

        List<ChartPointDto> statusDist = List.of(
                new ChartPointDto("NEW", leadsNew, "Awaiting first contact"),
                new ChartPointDto("CONTACTED", leadsContacted, "Active outreach"),
                new ChartPointDto("QUOTED", leadsQuoted, "Quote generated"),
                new ChartPointDto("CONVERTED", leadsConverted, "Converted to customer"),
                new ChartPointDto("LOST", leadsLost, "Closed lost")
        );

        List<BreakdownPointDto> productBreakdown = buildLeadProductBreakdown(null, agentId, filter);
        List<TimelinePointDto> timeline = buildLeadAndConversionTimeline(null, agentId, filter);

        return new RoleAnalyticsDto(
                "SALES_AGENT",
                "Analytics scoped strictly to leads assigned to you and their resulting quotes and conversions.",
                filter.fromDate(),
                filter.toDate(),
                new FilterOptions(assignedCampaigns, List.of(), productNames()),
                kpis,
                funnel,
                statusDist,
                productBreakdown,
                timeline,
                "Leads Assigned",
                "Conversions"
        );
    }

    @Transactional(readOnly = true)
    public RoleAnalyticsDto getUnderwriterAnalytics(LeadFlowUserDetails actor, AnalyticsFilter filter) {
        Long underwriterId = actor.getId();
        List<FilterOption> uwCampaigns = entityManager.createQuery("""
                select distinct c.id, c.campaignCode, c.name
                from Quote q join q.lead l join l.campaign c
                where q.status = com.leadflow.quote.QuoteStatus.PENDING_UNDERWRITING
                   or exists (select 1 from UnderwritingReview r where r.quote.id = q.id and r.underwriter.id = :uwId)
                order by c.name asc
                """, Object[].class)
                .setParameter("uwId", underwriterId)
                .getResultList()
                .stream()
                .map(row -> new FilterOption((Long) row[0], row[1] + " — " + row[2]))
                .toList();

        long pendingQueue = countQuotes(null, null, QuoteStatus.PENDING_UNDERWRITING, filter);
        long myApproved = countUnderwritingReviews(null, null, underwriterId, UnderwritingDecision.APPROVED, filter);
        long myRejected = countUnderwritingReviews(null, null, underwriterId, UnderwritingDecision.REJECTED, filter);
        long myTotal = myApproved + myRejected;
        long aboveThresholdReviewed = countAboveThresholdReviews(underwriterId, filter);

        List<MetricCardDto> kpis = List.of(
                countCard("pending_queue", "Pending Underwriting Queue", pendingQueue,
                        "Quotes currently awaiting underwriting decision"),
                countCard("my_reviews", "My Completed Reviews", myTotal,
                        "Total underwriting decisions recorded by you"),
                rateCard("approval_rate", "Underwriting Approval Rate", myApproved, myTotal,
                        "Your Approved Decisions / Your Total Decisions"),
                rateCard("rejection_rate", "Underwriting Rejection Rate", myRejected, myTotal,
                        "Your Rejected Decisions / Your Total Decisions"),
                rateCard("above_threshold_share", "Above-Threshold Share", aboveThresholdReviewed, myTotal,
                        "Reviewed Quotes Exceeding Threshold / Your Total Decisions")
        );

        List<ChartPointDto> funnel = List.of(
                new ChartPointDto("Pending Queue", pendingQueue, "Currently awaiting review"),
                new ChartPointDto("My Total Reviews", myTotal, "Decisions recorded by you"),
                new ChartPointDto("Approved", myApproved, "Approved for conversion"),
                new ChartPointDto("Rejected", myRejected, "Rejected with mandatory reason")
        );

        List<ChartPointDto> statusDist = List.of(
                new ChartPointDto("PENDING_UNDERWRITING", pendingQueue, "Open queue items"),
                new ChartPointDto("APPROVED", myApproved, "Approved by you"),
                new ChartPointDto("REJECTED", myRejected, "Rejected by you")
        );

        List<BreakdownPointDto> productBreakdown = buildUnderwritingProductBreakdown(underwriterId, filter);
        List<TimelinePointDto> timeline = buildUnderwritingTimeline(underwriterId, filter);

        return new RoleAnalyticsDto(
                "UNDERWRITER",
                "Underwriting queue volume and your recorded approval/rejection outcomes.",
                filter.fromDate(),
                filter.toDate(),
                new FilterOptions(uwCampaigns, List.of(), productNames()),
                kpis,
                funnel,
                statusDist,
                productBreakdown,
                timeline,
                "Approved Reviews",
                "Rejected Reviews"
        );
    }

    private RoleAnalyticsDto buildCampaignFunnelAnalytics(
            String role,
            String scopeDescription,
            Long campaignOwnerId,
            AnalyticsFilter filter
    ) {
        List<FilterOption> campaigns = loadCampaignFilterOptions(campaignOwnerId);
        List<FilterOption> agents = loadAgentFilterOptions(campaignOwnerId);

        long recipients = countRecipients(campaignOwnerId, filter);
        long emailsAcceptedByProvider = countProviderAcceptedSends(campaignOwnerId, filter);
        long emailsDelivered = countEmailsByStatus(campaignOwnerId, EmailMessageStatus.DELIVERED, filter);
        long emailsFailed = countEmailsByStatus(campaignOwnerId, EmailMessageStatus.FAILED, filter);
        long totalEmailAttempts = emailsAcceptedByProvider + emailsFailed;

        long responses = countResponses(campaignOwnerId, filter);
        long leadsCreated = countLeads(campaignOwnerId, filter.assignedAgentId(), filter);
        long leadsAssigned = countAssignedLeads(campaignOwnerId, filter.assignedAgentId(), filter);
        long quotesGenerated = countQuotesForLeadCohort(campaignOwnerId, filter.assignedAgentId(), filter);
        long uwApproved = countUnderwritingReviews(campaignOwnerId, filter.assignedAgentId(), null,
                UnderwritingDecision.APPROVED, filter);
        long uwRejected = countUnderwritingReviews(campaignOwnerId, filter.assignedAgentId(), null,
                UnderwritingDecision.REJECTED, filter);
        long uwTotal = uwApproved + uwRejected;
        long conversions = countConversionsForLeadCohort(campaignOwnerId, filter.assignedAgentId(), filter);

        List<MetricCardDto> kpis = List.of(
                rateCard("provider_acceptance_rate", "Provider Send Acceptance", emailsAcceptedByProvider,
                        totalEmailAttempts, "(SENT + DELIVERED + BOUNCED) / Total Email Attempts"),
                rateCard("confirmed_delivery_rate", "Confirmed Delivery Rate", emailsDelivered,
                        emailsAcceptedByProvider, "DELIVERED (webhook-confirmed) / Provider-Accepted Sends"),
                rateCard("response_rate", "Customer Response Rate", responses, recipients,
                        "Responding recipients from this recipient cohort / Recipients added in the selected period"),
                rateCard("assignment_rate", "Lead Assignment Rate", leadsAssigned, leadsCreated,
                        "Assigned Leads / Leads Created"),
                rateCard("uw_approval_rate", "Underwriting Approval Rate", uwApproved, uwTotal,
                        "Underwriting Approved / (Approved + Rejected)"),
                rateCard("conversion_rate", "Lead Conversion Rate", conversions, leadsCreated,
                        "Leads created in the selected period that have converted / Leads created in the selected period")
        );

        List<ChartPointDto> funnel = List.of(
                new ChartPointDto("Recipients", recipients, "Imported eligible contacts"),
                new ChartPointDto("Accepted by Provider", emailsAcceptedByProvider,
                        "Send attempts accepted by SMTP/SES; this is not delivery confirmation"),
                new ChartPointDto("Confirmed Delivered", emailsDelivered, "Confirmed via delivery webhook"),
                new ChartPointDto("Customer Responses", responses, "Public form submissions"),
                new ChartPointDto("Leads Created", leadsCreated, "Leads generated from responses"),
                new ChartPointDto("Leads Assigned", leadsAssigned, "Routed to Sales Agents"),
                new ChartPointDto("Quotes Generated", quotesGenerated, "Quotes linked to leads created in the selected period"),
                new ChartPointDto("Conversions", conversions, "Converted customers")
        );

        long leadsNew = countLeadsByStatus(campaignOwnerId, filter.assignedAgentId(), LeadStatus.NEW, filter);
        long leadsContacted = countLeadsByStatus(campaignOwnerId, filter.assignedAgentId(), LeadStatus.CONTACTED, filter);
        long leadsQuoted = countLeadsByStatus(campaignOwnerId, filter.assignedAgentId(), LeadStatus.QUOTED, filter);
        long leadsConverted = countLeadsByStatus(campaignOwnerId, filter.assignedAgentId(), LeadStatus.CONVERTED, filter);
        long leadsLost = countLeadsByStatus(campaignOwnerId, filter.assignedAgentId(), LeadStatus.LOST, filter);

        List<ChartPointDto> statusDist = List.of(
                new ChartPointDto("NEW", leadsNew, "New leads"),
                new ChartPointDto("CONTACTED", leadsContacted, "Contacted"),
                new ChartPointDto("QUOTED", leadsQuoted, "Quoted"),
                new ChartPointDto("CONVERTED", leadsConverted, "Converted"),
                new ChartPointDto("LOST", leadsLost, "Lost")
        );

        List<BreakdownPointDto> productBreakdown = buildLeadProductBreakdown(
                campaignOwnerId, filter.assignedAgentId(), filter);
        List<TimelinePointDto> timeline = buildLeadAndConversionTimeline(
                campaignOwnerId, filter.assignedAgentId(), filter);

        return new RoleAnalyticsDto(
                role,
                scopeDescription,
                filter.fromDate(),
                filter.toDate(),
                new FilterOptions(campaigns, agents, productNames()),
                kpis,
                funnel,
                statusDist,
                productBreakdown,
                timeline,
                "Leads Created",
                "Conversions"
        );
    }

    private List<FilterOption> loadCampaignFilterOptions(Long campaignOwnerId) {
        String jpql = """
                select c.id, c.campaignCode, c.name
                from Campaign c
                where (:ownerId is null or c.createdBy.id = :ownerId)
                order by c.createdAt desc
                """;
        return entityManager.createQuery(jpql, Object[].class)
                .setParameter("ownerId", campaignOwnerId)
                .getResultList()
                .stream()
                .map(row -> new FilterOption((Long) row[0], row[1] + " — " + row[2]))
                .toList();
    }

    private List<FilterOption> loadAgentFilterOptions(Long campaignOwnerId) {
        String jpql = campaignOwnerId == null
                ? """
                    select u.id, u.fullName from User u
                    where u.role = :role and u.active = true
                    order by u.fullName asc
                    """
                : """
                    select distinct u.id, u.fullName from Lead l
                    join l.assignedAgent u
                    join l.campaign c
                    where c.createdBy.id = :ownerId and u.active = true
                    order by u.fullName asc
                    """;
        var query = entityManager.createQuery(jpql, Object[].class);
        if (campaignOwnerId == null) {
            query.setParameter("role", Role.SALES_AGENT);
        } else {
            query.setParameter("ownerId", campaignOwnerId);
        }
        return query.getResultList().stream()
                .map(row -> new FilterOption((Long) row[0], (String) row[1]))
                .toList();
    }

    private long countRecipients(Long campaignOwnerId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(r) from CampaignRecipient r
                join r.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendCampaignFilters(jpql, params, "c", campaignOwnerId, filter);
        appendDateRange(jpql, params, "r.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countEmailsByStatus(Long campaignOwnerId, EmailMessageStatus status, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(e) from EmailMessage e
                join e.recipient r
                join r.campaign c
                where e.status = :status
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("status", status);
        appendCampaignFilters(jpql, params, "c", campaignOwnerId, filter);
        String eventTimestamp = switch (status) {
            case FAILED -> "e.createdAt";
            default -> "e.sentAt";
        };
        appendDateRange(jpql, params, eventTimestamp, filter);
        return executeCount(jpql.toString(), params);
    }

    private long countProviderAcceptedSends(Long campaignOwnerId, AnalyticsFilter filter) {
        String jpql = """
                select count(e) from EmailMessage e
                join e.recipient r
                join r.campaign c
                where e.status in (:acceptedStatuses)
                """;
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("acceptedStatuses", List.of(
                EmailMessageStatus.SENT,
                EmailMessageStatus.DELIVERED,
                EmailMessageStatus.BOUNCED
        ));
        StringBuilder filteredQuery = new StringBuilder(jpql);
        appendCampaignFilters(filteredQuery, params, "c", campaignOwnerId, filter);
        appendDateRange(filteredQuery, params, "e.sentAt", filter);
        return executeCount(filteredQuery.toString(), params);
    }

    private long countResponses(Long campaignOwnerId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(resp) from CampaignResponse resp
                join resp.campaign c
                join resp.recipient r
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendCampaignFilters(jpql, params, "c", campaignOwnerId, filter);
        appendDateRange(jpql, params, "r.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countLeads(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        return countLeadsInternal(campaignOwnerId, agentId, null, false, filter);
    }

    private long countAssignedLeads(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        return countLeadsInternal(campaignOwnerId, agentId, null, true, filter);
    }

    private long countLeadsByStatus(Long campaignOwnerId, Long agentId, LeadStatus status, AnalyticsFilter filter) {
        return countLeadsInternal(campaignOwnerId, agentId, status, false, filter);
    }

    private long countLeadsInternal(
            Long campaignOwnerId,
            Long agentId,
            LeadStatus status,
            boolean assignedOnly,
            AnalyticsFilter filter
    ) {
        StringBuilder jpql = new StringBuilder("""
                select count(l) from Lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        if (status != null) {
            jpql.append(" and l.status = :leadStatus");
            params.put("leadStatus", status);
        }
        if (assignedOnly) {
            jpql.append(" and l.assignedAgent is not null");
        }
        appendDateRange(jpql, params, "l.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countQuotes(Long campaignOwnerId, Long agentId, QuoteStatus status, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(q) from Quote q
                join q.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        if (status != null) {
            jpql.append(" and q.status = :quoteStatus");
            params.put("quoteStatus", status);
        }
        appendDateRange(jpql, params, "q.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countQuotesForLeadCohort(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(q) from Quote q
                join q.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(jpql, params, "l.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countLeadsWithQuotes(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(distinct l.id) from Quote q
                join q.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(jpql, params, "l.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countUnderwritingReviews(
            Long campaignOwnerId,
            Long agentId,
            Long underwriterId,
            UnderwritingDecision decision,
            AnalyticsFilter filter
    ) {
        StringBuilder jpql = new StringBuilder("""
                select count(r) from UnderwritingReview r
                join r.quote q
                join q.lead l
                left join l.campaign c
                where r.decision = :decision
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("decision", decision);
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        if (underwriterId != null) {
            jpql.append(" and r.underwriter.id = :uwId");
            params.put("uwId", underwriterId);
        }
        appendDateRange(jpql, params, "r.reviewedAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countAboveThresholdReviews(Long underwriterId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(r) from UnderwritingReview r
                join r.quote q
                join q.lead l
                left join l.campaign c
                where r.underwriter.id = :uwId
                  and q.calculatedPremium > q.thresholdSnapshot
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("uwId", underwriterId);
        appendLeadScopeFilters(jpql, params, "l", "c", null, null, filter);
        appendDateRange(jpql, params, "r.reviewedAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countConversions(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(conv) from Conversion conv
                join conv.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(jpql, params, "l.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private long countConversionsForLeadCohort(Long campaignOwnerId, Long agentId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select count(distinct l.id) from Conversion conv
                join conv.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(jpql, params, "l.createdAt", filter);
        return executeCount(jpql.toString(), params);
    }

    private List<BreakdownPointDto> buildLeadProductBreakdown(
            Long campaignOwnerId,
            Long agentId,
            AnalyticsFilter filter
    ) {
        StringBuilder jpql = new StringBuilder("""
                select l.product.productCode, l.status from Lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        appendLeadScopeFilters(jpql, params, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(jpql, params, "l.createdAt", filter);

        List<Object[]> rows = executeRows(jpql.toString(), params);
        Map<ProductCode, long[]> counts = new LinkedHashMap<>();
        for (ProductCode code : ProductCode.values()) {
            counts.put(code, new long[]{0L, 0L});
        }
        for (Object[] row : rows) {
            ProductCode code = (ProductCode) row[0];
            LeadStatus status = (LeadStatus) row[1];
            long[] bucket = counts.get(code);
            bucket[0]++;
            if (status == LeadStatus.CONVERTED) {
                bucket[1]++;
            }
        }
        return counts.entrySet().stream()
                .map(e -> new BreakdownPointDto(
                        e.getKey().name(),
                        e.getValue()[0],
                        e.getValue()[1],
                        percent(e.getValue()[1], e.getValue()[0])
                ))
                .toList();
    }

    private List<BreakdownPointDto> buildUnderwritingProductBreakdown(Long underwriterId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select q.product.productCode, r.decision from UnderwritingReview r
                join r.quote q
                join q.lead l
                left join l.campaign c
                where r.underwriter.id = :uwId
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("uwId", underwriterId);
        appendLeadScopeFilters(jpql, params, "l", "c", null, null, filter);
        appendDateRange(jpql, params, "r.reviewedAt", filter);

        List<Object[]> rows = executeRows(jpql.toString(), params);
        Map<ProductCode, long[]> counts = new LinkedHashMap<>();
        for (ProductCode code : ProductCode.values()) {
            counts.put(code, new long[]{0L, 0L});
        }
        for (Object[] row : rows) {
            ProductCode code = (ProductCode) row[0];
            UnderwritingDecision decision = (UnderwritingDecision) row[1];
            long[] bucket = counts.get(code);
            bucket[0]++;
            if (decision == UnderwritingDecision.APPROVED) {
                bucket[1]++;
            }
        }
        return counts.entrySet().stream()
                .map(e -> new BreakdownPointDto(
                        e.getKey().name(),
                        e.getValue()[0],
                        e.getValue()[1],
                        percent(e.getValue()[1], e.getValue()[0])
                ))
                .toList();
    }

    private List<TimelinePointDto> buildLeadAndConversionTimeline(
            Long campaignOwnerId,
            Long agentId,
            AnalyticsFilter filter
    ) {
        StringBuilder leadJpql = new StringBuilder("""
                select l.createdAt from Lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> leadParams = new LinkedHashMap<>();
        appendLeadScopeFilters(leadJpql, leadParams, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(leadJpql, leadParams, "l.createdAt", filter);

        StringBuilder convJpql = new StringBuilder("""
                select conv.convertedAt from Conversion conv
                join conv.lead l
                left join l.campaign c
                where 1=1
                """);
        Map<String, Object> convParams = new LinkedHashMap<>();
        appendLeadScopeFilters(convJpql, convParams, "l", "c", campaignOwnerId, agentId, filter);
        appendDateRange(convJpql, convParams, "conv.convertedAt", filter);

        return mergeDailyTimelines(
                executeInstants(leadJpql.toString(), leadParams),
                executeInstants(convJpql.toString(), convParams)
        );
    }

    private List<TimelinePointDto> buildUnderwritingTimeline(Long underwriterId, AnalyticsFilter filter) {
        StringBuilder jpql = new StringBuilder("""
                select r.reviewedAt, r.decision from UnderwritingReview r
                join r.quote q
                join q.lead l
                left join l.campaign c
                where r.underwriter.id = :uwId
                """);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("uwId", underwriterId);
        appendLeadScopeFilters(jpql, params, "l", "c", null, null, filter);
        appendDateRange(jpql, params, "r.reviewedAt", filter);

        List<Instant> approved = new ArrayList<>();
        List<Instant> rejected = new ArrayList<>();
        for (Object[] row : executeRows(jpql.toString(), params)) {
            Instant ts = (Instant) row[0];
            UnderwritingDecision dec = (UnderwritingDecision) row[1];
            if (dec == UnderwritingDecision.APPROVED) {
                approved.add(ts);
            } else {
                rejected.add(ts);
            }
        }
        return mergeDailyTimelines(approved, rejected);
    }

    private List<TimelinePointDto> mergeDailyTimelines(List<Instant> primary, List<Instant> secondary) {
        Map<String, long[]> byDay = new TreeMap<>();
        for (Instant ts : primary) {
            if (ts != null) {
                String day = ts.atZone(ZoneOffset.UTC).toLocalDate().toString();
                byDay.computeIfAbsent(day, ignored -> new long[]{0L, 0L})[0]++;
            }
        }
        for (Instant ts : secondary) {
            if (ts != null) {
                String day = ts.atZone(ZoneOffset.UTC).toLocalDate().toString();
                byDay.computeIfAbsent(day, ignored -> new long[]{0L, 0L})[1]++;
            }
        }
        return byDay.entrySet().stream()
                .map(e -> new TimelinePointDto(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();
    }

    private void appendCampaignFilters(
            StringBuilder jpql,
            Map<String, Object> params,
            String campaignAlias,
            Long campaignOwnerId,
            AnalyticsFilter filter
    ) {
        if (campaignOwnerId != null) {
            jpql.append(" and ").append(campaignAlias).append(".createdBy.id = :ownerId");
            params.put("ownerId", campaignOwnerId);
        }
        if (filter.campaignId() != null) {
            jpql.append(" and ").append(campaignAlias).append(".id = :campaignId");
            params.put("campaignId", filter.campaignId());
        }
        if (filter.productCode() != null) {
            jpql.append(" and ").append(campaignAlias).append(".product.productCode = :productCode");
            params.put("productCode", filter.productCode());
        }
    }

    private void appendLeadScopeFilters(
            StringBuilder jpql,
            Map<String, Object> params,
            String leadAlias,
            String campaignAlias,
            Long campaignOwnerId,
            Long agentId,
            AnalyticsFilter filter
    ) {
        if (campaignOwnerId != null) {
            jpql.append(" and ").append(campaignAlias).append(".createdBy.id = :ownerId");
            params.put("ownerId", campaignOwnerId);
        }
        if (agentId != null) {
            jpql.append(" and ").append(leadAlias).append(".assignedAgent.id = :agentId");
            params.put("agentId", agentId);
        }
        if (filter.campaignId() != null) {
            jpql.append(" and ").append(campaignAlias).append(".id = :campaignId");
            params.put("campaignId", filter.campaignId());
        }
        if (filter.productCode() != null) {
            jpql.append(" and ").append(leadAlias).append(".product.productCode = :productCode");
            params.put("productCode", filter.productCode());
        }
    }

    private void appendDateRange(
            StringBuilder jpql,
            Map<String, Object> params,
            String timestampExpr,
            AnalyticsFilter filter
    ) {
        Instant start = filter.startInclusive();
        Instant end = filter.endExclusive();
        if (start != null) {
            jpql.append(" and ").append(timestampExpr).append(" >= :startInclusive");
            params.put("startInclusive", start);
        }
        if (end != null) {
            jpql.append(" and ").append(timestampExpr).append(" < :endExclusive");
            params.put("endExclusive", end);
        }
    }

    private long executeCount(String jpql, Map<String, Object> params) {
        TypedQuery<Long> query = entityManager.createQuery(jpql, Long.class);
        params.forEach(query::setParameter);
        Long result = query.getSingleResult();
        return result != null ? result : 0L;
    }

    private List<Object[]> executeRows(String jpql, Map<String, Object> params) {
        TypedQuery<Object[]> query = entityManager.createQuery(jpql, Object[].class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    private List<Instant> executeInstants(String jpql, Map<String, Object> params) {
        TypedQuery<Instant> query = entityManager.createQuery(jpql, Instant.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    private MetricCardDto countCard(String key, String label, long value, String formula) {
        return new MetricCardDto(key, label, String.valueOf(value), value, value, formula);
    }

    private MetricCardDto rateCard(String key, String label, long numerator, long denominator, String formula) {
        double pct = percent(numerator, denominator);
        return new MetricCardDto(key, label, pct + "%", numerator, denominator, formula);
    }

    private double percent(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(numerator * 100.0 / denominator)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private List<String> productNames() {
        return Arrays.stream(ProductCode.values()).map(Enum::name).toList();
    }
}
