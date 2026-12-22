package com.textilequote.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuotationStatusHistoryRepository extends JpaRepository<QuotationStatusHistory, Long> {

    List<QuotationStatusHistory> findByQuotationIdOrderByCreatedAtAscIdAsc(Long quotationId);
}
