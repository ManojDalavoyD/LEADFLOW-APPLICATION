package com.leadflow.contactimport;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * India-specific mobile, state/UT, and 6-digit PIN code validator and normalizer.
 */
@Component
public class IndiaContactValidator implements RegionalContactValidator {

    private static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern INDIAN_PIN_PATTERN = Pattern.compile("^[1-9][0-9]{5}$");

    private static final Map<String, String> STATE_ALIASES = Map.ofEntries(
            Map.entry("AP", "AP"), Map.entry("ANDHRA PRADESH", "AP"),
            Map.entry("AR", "AR"), Map.entry("ARUNACHAL PRADESH", "AR"),
            Map.entry("AS", "AS"), Map.entry("ASSAM", "AS"),
            Map.entry("BR", "BR"), Map.entry("BIHAR", "BR"),
            Map.entry("CG", "CG"), Map.entry("CHHATTISGARH", "CG"),
            Map.entry("GA", "GA"), Map.entry("GOA", "GA"),
            Map.entry("GJ", "GJ"), Map.entry("GUJARAT", "GJ"),
            Map.entry("HR", "HR"), Map.entry("HARYANA", "HR"),
            Map.entry("HP", "HP"), Map.entry("HIMACHAL PRADESH", "HP"),
            Map.entry("JH", "JH"), Map.entry("JHARKHAND", "JH"),
            Map.entry("KA", "KA"), Map.entry("KARNATAKA", "KA"),
            Map.entry("KL", "KL"), Map.entry("KERALA", "KL"),
            Map.entry("MP", "MP"), Map.entry("MADHYA PRADESH", "MP"),
            Map.entry("MH", "MH"), Map.entry("MAHARASHTRA", "MH"),
            Map.entry("MN", "MN"), Map.entry("MANIPUR", "MN"),
            Map.entry("ML", "ML"), Map.entry("MEGHALAYA", "ML"),
            Map.entry("MZ", "MZ"), Map.entry("MIZORAM", "MZ"),
            Map.entry("NL", "NL"), Map.entry("NAGALAND", "NL"),
            Map.entry("OD", "OD"), Map.entry("OR", "OD"), Map.entry("ODISHA", "OD"),
            Map.entry("PB", "PB"), Map.entry("PUNJAB", "PB"),
            Map.entry("RJ", "RJ"), Map.entry("RAJASTHAN", "RJ"),
            Map.entry("SK", "SK"), Map.entry("SIKKIM", "SK"),
            Map.entry("TN", "TN"), Map.entry("TAMIL NADU", "TN"),
            Map.entry("TS", "TS"), Map.entry("TG", "TS"), Map.entry("TELANGANA", "TS"),
            Map.entry("TR", "TR"), Map.entry("TRIPURA", "TR"),
            Map.entry("UP", "UP"), Map.entry("UTTAR PRADESH", "UP"),
            Map.entry("UK", "UK"), Map.entry("UTTARAKHAND", "UK"),
            Map.entry("WB", "WB"), Map.entry("WEST BENGAL", "WB"),
            Map.entry("DL", "DL"), Map.entry("DELHI", "DL"), Map.entry("NEW DELHI", "DL"),
            Map.entry("CH", "CH"), Map.entry("CHANDIGARH", "CH"),
            Map.entry("PY", "PY"), Map.entry("PUDUCHERRY", "PY"),
            Map.entry("JK", "JK"), Map.entry("JAMMU AND KASHMIR", "JK"),
            Map.entry("LA", "LA"), Map.entry("LADAKH", "LA")
    );

    @Override
    public Optional<String> normalizePhone(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return Optional.empty();
        }
        String digits = rawPhone.replaceAll("[\\s\\-()]", "");
        if (digits.startsWith("+91")) {
            digits = digits.substring(3);
        } else if (digits.startsWith("91") && digits.length() == 12) {
            digits = digits.substring(2);
        } else if (digits.startsWith("0") && digits.length() == 11) {
            digits = digits.substring(1);
        }
        if (!INDIAN_MOBILE_PATTERN.matcher(digits).matches()) {
            return Optional.empty();
        }
        return Optional.of("+91" + digits);
    }

    @Override
    public Optional<String> normalizeState(String rawState) {
        if (rawState == null || rawState.isBlank()) {
            return Optional.empty();
        }
        String key = rawState.trim().replaceAll("\\s+", " ").toUpperCase(Locale.ROOT);
        return Optional.ofNullable(STATE_ALIASES.get(key));
    }

    @Override
    public Optional<String> normalizePostalCode(String rawPostalCode) {
        if (rawPostalCode == null || rawPostalCode.isBlank()) {
            return Optional.empty();
        }
        String trimmed = rawPostalCode.trim();
        if (!INDIAN_PIN_PATTERN.matcher(trimmed).matches()) {
            return Optional.empty();
        }
        return Optional.of(trimmed);
    }
}
