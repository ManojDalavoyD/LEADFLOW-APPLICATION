package com.leadflow.recipient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.leadflow.common.BusinessException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RecipientTokenServiceTest {

    @Mock
    private CampaignRecipientRepository recipientRepository;

    @Mock
    private RecipientActionTokenRepository actionTokenRepository;

    private RecipientTokenService tokenService;

    @BeforeEach
    void setUp() {
        tokenService = new RecipientTokenService(recipientRepository, actionTokenRepository);
    }

    @Test
    void generatesDistinctUrlSafeTokensAndStoresOnlySha256Hash() {
        CampaignRecipient first = new CampaignRecipient();
        first.setId(1L);
        CampaignRecipient second = new CampaignRecipient();
        second.setId(2L);

        when(recipientRepository.save(any(CampaignRecipient.class))).thenAnswer(inv -> inv.getArgument(0));

        Instant expiresAt = Instant.now().plus(7, ChronoUnit.DAYS);
        String rawOne = tokenService.issueResponseToken(first, expiresAt);
        String rawTwo = tokenService.issueResponseToken(second, expiresAt);

        assertThat(rawOne).isNotBlank().hasSizeGreaterThanOrEqualTo(43);
        assertThat(rawTwo).isNotBlank().isNotEqualTo(rawOne);
        assertThat(first.getTokenHash()).hasSize(64).isNotEqualTo(rawOne);
        assertThat(second.getTokenHash()).hasSize(64).isNotEqualTo(first.getTokenHash());
        assertThat(tokenService.hashToken(rawOne)).isEqualTo(first.getTokenHash());
    }

    @Test
    void enforcesExpiryRevocationAndUnsubscribeForResponseTokens() {
        CampaignRecipient recipient = new CampaignRecipient();
        recipient.setId(10L);
        recipient.setStatus(RecipientStatus.DELIVERED);
        recipient.setTokenExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
        String hash = tokenService.hashToken("valid-raw-token");
        recipient.setTokenHash(hash);

        when(recipientRepository.findByTokenHash(hash)).thenReturn(Optional.of(recipient));
        assertThat(tokenService.validateResponseToken("valid-raw-token")).isSameAs(recipient);

        // Revoked
        recipient.setRevokedAt(Instant.now());
        assertThatThrownBy(() -> tokenService.validateResponseToken("valid-raw-token"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("TOKEN_REVOKED"));

        // Expired
        recipient.setRevokedAt(null);
        recipient.setTokenExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        assertThatThrownBy(() -> tokenService.validateResponseToken("valid-raw-token"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("TOKEN_EXPIRED"));

        // Unsubscribed
        recipient.setTokenExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
        recipient.setStatus(RecipientStatus.UNSUBSCRIBED);
        assertThatThrownBy(() -> tokenService.validateResponseToken("valid-raw-token"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("RECIPIENT_UNSUBSCRIBED"));
    }

    @Test
    void issuesAndValidatesUnsubscribeActionTokens() {
        CampaignRecipient recipient = new CampaignRecipient();
        recipient.setId(20L);
        when(actionTokenRepository.save(any(RecipientActionToken.class))).thenAnswer(inv -> inv.getArgument(0));

        String rawActionToken = tokenService.issueActionToken(
                recipient,
                ActionTokenPurpose.UNSUBSCRIBE,
                Instant.now().plus(30, ChronoUnit.DAYS)
        );
        String hash = tokenService.hashToken(rawActionToken);

        RecipientActionToken saved = new RecipientActionToken();
        saved.setRecipient(recipient);
        saved.setPurpose(ActionTokenPurpose.UNSUBSCRIBE);
        saved.setTokenHash(hash);
        saved.setExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));

        when(actionTokenRepository.findByTokenHashAndPurpose(hash, ActionTokenPurpose.UNSUBSCRIBE))
                .thenReturn(Optional.of(saved));

        assertThat(tokenService.validateActionToken(rawActionToken, ActionTokenPurpose.UNSUBSCRIBE)).isSameAs(saved);

        saved.setUsedAt(Instant.now());
        assertThatThrownBy(() -> tokenService.validateActionToken(rawActionToken, ActionTokenPurpose.UNSUBSCRIBE))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("TOKEN_USED"));
    }
}
