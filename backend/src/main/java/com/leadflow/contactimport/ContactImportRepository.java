package com.leadflow.contactimport;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence access for {@link ContactImport} records.
 */
public interface ContactImportRepository extends JpaRepository<ContactImport, Long> {

    List<ContactImport> findByCampaignIdOrderByCreatedAtDesc(Long campaignId);
}
