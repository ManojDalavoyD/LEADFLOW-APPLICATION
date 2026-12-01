package com.leadflow.contactimport;

import com.leadflow.common.BusinessException;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Parses and validates individual CSV contact rows independently without failing valid rows.
 */
@Component
public class CsvRowValidator {

    private static final int MAX_NAME_LENGTH = 150;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final RegionalContactValidator regionalValidator;
    private final int minAge;
    private final int maxAge;

    public CsvRowValidator(
            RegionalContactValidator regionalValidator,
            @Value("${app.import.min-age:18}") int minAge,
            @Value("${app.import.max-age:100}") int maxAge
    ) {
        this.regionalValidator = regionalValidator;
        this.minAge = minAge;
        this.maxAge = maxAge;
    }

    public ValidationResult validate(byte[] csvBytes) {
        List<ValidatedRow> validRows = new ArrayList<>();
        List<RowError> errors = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(csvBytes), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                return new ValidationResult(0, validRows, errors);
            }
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            List<String> headers = ContactImportService.parseCsvLine(headerLine).stream()
                    .map(h -> h.trim().toLowerCase(Locale.ROOT))
                    .toList();
            Map<String, Integer> headerIndex = new LinkedHashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                headerIndex.putIfAbsent(headers.get(i), i);
            }

            int rowNumber = 1;
            int totalDataRows = 0;
            String line;
            while ((line = reader.readLine()) != null) {
                rowNumber++;
                if (line.isBlank()) {
                    continue;
                }
                totalDataRows++;
                validateSingleRow(rowNumber, line, headers.size(), headerIndex, validRows, errors);
            }
            return new ValidationResult(totalDataRows, validRows, errors);
        } catch (IOException ex) {
            return new ValidationResult(0, validRows, errors);
        }
    }

    private void validateSingleRow(
            int rowNumber,
            String line,
            int expectedColumns,
            Map<String, Integer> headerIndex,
            List<ValidatedRow> validRows,
            List<RowError> errors
    ) {
        List<String> cells;
        try {
            cells = ContactImportService.parseCsvLine(line);
        } catch (BusinessException ex) {
            errors.add(new RowError(rowNumber, "MALFORMED_ROW", ex.getMessage(), "", "", "", "", "", ""));
            return;
        }

        String rawName = cell(cells, headerIndex.get("full_name"));
        String rawEmail = cell(cells, headerIndex.get("email"));
        String rawPhone = cell(cells, headerIndex.get("phone"));
        String rawAge = cell(cells, headerIndex.get("age"));
        String rawState = cell(cells, headerIndex.get("state"));
        String rawPostal = cell(cells, headerIndex.get("postal_code"));

        if (cells.size() < expectedColumns) {
            errors.add(new RowError(
                    rowNumber,
                    "COLUMN_COUNT_MISMATCH",
                    "Row has fewer columns than header",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        if (rawName.isBlank() || rawName.length() > MAX_NAME_LENGTH) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_FULL_NAME",
                    "Full name is required and must be <= 150 characters",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isEmpty() || normalizedEmail.length() > 255 || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_EMAIL",
                    "Email format is invalid",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        Optional<String> normalizedPhone = regionalValidator.normalizePhone(rawPhone);
        if (normalizedPhone.isEmpty()) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_PHONE",
                    "Phone must be a valid 10-digit Indian mobile number",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        int parsedAge;
        try {
            parsedAge = Integer.parseInt(rawAge.trim());
        } catch (NumberFormatException ex) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_AGE",
                    "Age must be a valid integer",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }
        if (parsedAge < minAge || parsedAge > maxAge) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_AGE",
                    "Age must be between " + minAge + " and " + maxAge,
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        Optional<String> normalizedState = regionalValidator.normalizeState(rawState);
        if (normalizedState.isEmpty()) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_STATE",
                    "Unsupported state code or name: " + rawState,
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        Optional<String> normalizedPostal = regionalValidator.normalizePostalCode(rawPostal);
        if (normalizedPostal.isEmpty()) {
            errors.add(new RowError(
                    rowNumber,
                    "INVALID_POSTAL_CODE",
                    "Postal code must be a valid 6-digit Indian PIN",
                    rawName,
                    rawEmail,
                    rawPhone,
                    rawAge,
                    rawState,
                    rawPostal
            ));
            return;
        }

        validRows.add(new ValidatedRow(
                rowNumber,
                rawName.trim(),
                rawEmail.trim(),
                normalizedEmail,
                rawPhone.trim(),
                normalizedPhone.get(),
                parsedAge,
                normalizedState.get(),
                normalizedPostal.get(),
                rawAge.trim(),
                rawState.trim(),
                rawPostal.trim()
        ));
    }

    private String cell(List<String> cells, Integer index) {
        if (index == null || index < 0 || index >= cells.size()) {
            return "";
        }
        return cells.get(index) == null ? "" : cells.get(index);
    }

    public record ValidatedRow(
            int rowNumber,
            String fullName,
            String email,
            String normalizedEmail,
            String phone,
            String normalizedPhone,
            int age,
            String stateCode,
            String postalCode,
            String rawAge,
            String rawState,
            String rawPostalCode
    ) {
    }

    public record RowError(
            int rowNumber,
            String errorCode,
            String reason,
            String fullName,
            String email,
            String phone,
            String age,
            String state,
            String postalCode
    ) {
    }

    public record ValidationResult(
            int totalRows,
            List<ValidatedRow> validRows,
            List<RowError> errors
    ) {
    }
}
