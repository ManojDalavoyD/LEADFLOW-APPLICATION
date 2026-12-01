package com.leadflow.response;

import com.leadflow.campaign.Campaign;
import com.leadflow.contact.Contact;
import com.leadflow.recipient.CampaignRecipient;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Consented public customer campaign response mapped to {@code campaign_responses}.
 */
@Entity
@Table(name = "campaign_responses")
public class CampaignResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private CampaignRecipient recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Column(name = "lead_id")
    private Long leadId;

    @Column(name = "submitted_name", nullable = false, length = 150)
    private String submittedName;

    @Column(name = "submitted_email", nullable = false, length = 255)
    private String submittedEmail;

    @Column(name = "submitted_phone", nullable = false, length = 30)
    private String submittedPhone;

    @Column(name = "submitted_age", nullable = false)
    private int submittedAge;

    @Column(name = "submitted_coverage", nullable = false, precision = 15, scale = 2)
    private BigDecimal submittedCoverage;

    @Column(name = "consent_given", nullable = false)
    private boolean consentGiven;

    @Column(name = "consent_at", nullable = false)
    private Instant consentAt;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @PrePersist
    void onCreate() {
        if (this.submittedAt == null) {
            this.submittedAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Campaign getCampaign() {
        return campaign;
    }

    public void setCampaign(Campaign campaign) {
        this.campaign = campaign;
    }

    public CampaignRecipient getRecipient() {
        return recipient;
    }

    public void setRecipient(CampaignRecipient recipient) {
        this.recipient = recipient;
    }

    public Contact getContact() {
        return contact;
    }

    public void setContact(Contact contact) {
        this.contact = contact;
    }

    public Long getLeadId() {
        return leadId;
    }

    public void setLeadId(Long leadId) {
        this.leadId = leadId;
    }

    public String getSubmittedName() {
        return submittedName;
    }

    public void setSubmittedName(String submittedName) {
        this.submittedName = submittedName;
    }

    public String getSubmittedEmail() {
        return submittedEmail;
    }

    public void setSubmittedEmail(String submittedEmail) {
        this.submittedEmail = submittedEmail;
    }

    public String getSubmittedPhone() {
        return submittedPhone;
    }

    public void setSubmittedPhone(String submittedPhone) {
        this.submittedPhone = submittedPhone;
    }

    public int getSubmittedAge() {
        return submittedAge;
    }

    public void setSubmittedAge(int submittedAge) {
        this.submittedAge = submittedAge;
    }

    public BigDecimal getSubmittedCoverage() {
        return submittedCoverage;
    }

    public void setSubmittedCoverage(BigDecimal submittedCoverage) {
        this.submittedCoverage = submittedCoverage;
    }

    public boolean isConsentGiven() {
        return consentGiven;
    }

    public void setConsentGiven(boolean consentGiven) {
        this.consentGiven = consentGiven;
    }

    public Instant getConsentAt() {
        return consentAt;
    }

    public void setConsentAt(Instant consentAt) {
        this.consentAt = consentAt;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }
}
