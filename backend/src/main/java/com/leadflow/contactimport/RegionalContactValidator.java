package com.leadflow.contactimport;

import java.util.Optional;

/**
 * Country-isolated validation and normalization contract for regional contact fields.
 */
public interface RegionalContactValidator {

    Optional<String> normalizePhone(String rawPhone);

    Optional<String> normalizeState(String rawState);

    Optional<String> normalizePostalCode(String rawPostalCode);
}
