package com.leadflow.contact;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence and normalized duplicate lookup for {@link Contact} records.
 */
public interface ContactRepository extends JpaRepository<Contact, Long> {

    Optional<Contact> findByNormalizedEmailOrNormalizedPhone(String normalizedEmail, String normalizedPhone);
}
