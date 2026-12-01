package com.leadflow.contactimport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IndiaContactValidatorTest {

    private final IndiaContactValidator validator = new IndiaContactValidator();

    @Test
    void normalizesValidIndianMobileNumbersAndRejectsInvalidOnes() {
        assertThat(validator.normalizePhone("9876501001")).contains("+919876501001");
        assertThat(validator.normalizePhone("+91 9876501003")).contains("+919876501003");
        assertThat(validator.normalizePhone("+91-9876501005")).contains("+919876501005");
        assertThat(validator.normalizePhone("09876501006")).contains("+919876501006");

        assertThat(validator.normalizePhone("12345")).isEmpty();
        assertThat(validator.normalizePhone("5123456789")).isEmpty();
        assertThat(validator.normalizePhone("")).isEmpty();
    }

    @Test
    void normalizesIndianStateCodesAndNames() {
        assertThat(validator.normalizeState("ka")).contains("KA");
        assertThat(validator.normalizeState("Karnataka")).contains("KA");
        assertThat(validator.normalizeState("TS")).contains("TS");
        assertThat(validator.normalizeState("Telangana")).contains("TS");
        assertThat(validator.normalizeState("ZZ")).isEmpty();
    }

    @Test
    void validatesSixDigitIndianPinCodes() {
        assertThat(validator.normalizePostalCode("560001")).contains("560001");
        assertThat(validator.normalizePostalCode("5600")).isEmpty();
        assertThat(validator.normalizePostalCode("060001")).isEmpty();
    }
}
