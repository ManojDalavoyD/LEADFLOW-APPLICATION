package com.leadflow.contactimport;

import com.leadflow.audit.AuditService;
import com.leadflow.campaign.Campaign;
import com.leadflow.campaign.CampaignRepository;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.contact.CampaignContactDto;
import com.leadflow.contact.Contact;
import com.leadflow.contact.ContactRepository;
import com.leadflow.recipient.CampaignRecipient;
import com.leadflow.recipient.CampaignRecipientRepository;
import com.leadflow.recipient.RecipientStatus;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.security.OwnershipService;
import com.leadflow.storage.StorageService;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Handles campaign CSV file validation, storage via {@link StorageService}, and import batch creation.
 */
@Service
public class ContactImportService {

    public static final List<String> REQUIRED_HEADERS = List.of(
            "full_name",
            "email",
            "phone",
            "age",
            "state",
            "postal_code"
    );

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "text/csv",
            "application/csv",
            "application/vnd.ms-excel",
            "text/plain"
    );

    private static final SecureRandom TOKEN_RANDOM = new SecureRandom();

    private final CampaignRepository campaignRepository;
    private final ContactImportRepository contactImportRepository;
    private final ContactRepository contactRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final UserRepository userRepository;
    private final OwnershipService ownershipService;
    private final StorageService storageService;
    private final AuditService auditService;
    private final CsvRowValidator csvRowValidator;
    private final long maxFileBytes;

    public ContactImportService(
            CampaignRepository campaignRepository,
            ContactImportRepository contactImportRepository,
            ContactRepository contactRepository,
            CampaignRecipientRepository campaignRecipientRepository,
            UserRepository userRepository,
            OwnershipService ownershipService,
            StorageService storageService,
            AuditService auditService,
            CsvRowValidator csvRowValidator,
            @Value("${app.import.max-file-bytes:5242880}") long maxFileBytes
    ) {
        this.campaignRepository = campaignRepository;
        this.contactImportRepository = contactImportRepository;
        this.contactRepository = contactRepository;
        this.campaignRecipientRepository = campaignRecipientRepository;
        this.userRepository = userRepository;
        this.ownershipService = ownershipService;
        this.storageService = storageService;
        this.auditService = auditService;
        this.csvRowValidator = csvRowValidator;
        this.maxFileBytes = maxFileBytes;
    }

    @Transactional
    public ContactImportDto uploadCsv(LeadFlowUserDetails actor, Long campaignId, MultipartFile file) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found"));
        ownershipService.requireCampaignEditAccess(actor, campaign.getCreatedBy().getId());

        validateFileMetadata(file);
        byte[] bytes = readFileBytes(file);
        List<String> headers = parseAndValidateHeaders(bytes);

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "contacts.csv";
        String storedKey = storageService.store("campaigns/" + campaignId, originalName, new ByteArrayInputStream(bytes));

        User uploader = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Uploader account not found"));

        CsvRowValidator.ValidationResult validation = csvRowValidator.validate(bytes);
        List<Map<String, Object>> errorEntries = validation.errors().stream()
                .map(err -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("rowNumber", err.rowNumber());
                    m.put("status", "REJECTED");
                    m.put("errorCode", err.errorCode());
                    m.put("reason", err.reason());
                    m.put("email", err.email());
                    return m;
                })
                .toList();

        Set<String> seenEmailsInFile = new HashSet<>();
        Set<String> seenPhonesInFile = new HashSet<>();
        List<Map<String, Object>> duplicateEntries = new ArrayList<>();
        int acceptedCount = 0;

        for (CsvRowValidator.ValidatedRow row : validation.validRows()) {
            if (!seenEmailsInFile.add(row.normalizedEmail()) || !seenPhonesInFile.add(row.normalizedPhone())) {
                duplicateEntries.add(duplicateEntry(
                        row.rowNumber(),
                        "DUPLICATE_IN_FILE",
                        "Duplicate normalized email or phone within uploaded CSV",
                        row.normalizedEmail(),
                        row.normalizedPhone()
                ));
                continue;
            }

            Optional<Contact> existingContact = contactRepository.findByNormalizedEmailOrNormalizedPhone(
                    row.normalizedEmail(),
                    row.normalizedPhone()
            );
            if (existingContact.isPresent()) {
                duplicateEntries.add(duplicateEntry(
                        row.rowNumber(),
                        "DUPLICATE_IN_DATABASE",
                        "Existing contact found with matching email or phone",
                        row.normalizedEmail(),
                        row.normalizedPhone()
                ));
                continue;
            }

            Contact contact = new Contact();
            contact.setFullName(row.fullName());
            contact.setEmail(row.email());
            contact.setNormalizedEmail(row.normalizedEmail());
            contact.setPhone(row.phone());
            contact.setNormalizedPhone(row.normalizedPhone());
            contact.setAge(row.age());
            contact.setStateCode(row.stateCode());
            contact.setPostalCode(row.postalCode());
            Contact savedContact = contactRepository.save(contact);

            if (!campaignRecipientRepository.existsByCampaignIdAndContactId(campaign.getId(), savedContact.getId())) {
                CampaignRecipient recipient = new CampaignRecipient();
                recipient.setCampaign(campaign);
                recipient.setContact(savedContact);
                recipient.setTokenHash(generateTokenHash());
                recipient.setStatus(RecipientStatus.PENDING);
                recipient.setEmailAddressSnapshot(savedContact.getNormalizedEmail());
                recipient.setTokenExpiresAt(campaign.getEndDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant());
                campaignRecipientRepository.save(recipient);
            }
            acceptedCount++;
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("headers", headers);
        report.put("acceptedCount", acceptedCount);
        report.put("rejectedCount", errorEntries.size());
        report.put("duplicateCount", duplicateEntries.size());
        report.put("errors", errorEntries);
        report.put("duplicates", duplicateEntries);

        ContactImport contactImport = new ContactImport();
        contactImport.setCampaign(campaign);
        contactImport.setUploadedBy(uploader);
        contactImport.setOriginalFileName(originalName);
        contactImport.setStoredFileKey(storedKey);
        contactImport.setTotalRows(validation.totalRows());
        contactImport.setAcceptedCount(acceptedCount);
        contactImport.setRejectedCount(errorEntries.size());
        contactImport.setDuplicateCount(duplicateEntries.size());
        contactImport.setImportStatus(ImportStatus.COMPLETED);
        contactImport.setCompletedAt(Instant.now());
        contactImport.setValidationReport(report);

        ContactImport saved = contactImportRepository.save(contactImport);

        Map<String, Object> auditData = new LinkedHashMap<>();
        auditData.put("campaignId", campaignId);
        auditData.put("originalFileName", originalName);
        auditData.put("storedFileKey", storedKey);
        auditData.put("totalRows", saved.getTotalRows());
        auditData.put("acceptedCount", saved.getAcceptedCount());
        auditData.put("rejectedCount", saved.getRejectedCount());
        auditData.put("duplicateCount", saved.getDuplicateCount());
        auditService.record(actor.getId(), "CONTACT_IMPORT", saved.getId(), "CONTACT_IMPORT_COMPLETED", null, auditData);

        return ContactImportDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<CampaignContactDto> listCampaignContacts(
            LeadFlowUserDetails actor,
            Long campaignId,
            int page,
            int size
    ) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Campaign not found"));
        ownershipService.requireCampaignViewAccess(actor, campaign.getCreatedBy().getId());

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.ASC, "id")
        );
        Page<CampaignRecipient> recipients = campaignRecipientRepository.findByCampaignId(campaignId, pageable);
        return PageResponse.from(recipients.map(CampaignContactDto::from));
    }

    private void validateFileMetadata(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "EMPTY_CSV_FILE", "Uploaded CSV file is empty");
        }
        if (file.getSize() > maxFileBytes) {
            throw new BusinessException(
                    HttpStatus.BAD_REQUEST,
                    "FILE_TOO_LARGE",
                    "CSV file exceeds maximum allowed size of " + maxFileBytes + " bytes"
            );
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.trim().toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_FILE_TYPE", "Only .csv files are supported");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()) {
            String normalizedType = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (!ALLOWED_CONTENT_TYPES.contains(normalizedType)) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_FILE_TYPE", "Unsupported file content type");
            }
        }
    }

    private byte[] readFileBytes(MultipartFile file) {
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length > maxFileBytes) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        "FILE_TOO_LARGE",
                        "CSV file exceeds maximum allowed size of " + maxFileBytes + " bytes"
                );
            }
            return bytes;
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MALFORMED_CSV", "Unable to read uploaded CSV file");
        }
    }

    private List<String> parseAndValidateHeaders(byte[] bytes) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.isBlank()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "MISSING_CSV_HEADERS", "CSV file has no header row");
            }
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }
            List<String> parsed = parseCsvLine(headerLine);
            List<String> normalized = parsed.stream()
                    .map(h -> h.trim().toLowerCase(Locale.ROOT))
                    .toList();

            List<String> missing = REQUIRED_HEADERS.stream()
                    .filter(req -> !normalized.contains(req))
                    .toList();
            if (!missing.isEmpty()) {
                throw new BusinessException(
                        HttpStatus.BAD_REQUEST,
                        "MISSING_CSV_HEADERS",
                        "Missing required CSV headers: " + String.join(", ", missing)
                );
            }
            return normalized;
        } catch (IOException ex) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MALFORMED_CSV", "Malformed CSV header row");
        }
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (inQuotes) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "MALFORMED_CSV", "Malformed CSV: unclosed quote");
        }
        fields.add(current.toString());
        return fields;
    }

    private Map<String, Object> duplicateEntry(
            int rowNumber,
            String errorCode,
            String reason,
            String email,
            String phone
    ) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("rowNumber", rowNumber);
        entry.put("status", "DUPLICATE");
        entry.put("errorCode", errorCode);
        entry.put("reason", reason);
        entry.put("email", email);
        entry.put("phone", phone);
        return entry;
    }

    private String generateTokenHash() {
        byte[] raw = new byte[32];
        TOKEN_RANDOM.nextBytes(raw);
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
