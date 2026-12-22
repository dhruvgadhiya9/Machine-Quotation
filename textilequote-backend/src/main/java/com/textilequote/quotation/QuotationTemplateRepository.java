package com.textilequote.quotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuotationTemplateRepository extends JpaRepository<QuotationTemplate, Long> {

    List<QuotationTemplate> findByCompanyIdOrderByIdAsc(Long companyId);

    Optional<QuotationTemplate> findByCompanyIdAndCode(Long companyId, String code);

    Optional<QuotationTemplate> findByIdAndCompanyId(Long id, Long companyId);
}
