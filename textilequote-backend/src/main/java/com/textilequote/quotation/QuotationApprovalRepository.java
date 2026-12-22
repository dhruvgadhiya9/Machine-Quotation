package com.textilequote.quotation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuotationApprovalRepository extends JpaRepository<QuotationApproval, Long> {

    Optional<QuotationApproval> findByIdAndCompanyId(Long id, Long companyId);

    Optional<QuotationApproval> findFirstByQuotationIdAndStatus(Long quotationId, QuotationApproval.Status status);

    List<QuotationApproval> findByQuotationIdOrderByCreatedAtDescIdDesc(Long quotationId);

    Page<QuotationApproval> findByCompanyIdAndStatus(Long companyId, QuotationApproval.Status status, Pageable pageable);

    Page<QuotationApproval> findByCompanyId(Long companyId, Pageable pageable);
}
