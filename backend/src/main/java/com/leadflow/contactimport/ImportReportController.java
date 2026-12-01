package com.leadflow.contactimport;

import com.leadflow.security.LeadFlowUserDetails;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for retrieving persisted import validation reports and formula-safe CSV downloads.
 */
@RestController
@RequestMapping("/api/imports/{importId}")
@PreAuthorize("hasAnyRole('ADMIN', 'MARKETING_MANAGER', 'CAMPAIGN_MANAGER')")
public class ImportReportController {

    private static final MediaType TEXT_CSV = MediaType.parseMediaType("text/csv; charset=UTF-8");

    private final ContactImportService contactImportService;

    public ImportReportController(ContactImportService contactImportService) {
        this.contactImportService = contactImportService;
    }

    @GetMapping("/report")
    public ResponseEntity<ContactImportDto> getReport(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long importId
    ) {
        return ResponseEntity.ok(contactImportService.getImportReport(actor, importId));
    }

    @GetMapping("/report/download")
    public ResponseEntity<byte[]> downloadFullReport(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long importId
    ) {
        byte[] csv = contactImportService.downloadImportReportCsv(actor, importId, false);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"import-" + importId + "-report.csv\"")
                .body(csv);
    }

    @GetMapping("/report/rejected/download")
    public ResponseEntity<byte[]> downloadRejectedReport(
            @AuthenticationPrincipal LeadFlowUserDetails actor,
            @PathVariable Long importId
    ) {
        byte[] csv = contactImportService.downloadImportReportCsv(actor, importId, true);
        return ResponseEntity.ok()
                .contentType(TEXT_CSV)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"import-" + importId + "-rejected-report.csv\""
                )
                .body(csv);
    }
}
