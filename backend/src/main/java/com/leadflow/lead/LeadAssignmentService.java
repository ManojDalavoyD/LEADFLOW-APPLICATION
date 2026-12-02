package com.leadflow.lead;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.contact.Contact;
import com.leadflow.response.CampaignResponse;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates leads from validated campaign responses, enforcing the MVP duplicate-lead rule
 * and deterministic transactional round-robin assignment across active sales agents.
 */
@Service
public class LeadAssignmentService {

    public static final String ROUND_ROBIN_CURSOR_KEY = "lead_round_robin_cursor";
    public static final String LAST_ASSIGNED_AGENT_ID_FIELD = "lastAssignedAgentId";

    private final LeadRepository leadRepository;
    private final LeadActivityRepository leadActivityRepository;
    private final UserRepository userRepository;
    private final SystemSettingRepository systemSettingRepository;
    private final AuditService auditService;

    public LeadAssignmentService(
            LeadRepository leadRepository,
            LeadActivityRepository leadActivityRepository,
            UserRepository userRepository,
            SystemSettingRepository systemSettingRepository,
            AuditService auditService
    ) {
        this.leadRepository = leadRepository;
        this.leadActivityRepository = leadActivityRepository;
        this.userRepository = userRepository;
        this.systemSettingRepository = systemSettingRepository;
        this.auditService = auditService;
    }

    /**
     * Creates a new {@link Lead} for the response's contact and campaign, or reuses an existing
     * active (non-{@code LOST}) lead for the same {@code contact_id + campaign_id}.
     */
    @Transactional
    public LeadCreationResult createOrReuseLeadFromResponse(CampaignResponse response) {
        return createOrReuseLead(response.getContact(), response.getCampaign(), "CAMPAIGN_RESPONSE");
    }

    @Transactional
    public LeadCreationResult createOrReuseLeadFromPublicInquiry(Contact contact, Campaign campaign) {
        return createOrReuseLead(contact, campaign, "PUBLIC_INQUIRY");
    }

    private LeadCreationResult createOrReuseLead(Contact contact, Campaign campaign, String source) {
        Optional<Lead> existingActiveLead = leadRepository.findFirstByContactIdAndCampaignIdAndStatusNot(
                contact.getId(),
                campaign.getId(),
                LeadStatus.LOST
        );
        if (existingActiveLead.isPresent()) {
            return new LeadCreationResult(existingActiveLead.get(), false);
        }

        User assignedAgent = assignNextSalesAgent();

        Lead lead = new Lead();
        lead.setContact(contact);
        lead.setCampaign(campaign);
        lead.setProduct(campaign.getProduct());
        lead.setAssignedAgent(assignedAgent);
        lead.setStatus(LeadStatus.NEW);
        lead.setSource(source);
        lead = leadRepository.save(lead);

        LeadActivity activity = new LeadActivity();
        activity.setLead(lead);
        activity.setActivityType("LEAD_CREATED");
        activity.setDescription(assignedAgent != null
                ? "Lead created from " + source.toLowerCase().replace('_', ' ') + " and assigned to " + assignedAgent.getFullName()
                : "Lead created from " + source.toLowerCase().replace('_', ' ') + " (unassigned: no active sales agents available)");
        leadActivityRepository.save(activity);

        Map<String, Object> auditMetadata = new HashMap<>();
        auditMetadata.put("campaignId", campaign.getId());
        auditMetadata.put("contactId", contact.getId());
        auditMetadata.put("status", LeadStatus.NEW.name());
        auditMetadata.put("assignedAgentId", assignedAgent != null ? assignedAgent.getId() : null);
        auditService.record(null, "LEAD", lead.getId(), "LEAD_CREATED", null, auditMetadata);

        return new LeadCreationResult(lead, true);
    }

    /**
     * Deterministically selects the next active {@code SALES_AGENT} using a pessimistic write lock
     * on {@code system_settings.lead_round_robin_cursor}. Returns {@code null} when no active
     * sales agents exist so the lead remains in the unassigned exception queue.
     */
    @Transactional
    public User assignNextSalesAgent() {
        List<User> activeAgents = userRepository.findByRoleAndActiveOrderByIdAsc(Role.SALES_AGENT, true);
        if (activeAgents.isEmpty()) {
            return null;
        }

        SystemSetting cursorSetting = systemSettingRepository.findBySettingKeyForUpdate(ROUND_ROBIN_CURSOR_KEY)
                .orElseGet(() -> {
                    SystemSetting created = new SystemSetting();
                    created.setSettingKey(ROUND_ROBIN_CURSOR_KEY);
                    Map<String, Object> initial = new HashMap<>();
                    initial.put(LAST_ASSIGNED_AGENT_ID_FIELD, null);
                    created.setSettingValue(initial);
                    return created;
                });

        Long lastAssignedAgentId = extractLastAssignedAgentId(cursorSetting.getSettingValue());
        User nextAgent = activeAgents.get(0);
        if (lastAssignedAgentId != null) {
            for (User candidate : activeAgents) {
                if (candidate.getId() > lastAssignedAgentId) {
                    nextAgent = candidate;
                    break;
                }
            }
        }

        Map<String, Object> updatedValue = new HashMap<>();
        updatedValue.put(LAST_ASSIGNED_AGENT_ID_FIELD, nextAgent.getId());
        cursorSetting.setSettingValue(updatedValue);
        systemSettingRepository.save(cursorSetting);

        return nextAgent;
    }

    private Long extractLastAssignedAgentId(Map<String, Object> settingValue) {
        if (settingValue == null) {
            return null;
        }
        Object raw = settingValue.get(LAST_ASSIGNED_AGENT_ID_FIELD);
        if (raw instanceof Number number) {
            return number.longValue();
        }
        if (raw instanceof String text && !text.isBlank()) {
            return Long.parseLong(text.trim());
        }
        return null;
    }
}
