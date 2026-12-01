package com.leadflow.recipient;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link RecipientActionToken} records.
 */
public interface RecipientActionTokenRepository extends JpaRepository<RecipientActionToken, Long> {

    Optional<RecipientActionToken> findByTokenHashAndPurpose(String tokenHash, ActionTokenPurpose purpose);
}
