package com.textilequote.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuotationDocumentRepository extends JpaRepository<QuotationDocument, Long> {

    Optional<QuotationDocument> findFirstByVersionIdAndDocumentType(Long versionId, QuotationDocument.Type type);

    List<QuotationDocument> findByQuotationIdOrderByCreatedAtDesc(Long quotationId);

    Optional<QuotationDocument> findByShareTokenHash(String hash);
}
