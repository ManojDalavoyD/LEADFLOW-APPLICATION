package com.leadflow.pricing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PricingRuleServiceTest {

    @Mock
    private PremiumRateRuleRepository pricingRuleRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private SystemSettingRepository systemSettingRepository;

    @Mock
    private AuditService auditService;

    private PricingRuleService service;

    @BeforeEach
    void setUp() {
        service = new PricingRuleService(
                pricingRuleRepository,
                productRepository,
                systemSettingRepository,
                auditService);
    }

    @Test
    void resolveActiveRuleReturnsHighestVersionMatch() {
        Product health = activeProduct(1L, ProductCode.HEALTH);
        PremiumRateRule v2Rule = new PremiumRateRule();
        v2Rule.setId(12L);
        v2Rule.setProduct(health);
        v2Rule.setVersion(2);
        v2Rule.setBasePremium(new BigDecimal("7000.00"));

        LocalDate today = LocalDate.of(2026, 12, 2);
        when(productRepository.findByProductCode(ProductCode.HEALTH)).thenReturn(Optional.of(health));
        when(pricingRuleRepository.findMatchingActiveRules(
                1L, 30, new BigDecimal("500000.00"), today))
                .thenReturn(List.of(v2Rule));

        PremiumRateRule resolved = service.resolveActiveRule(
                ProductCode.HEALTH, 30, new BigDecimal("500000.00"), today);

        assertThat(resolved.getId()).isEqualTo(12L);
        assertThat(resolved.getVersion()).isEqualTo(2);
    }

    @Test
    void resolveActiveRuleThrowsWhenNoMatchingRuleExists() {
        Product motor = activeProduct(2L, ProductCode.MOTOR);
        LocalDate today = LocalDate.of(2026, 12, 2);

        when(productRepository.findByProductCode(ProductCode.MOTOR)).thenReturn(Optional.of(motor));
        when(pricingRuleRepository.findMatchingActiveRules(
                2L, 95, new BigDecimal("500000.00"), today))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service.resolveActiveRule(
                ProductCode.MOTOR, 95, new BigDecimal("500000.00"), today))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No active pricing rule found");
    }

    @Test
    void createRuleValidatesBracketsAndIncrementsVersion() {
        Product life = activeProduct(3L, ProductCode.LIFE);
        PremiumRateRule existing = new PremiumRateRule();
        existing.setVersion(2);

        when(productRepository.findByProductCode(ProductCode.LIFE)).thenReturn(Optional.of(life));
        when(pricingRuleRepository.findTopByProductIdOrderByVersionDesc(3L)).thenReturn(Optional.of(existing));
        when(pricingRuleRepository.save(any(PremiumRateRule.class))).thenAnswer(inv -> {
            PremiumRateRule saved = inv.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        CreatePricingRuleRequest request = new CreatePricingRuleRequest(
                ProductCode.LIFE,
                25,
                45,
                new BigDecimal("500000.00"),
                new BigDecimal("5000000.00"),
                new BigDecimal("9200.00"),
                new BigDecimal("1.2000"),
                new BigDecimal("1.4000"),
                LocalDate.of(2026, 12, 1),
                null);

        PremiumRateRuleDto created = service.createRule(request, 10L);

        assertThat(created.id()).isEqualTo(99L);
        assertThat(created.version()).isEqualTo(3);
        assertThat(created.productCode()).isEqualTo(ProductCode.LIFE);
        verify(auditService).record(
                eq(10L), eq("PREMIUM_RATE_RULE"), eq(99L), eq("PRICING_RULE_CREATED"), eq(null), any());
    }

    @Test
    void createRuleRejectsInvertedAgeRange() {
        CreatePricingRuleRequest invalid = new CreatePricingRuleRequest(
                ProductCode.HEALTH,
                50,
                30,
                new BigDecimal("100000.00"),
                new BigDecimal("500000.00"),
                new BigDecimal("6500.00"),
                new BigDecimal("1.0000"),
                new BigDecimal("1.0000"),
                LocalDate.of(2026, 12, 1),
                null);

        assertThatThrownBy(() -> service.createRule(invalid, 10L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("ageMax");
    }

    @Test
    void getApprovalThresholdLoadsFromSystemSettings() {
        SystemSetting setting = new SystemSetting();
        setting.setSettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY);
        setting.setSettingValue(Map.of("HEALTH", 25000.00, "MOTOR", 20000, "LIFE", "30000.00"));

        when(systemSettingRepository.findBySettingKey(PricingRuleService.APPROVAL_THRESHOLDS_KEY))
                .thenReturn(Optional.of(setting));

        assertThat(service.getApprovalThreshold(ProductCode.HEALTH)).isEqualByComparingTo("25000.00");
        assertThat(service.getApprovalThreshold(ProductCode.MOTOR)).isEqualByComparingTo("20000");
        assertThat(service.getApprovalThreshold(ProductCode.LIFE)).isEqualByComparingTo("30000.00");
    }

    private Product activeProduct(Long id, ProductCode code) {
        Product product = new Product();
        product.setId(id);
        product.setProductCode(code);
        product.setProductName(code.name() + " Plan");
        product.setActive(true);
        return product;
    }
}
