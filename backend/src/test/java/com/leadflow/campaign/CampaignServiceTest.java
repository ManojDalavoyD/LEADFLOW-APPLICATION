package com.leadflow.campaign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.product.Product;
import com.leadflow.product.ProductCode;
import com.leadflow.product.ProductRepository;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class CampaignServiceTest {

    @Mock
    private CampaignRepository campaignRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AuditService auditService;

    private CampaignService campaignService;

    private User campaignManager;
    private LeadFlowUserDetails cmActor;
    private Product healthProduct;

    @BeforeEach
    void setUp() {
        campaignService = new CampaignService(
                campaignRepository,
                productRepository,
                userRepository,
                new OwnershipService(),
                auditService
        );

        campaignManager = new User();
        campaignManager.setId(10L);
        campaignManager.setFullName("Rohan CM");
        campaignManager.setEmail("cm@leadflow.test");
        campaignManager.setPasswordHash("hash");
        campaignManager.setRole(Role.CAMPAIGN_MANAGER);
        campaignManager.setActive(true);
        cmActor = new LeadFlowUserDetails(campaignManager);

        healthProduct = new Product();
        healthProduct.setId(1L);
        healthProduct.setProductCode(ProductCode.HEALTH);
        healthProduct.setProductName("Health Shield Insurance");
        healthProduct.setActive(true);
    }

    @Test
    void createCampaignGeneratesReadableCodeAndAudits() {
        CampaignRequest request = new CampaignRequest(
                "Q1 Health Drive",
                "  Targeted health campaign  ",
                ProductCode.HEALTH,
                new BigDecimal("150000.00"),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 5, 15)
        );

        when(productRepository.findByProductCode(ProductCode.HEALTH)).thenReturn(Optional.of(healthProduct));
        when(userRepository.findById(10L)).thenReturn(Optional.of(campaignManager));
        when(campaignRepository.existsByCampaignCode(any())).thenReturn(false);
        when(campaignRepository.save(any(Campaign.class))).thenAnswer(inv -> {
            Campaign c = inv.getArgument(0);
            c.setId(100L);
            return c;
        });

        CampaignDto dto = campaignService.createCampaign(cmActor, request);

        assertThat(dto.id()).isEqualTo(100L);
        assertThat(dto.campaignCode()).matches("LF-HLT-\\d{4}-\\d{3}");
        assertThat(dto.name()).isEqualTo("Q1 Health Drive");
        assertThat(dto.description()).isEqualTo("Targeted health campaign");
        assertThat(dto.status()).isEqualTo(CampaignStatus.DRAFT);
        assertThat(dto.createdById()).isEqualTo(10L);
        verify(auditService).record(eq(10L), eq("CAMPAIGN"), eq(100L), eq("CAMPAIGN_CREATED"), eq(null), any());
    }

    @Test
    void createCampaignRejectsInvalidDateRange() {
        CampaignRequest request = new CampaignRequest(
                "Bad Dates",
                null,
                ProductCode.HEALTH,
                new BigDecimal("50000.00"),
                LocalDate.of(2026, 5, 10),
                LocalDate.of(2026, 5, 10)
        );

        assertThatThrownBy(() -> campaignService.createCampaign(cmActor, request))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getCode()).isEqualTo("INVALID_DATE_RANGE");
                });
    }

    @Test
    void createCampaignRejectsInactiveProduct() {
        healthProduct.setActive(false);
        CampaignRequest request = new CampaignRequest(
                "Inactive Product Campaign",
                null,
                ProductCode.HEALTH,
                new BigDecimal("50000.00"),
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 5, 30)
        );

        when(productRepository.findByProductCode(ProductCode.HEALTH)).thenReturn(Optional.of(healthProduct));

        assertThatThrownBy(() -> campaignService.createCampaign(cmActor, request))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("PRODUCT_INACTIVE"));
    }

    @Test
    void listCampaignsScopesCampaignManagerToOwnRecords() {
        Campaign own = buildCampaign(101L, campaignManager, CampaignStatus.DRAFT);
        when(campaignRepository.searchCampaigns(eq(10L), eq(null), eq(null), eq("Q1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(own)));

        PageResponse<CampaignDto> response = campaignService.listCampaigns(cmActor, null, null, " Q1 ", 0, 20);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).id()).isEqualTo(101L);
    }

    @Test
    void updateCampaignAllowsDraftAndRequestedChangesButBlocksApproved() {
        Campaign editable = buildCampaign(201L, campaignManager, CampaignStatus.REQUESTED_CHANGES);
        when(campaignRepository.findById(201L)).thenReturn(Optional.of(editable));
        when(productRepository.findByProductCode(ProductCode.HEALTH)).thenReturn(Optional.of(healthProduct));
        when(campaignRepository.save(any(Campaign.class))).thenAnswer(inv -> inv.getArgument(0));

        CampaignRequest updateReq = new CampaignRequest(
                "Updated Health Drive",
                "Revised copy",
                ProductCode.HEALTH,
                new BigDecimal("200000.00"),
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30)
        );

        CampaignDto updated = campaignService.updateCampaign(cmActor, 201L, updateReq);
        assertThat(updated.name()).isEqualTo("Updated Health Drive");
        assertThat(updated.budget()).isEqualByComparingTo("200000.00");
        verify(auditService).record(eq(10L), eq("CAMPAIGN"), eq(201L), eq("CAMPAIGN_UPDATED"), any(), any());

        Campaign approved = buildCampaign(202L, campaignManager, CampaignStatus.APPROVED);
        when(campaignRepository.findById(202L)).thenReturn(Optional.of(approved));

        assertThatThrownBy(() -> campaignService.updateCampaign(cmActor, 202L, updateReq))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("CAMPAIGN_NOT_EDITABLE"));
    }

    @Test
    void getCampaignThrowsNotFoundWhenMissing() {
        when(campaignRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> campaignService.getCampaign(cmActor, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void completeCampaignTransitionsActiveToCompletedAndAudits() {
        Campaign active = buildCampaign(301L, campaignManager, CampaignStatus.ACTIVE);
        when(campaignRepository.findById(301L)).thenReturn(Optional.of(active));
        when(campaignRepository.save(any(Campaign.class))).thenAnswer(inv -> inv.getArgument(0));

        CampaignDto completed = campaignService.completeCampaign(cmActor, 301L);

        assertThat(completed.status()).isEqualTo(CampaignStatus.COMPLETED);
        assertThat(completed.completedAt()).isNotNull();
        verify(auditService).record(eq(10L), eq("CAMPAIGN"), eq(301L), eq("CAMPAIGN_COMPLETED"), any(), any());
    }

    @Test
    void invalidStateTransitionFromRejectedToActiveThrowsBusinessException() {
        Campaign rejected = buildCampaign(302L, campaignManager, CampaignStatus.REJECTED);
        when(campaignRepository.findById(302L)).thenReturn(Optional.of(rejected));

        assertThatThrownBy(() -> campaignService.activateCampaign(cmActor, 302L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    BusinessException be = (BusinessException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getCode()).isEqualTo("INVALID_CAMPAIGN_TRANSITION");
                });
    }

    private Campaign buildCampaign(Long id, User owner, CampaignStatus status) {
        Campaign c = new Campaign();
        c.setId(id);
        c.setCampaignCode("LF-HLT-2026-101");
        c.setName("Initial Name");
        c.setProduct(healthProduct);
        c.setBudget(new BigDecimal("100000.00"));
        c.setStartDate(LocalDate.of(2026, 5, 1));
        c.setEndDate(LocalDate.of(2026, 5, 31));
        c.setStatus(status);
        c.setCreatedBy(owner);
        return c;
    }
}
