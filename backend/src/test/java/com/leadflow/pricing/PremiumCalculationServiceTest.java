package com.leadflow.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.leadflow.common.BusinessException;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PremiumCalculationServiceTest {

    @Mock
    private PricingRuleService pricingRuleService;

    private PremiumCalculationService service;

    @BeforeEach
    void setUp() {
        service = new PremiumCalculationService(pricingRuleService);
    }

    @Test
    void calculatesPremiumUsingFormulaAndAutoApprovesAtOrBelowThreshold() {
        LocalDate date = LocalDate.of(2026, 12, 2);
        PremiumRateRule rule = rule(ProductCode.HEALTH, 18, 35, "100000.00", "1000000.00",
                "9500.00", "1.4500", "1.2500", 2);

        when(pricingRuleService.resolveActiveRule(
                ProductCode.HEALTH, 18, new BigDecimal("100000.00"), date))
                .thenReturn(rule);
        when(pricingRuleService.getApprovalThreshold(ProductCode.HEALTH))
                .thenReturn(new BigDecimal("25000.00"));

        PremiumCalculationResult result = service.calculate(
                ProductCode.HEALTH, 18, new BigDecimal("100000.00"), date);

        // 9500.00 * 1.4500 * 1.2500 = 17218.75
        assertThat(result.calculatedPremium()).isEqualByComparingTo("17218.75");
        assertThat(result.basePremium()).isEqualByComparingTo("9500.00");
        assertThat(result.ageFactor()).isEqualByComparingTo("1.4500");
        assertThat(result.coverageFactor()).isEqualByComparingTo("1.2500");
        assertThat(result.ruleVersion()).isEqualTo(2);
        assertThat(result.threshold()).isEqualByComparingTo("25000.00");
        assertThat(result.requiresUnderwriting()).isFalse();
    }

    @Test
    void flagsRequiresUnderwritingWhenPremiumExceedsThreshold() {
        LocalDate date = LocalDate.of(2026, 12, 2);
        PremiumRateRule rule = rule(ProductCode.LIFE, 41, 65, "500000.00", "10000000.00",
                "12500.00", "1.5500", "1.6000", 1);

        when(pricingRuleService.resolveActiveRule(
                ProductCode.LIFE, 65, new BigDecimal("10000000.00"), date))
                .thenReturn(rule);
        when(pricingRuleService.getApprovalThreshold(ProductCode.LIFE))
                .thenReturn(new BigDecimal("30000.00"));

        PremiumCalculationResult result = service.calculate(
                ProductCode.LIFE, 65, new BigDecimal("10000000.00"), date);

        // 12500.00 * 1.5500 * 1.6000 = 31000.00 > 30000.00
        assertThat(result.calculatedPremium()).isEqualByComparingTo("31000.00");
        assertThat(result.requiresUnderwriting()).isTrue();
    }

    @Test
    void doesNotRequireUnderwritingWhenCalculatedPremiumEqualsThreshold() {
        LocalDate date = LocalDate.of(2026, 12, 2);
        PremiumRateRule rule = rule(ProductCode.MOTOR, 18, 70, "100000.00", "2500000.00",
                "10000.00", "2.0000", "1.0000", 1);

        when(pricingRuleService.resolveActiveRule(
                ProductCode.MOTOR, 70, new BigDecimal("2500000.00"), date))
                .thenReturn(rule);
        when(pricingRuleService.getApprovalThreshold(ProductCode.MOTOR))
                .thenReturn(new BigDecimal("20000.00"));

        PremiumCalculationResult result = service.calculate(
                ProductCode.MOTOR, 70, new BigDecimal("2500000.00"), date);

        assertThat(result.calculatedPremium()).isEqualByComparingTo("20000.00");
        assertThat(result.requiresUnderwriting()).isFalse();
    }

    @Test
    void propagatesMissingRuleAndValidationFailures() {
        LocalDate date = LocalDate.of(2026, 12, 2);
        when(pricingRuleService.resolveActiveRule(
                ProductCode.HEALTH, 99, new BigDecimal("500000.00"), date))
                .thenThrow(new ResourceNotFoundException("No active pricing rule found"));
        when(pricingRuleService.resolveActiveRule(
                ProductCode.HEALTH, -1, new BigDecimal("500000.00"), date))
                .thenThrow(new BusinessException("Customer age must be non-negative"));

        assertThatThrownBy(() -> service.calculate(
                ProductCode.HEALTH, 99, new BigDecimal("500000.00"), date))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> service.calculate(
                ProductCode.HEALTH, -1, new BigDecimal("500000.00"), date))
                .isInstanceOf(BusinessException.class);
    }

    private PremiumRateRule rule(
            ProductCode code,
            int ageMin,
            int ageMax,
            String covMin,
            String covMax,
            String basePremium,
            String ageFactor,
            String coverageFactor,
            int version) {
        Product product = new Product();
        product.setProductCode(code);
        product.setActive(true);

        PremiumRateRule rule = new PremiumRateRule();
        rule.setProduct(product);
        rule.setAgeMin(ageMin);
        rule.setAgeMax(ageMax);
        rule.setCoverageMin(new BigDecimal(covMin));
        rule.setCoverageMax(new BigDecimal(covMax));
        rule.setBasePremium(new BigDecimal(basePremium));
        rule.setAgeFactor(new BigDecimal(ageFactor));
        rule.setCoverageFactor(new BigDecimal(coverageFactor));
        rule.setVersion(version);
        rule.setActive(true);
        return rule;
    }
}
