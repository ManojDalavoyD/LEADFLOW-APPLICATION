package com.leadflow.contactimport;

import java.time.Instant;
import java.util.Map;

/**
 * External representation of a CSV contact import batch.
 */
public record ContactImportDto(
        Long id,
        Long campaignId,
        Long uploadedById,
        String uploadedByName,
        String originalFileName,
        String storedFileKey,
        int totalRows,
        int acceptedCount,
        int rejectedCount,
        int duplicateCount,
        ImportStatus importStatus,
        Map<String, Object> validationReport,
        Instant createdAt,
        Instant completedAt
) {
    public static ContactImportDto from(ContactImport contactImport) {
        return new ContactImportDto(
                contactImport.getId(),
                contactImport.getCampaign().getId(),
                contactImport.getUploadedBy().getId(),
                contactImport.getUploadedBy().getFullName(),
                contactImport.getOriginalFileName(),
                contactImport.getStoredFileKey(),
                contactImport.getTotalRows(),
                contactImport.getAcceptedCount(),
                contactImport.getRejectedCount(),
                contactImport.getDuplicateCount(),
                contactImport.getImportStatus(),
                contactImport.getValidationReport(),
                contactImport.getCreatedAt(),
                contactImport.getCompletedAt()
        );
    }
}
