package com.leadflow.recipient;

import com.leadflow.common.BusinessException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cryptographic token generation and SHA-256 hashing for campaign response and unsubscribe links.
 * Raw tokens are returned in memory only and never persisted or logged.
 */
@Service
public class RecipientTokenService {

    private static final int TOKEN_BYTE_LENGTH = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final CampaignRecipientRepository recipientRepository;
    private final RecipientActionTokenRepository actionTokenRepository;

    public RecipientTokenService(
            CampaignRecipientRepository recipientRepository,
            RecipientActionTokenRepository actionTokenRepository
    ) {
        this.recipientRepository = recipientRepository;
        this.actionTokenRepository = actionTokenRepository;
    }

    public GeneratedToken generateToken() {
        byte[] rawBytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(rawBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(rawBytes);
        return new GeneratedToken(rawToken, hashToken(rawToken));
    }

    public String hashToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", "Token is required");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    @Transactional
    public String issueResponseToken(CampaignRecipient recipient, Instant expiresAt) {
        GeneratedToken generated = generateToken();
        recipient.setTokenHash(generated.tokenHash());
        recipient.setTokenExpiresAt(expiresAt);
        recipient.setRevokedAt(null);
        recipientRepository.save(recipient);
        return generated.rawToken();
    }

    @Transactional(readOnly = true)
    public CampaignRecipient validateResponseToken(String rawToken) {
        String tokenHash = hashToken(rawToken);
        CampaignRecipient recipient = recipientRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVALID_TOKEN", "Invalid or unknown token"));

        if (recipient.getRevokedAt() != null) {
            throw new BusinessException(HttpStatus.GONE, "TOKEN_REVOKED", "This campaign link has been revoked");
        }
        if (recipient.getTokenExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.GONE, "TOKEN_EXPIRED", "This campaign link has expired");
        }
        if (recipient.getStatus() == RecipientStatus.UNSUBSCRIBED) {
            throw new BusinessException(HttpStatus.GONE, "RECIPIENT_UNSUBSCRIBED", "Recipient has unsubscribed");
        }
        return recipient;
    }

    @Transactional
    public String issueActionToken(CampaignRecipient recipient, ActionTokenPurpose purpose, Instant expiresAt) {
        GeneratedToken generated = generateToken();
        RecipientActionToken actionToken = new RecipientActionToken();
        actionToken.setRecipient(recipient);
        actionToken.setPurpose(purpose);
        actionToken.setTokenHash(generated.tokenHash());
        actionToken.setExpiresAt(expiresAt);
        actionTokenRepository.save(actionToken);
        return generated.rawToken();
    }

    @Transactional(readOnly = true)
    public RecipientActionToken validateActionToken(String rawToken, ActionTokenPurpose purpose) {
        String tokenHash = hashToken(rawToken);
        RecipientActionToken token = actionTokenRepository.findByTokenHashAndPurpose(tokenHash, purpose)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "INVALID_TOKEN", "Invalid or unknown action token"));

        if (token.getRevokedAt() != null) {
            throw new BusinessException(HttpStatus.GONE, "TOKEN_REVOKED", "This action link has been revoked");
        }
        if (token.getUsedAt() != null) {
            throw new BusinessException(HttpStatus.GONE, "TOKEN_USED", "This action link has already been used");
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw new BusinessException(HttpStatus.GONE, "TOKEN_EXPIRED", "This action link has expired");
        }
        return token;
    }

    public record GeneratedToken(String rawToken, String tokenHash) {
    }
}
