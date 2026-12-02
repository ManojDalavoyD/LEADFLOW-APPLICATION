package com.leadflow.pricing;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.common.SystemSetting;
import com.leadflow.common.SystemSettingRepository;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Database-driven pricing rule lookup and product underwriting approval threshold configuration.
 */
@Service
public class PricingRuleService {

    public static final String APPROVAL_THRESHOLDS_KEY = "approval_thresholds";

    private final PremiumRateRuleRepository pricingRuleRepository;
    private final ProductRepository productRepository;
    private final SystemSettingRepository systemSettingRepository;
    private final AuditService auditService;

    public PricingRuleService(
            PremiumRateRuleRepository pricingRuleRepository,
            ProductRepository productRepository,
            SystemSettingRepository systemSettingRepository,
            AuditService auditService) {
        this.pricingRuleRepository = pricingRuleRepository;
        this.productRepository = productRepository;
        this.systemSettingRepository = systemSettingRepository;
        this.auditService = auditService;
    }

    /**
     * Resolves the highest-version active pricing rule matching product, age, coverage, and effective date.
     */
    @Transactional(readOnly = true)
    public PremiumRateRule resolveActiveRule(
            ProductCode productCode,
            int age,
            BigDecimal coverage,
            LocalDate asOfDate) {
        if (productCode == null) {
            throw new BusinessException("Product code is required");
        }
        if (age < 0) {
            throw new BusinessException("Customer age must be non-negative");
        }
        if (coverage == null || coverage.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Coverage amount must be positive");
        }
        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now();
        Product product = requireActiveProduct(productCode);
        return pricingRuleRepository.findMatchingActiveRules(product.getId(), age, coverage, effectiveDate)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No active pricing rule found for product=" + productCode
                                + ", age=" + age + ", coverage=" + coverage));
    }

    /**
     * Returns all active pricing rules, optionally filtered by product code.
     */
    @Transactional(readOnly = true)
    public List<PremiumRateRuleDto> listActiveRules(ProductCode productCode) {
        List<PremiumRateRule> rules;
        if (productCode != null) {
            Product product = requireActiveProduct(productCode);
            rules = pricingRuleRepository.findActiveByProductId(product.getId());
        } else {
            rules = pricingRuleRepository.findAllActive();
        }
        return rules.stream().map(PremiumRateRuleDto::from).toList();
    }

    /**
     * Creates a new versioned pricing rule for an active product.
     */
    @Transactional
    public PremiumRateRuleDto createRule(CreatePricingRuleRequest request, Long actorId) {
        if (request.ageMax() < request.ageMin()) {
            throw new BusinessException("ageMax must be greater than or equal to ageMin");
        }
        if (request.coverageMax().compareTo(request.coverageMin()) < 0) {
            throw new BusinessException("coverageMax must be greater than or equal to coverageMin");
        }
        if (request.effectiveTo() != null && request.effectiveTo().isBefore(request.effectiveFrom())) {
            throw new BusinessException("effectiveTo must be on or after effectiveFrom");
        }

        Product product = requireActiveProduct(request.productCode());
        int nextVersion = pricingRuleRepository.findTopByProductIdOrderByVersionDesc(product.getId())
                .map(existing -> existing.getVersion() + 1)
                .orElse(1);

        PremiumRateRule rule = new PremiumRateRule();
        rule.setProduct(product);
        rule.setAgeMin(request.ageMin());
        rule.setAgeMax(request.ageMax());
        rule.setCoverageMin(request.coverageMin());
        rule.setCoverageMax(request.coverageMax());
        rule.setBasePremium(request.basePremium());
        rule.setAgeFactor(request.ageFactor());
        rule.setCoverageFactor(request.coverageFactor());
        rule.setVersion(nextVersion);
        rule.setEffectiveFrom(request.effectiveFrom());
        rule.setEffectiveTo(request.effectiveTo());
        rule.setActive(true);

        PremiumRateRule saved = pricingRuleRepository.save(rule);
        auditService.record(
                actorId,
                "PREMIUM_RATE_RULE",
                saved.getId(),
                "PRICING_RULE_CREATED",
                null,
                Map.of(
                        "productCode", product.getProductCode().name(),
                        "version", saved.getVersion(),
                        "basePremium", saved.getBasePremium()
                ));
        return PremiumRateRuleDto.from(saved);
    }

    /**
     * Deactivates an existing pricing rule without deleting historical records.
     */
    @Transactional
    public PremiumRateRuleDto deactivateRule(Long ruleId, Long actorId) {
        PremiumRateRule rule = pricingRuleRepository.findById(ruleId)
                .orElseThrow(() -> new ResourceNotFoundException("Pricing rule not found: " + ruleId));
        if (!rule.isActive()) {
            throw new BusinessException(HttpStatus.CONFLICT, "RULE_ALREADY_INACTIVE",
                    "Pricing rule is already inactive");
        }
        rule.setActive(false);
        PremiumRateRule saved = pricingRuleRepository.save(rule);
        auditService.record(
                actorId,
                "PREMIUM_RATE_RULE",
                saved.getId(),
                "PRICING_RULE_DEACTIVATED",
                Map.of("active", true),
                Map.of("active", false));
        return PremiumRateRuleDto.from(saved);
    }

    /**
     * Loads the underwriting approval threshold for a product from {@code system_settings}.
     */
    @Transactional(readOnly = true)
    public BigDecimal getApprovalThreshold(ProductCode productCode) {
        if (productCode == null) {
            throw new BusinessException("Product code is required");
        }
        Map<ProductCode, BigDecimal> thresholds = getAllApprovalThresholds();
        BigDecimal threshold = thresholds.get(productCode);
        if (threshold == null) {
            throw new ResourceNotFoundException(
                    "Approval threshold not configured for product: " + productCode);
        }
        return threshold;
    }

    /**
     * Loads all product underwriting approval thresholds from {@code system_settings}.
     */
    @Transactional(readOnly = true)
    public Map<ProductCode, BigDecimal> getAllApprovalThresholds() {
        SystemSetting setting = systemSettingRepository.findBySettingKey(APPROVAL_THRESHOLDS_KEY)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "System setting not found: " + APPROVAL_THRESHOLDS_KEY));

        Map<ProductCode, BigDecimal> result = new EnumMap<>(ProductCode.class);
        Map<String, Object> raw = setting.getSettingValue();
        if (raw == null) {
            return result;
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            ProductCode code = parseProductCode(entry.getKey());
            if (code != null) {
                result.put(code, parseDecimal(entry.getValue(), entry.getKey()));
            }
        }
        return result;
    }

    /**
     * Updates product underwriting approval thresholds in {@code system_settings}.
     */
    @Transactional
    public Map<ProductCode, BigDecimal> updateApprovalThresholds(
            Map<ProductCode, BigDecimal> updates,
            Long actorId) {
        if (updates == null || updates.isEmpty()) {
            throw new BusinessException("At least one product threshold must be provided");
        }

        SystemSetting setting = systemSettingRepository.findBySettingKeyForUpdate(APPROVAL_THRESHOLDS_KEY)
                .orElseGet(() -> {
                    SystemSetting created = new SystemSetting();
                    created.setSettingKey(APPROVAL_THRESHOLDS_KEY);
                    return created;
                });

        Map<String, Object> previous = setting.getSettingValue() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(setting.getSettingValue());
        Map<String, Object> merged = new LinkedHashMap<>(previous);

        for (Map.Entry<ProductCode, BigDecimal> entry : updates.entrySet()) {
            ProductCode code = entry.getKey();
            BigDecimal amount = entry.getValue();
            if (code == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("Approval threshold must be positive for every product");
            }
            requireActiveProduct(code);
            merged.put(code.name(), amount);
        }

        setting.setSettingValue(merged);
        setting.setUpdatedBy(actorId);
        SystemSetting saved = systemSettingRepository.save(setting);

        auditService.record(
                actorId,
                "SYSTEM_SETTING",
                saved.getId(),
                "APPROVAL_THRESHOLDS_UPDATED",
                previous,
                merged);
        return getAllApprovalThresholds();
    }

    private Product requireActiveProduct(ProductCode productCode) {
        Product product = productRepository.findByProductCode(productCode)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productCode));
        if (!product.isActive()) {
            throw new BusinessException("Product is inactive: " + productCode);
        }
        return product;
    }

    private ProductCode parseProductCode(String key) {
        try {
            return ProductCode.valueOf(key);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private BigDecimal parseDecimal(Object value, String key) {
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number || value instanceof String) {
            try {
                return new BigDecimal(value.toString());
            } catch (NumberFormatException ex) {
                throw new BusinessException("Invalid numeric threshold for " + key);
            }
        }
        throw new BusinessException("Invalid threshold type for " + key);
    }
}
