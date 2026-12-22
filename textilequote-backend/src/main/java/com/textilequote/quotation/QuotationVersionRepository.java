package com.textilequote.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuotationVersionRepository extends JpaRepository<QuotationVersion, Long> {

    Optional<QuotationVersion> findByQuotationIdAndVersionNo(Long quotationId, int versionNo);

    List<QuotationVersion> findByQuotationIdOrderByVersionNoDesc(Long quotationId);
}
