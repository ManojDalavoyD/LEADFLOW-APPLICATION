package com.leadflow.quote;

import com.leadflow.lead.Lead;
import com.leadflow.product.Product;
import com.leadflow.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Immutable pricing-snapshot quote mapped to {@code quotes}.
 */
@Entity
@Table(name = "quotes")
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "quote_number", nullable = false, unique = true, length = 50)
    private String quoteNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lead_id", nullable = false)
    private Lead lead;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "customer_age_snapshot", nullable = false)
    private int customerAgeSnapshot;

    @Column(name = "coverage_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal coverageAmount;

    @Column(name = "base_premium", nullable = false, precision = 15, scale = 2)
    private BigDecimal basePremium;

    @Column(name = "age_factor", nullable = false, precision = 8, scale = 4)
    private BigDecimal ageFactor;

    @Column(name = "coverage_factor", nullable = false, precision = 8, scale = 4)
    private BigDecimal coverageFactor;

    @Column(name = "calculated_premium", nullable = false, precision = 15, scale = 2)
    private BigDecimal calculatedPremium;

    @Column(name = "threshold_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal thresholdSnapshot;

    @Column(name = "pricing_rule_version", nullable = false)
    private int pricingRuleVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private QuoteStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getQuoteNumber() {
        return quoteNumber;
    }

    public void setQuoteNumber(String quoteNumber) {
        this.quoteNumber = quoteNumber;
    }

    public Lead getLead() {
        return lead;
    }

    public void setLead(Lead lead) {
        this.lead = lead;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public int getCustomerAgeSnapshot() {
        return customerAgeSnapshot;
    }

    public void setCustomerAgeSnapshot(int customerAgeSnapshot) {
        this.customerAgeSnapshot = customerAgeSnapshot;
    }

    public BigDecimal getCoverageAmount() {
        return coverageAmount;
    }

    public void setCoverageAmount(BigDecimal coverageAmount) {
        this.coverageAmount = coverageAmount;
    }

    public BigDecimal getBasePremium() {
        return basePremium;
    }

    public void setBasePremium(BigDecimal basePremium) {
        this.basePremium = basePremium;
    }

    public BigDecimal getAgeFactor() {
        return ageFactor;
    }

    public void setAgeFactor(BigDecimal ageFactor) {
        this.ageFactor = ageFactor;
    }

    public BigDecimal getCoverageFactor() {
        return coverageFactor;
    }

    public void setCoverageFactor(BigDecimal coverageFactor) {
        this.coverageFactor = coverageFactor;
    }

    public BigDecimal getCalculatedPremium() {
        return calculatedPremium;
    }

    public void setCalculatedPremium(BigDecimal calculatedPremium) {
        this.calculatedPremium = calculatedPremium;
    }

    public BigDecimal getThresholdSnapshot() {
        return thresholdSnapshot;
    }

    public void setThresholdSnapshot(BigDecimal thresholdSnapshot) {
        this.thresholdSnapshot = thresholdSnapshot;
    }

    public int getPricingRuleVersion() {
        return pricingRuleVersion;
    }

    public void setPricingRuleVersion(int pricingRuleVersion) {
        this.pricingRuleVersion = pricingRuleVersion;
    }

    public QuoteStatus getStatus() {
        return status;
    }

    public void setStatus(QuoteStatus status) {
        this.status = status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}
