package com.leadflow.pricing;

import com.leadflow.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Database-driven product pricing rule mapped to {@code premium_rate_rules}.
 */
@Entity
@Table(name = "premium_rate_rules")
public class PremiumRateRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "age_min", nullable = false)
    private int ageMin;

    @Column(name = "age_max", nullable = false)
    private int ageMax;

    @Column(name = "coverage_min", nullable = false, precision = 15, scale = 2)
    private BigDecimal coverageMin;

    @Column(name = "coverage_max", nullable = false, precision = 15, scale = 2)
    private BigDecimal coverageMax;

    @Column(name = "base_premium", nullable = false, precision = 15, scale = 2)
    private BigDecimal basePremium;

    @Column(name = "age_factor", nullable = false, precision = 8, scale = 4)
    private BigDecimal ageFactor;

    @Column(name = "coverage_factor", nullable = false, precision = 8, scale = 4)
    private BigDecimal coverageFactor;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public int getAgeMin() {
        return ageMin;
    }

    public void setAgeMin(int ageMin) {
        this.ageMin = ageMin;
    }

    public int getAgeMax() {
        return ageMax;
    }

    public void setAgeMax(int ageMax) {
        this.ageMax = ageMax;
    }

    public BigDecimal getCoverageMin() {
        return coverageMin;
    }

    public void setCoverageMin(BigDecimal coverageMin) {
        this.coverageMin = coverageMin;
    }

    public BigDecimal getCoverageMax() {
        return coverageMax;
    }

    public void setCoverageMax(BigDecimal coverageMax) {
        this.coverageMax = coverageMax;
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

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public void setEffectiveFrom(LocalDate effectiveFrom) {
        this.effectiveFrom = effectiveFrom;
    }

    public LocalDate getEffectiveTo() {
        return effectiveTo;
    }

    public void setEffectiveTo(LocalDate effectiveTo) {
        this.effectiveTo = effectiveTo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
