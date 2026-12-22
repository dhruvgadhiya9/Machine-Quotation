package com.textilequote.tax;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.company.Company;
import com.textilequote.company.CompanyInitializer;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class TaxRateService implements CompanyInitializer {

    private final TaxRateRepository repository;
    private final AuditService auditService;

    public TaxRateService(TaxRateRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public record TaxRateRequest(
            @NotBlank @Size(max = 60) String name,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal rate,
            @NotNull GstClassification classification,
            @Size(max = 255) String description,
            boolean active) {
    }

    public record TaxRateResponse(Long id, String name, BigDecimal rate, GstClassification classification,
                                  String description, boolean active) {
        static TaxRateResponse of(TaxRate t) {
            return new TaxRateResponse(t.getId(), t.getName(), t.getRate(), t.getClassification(), t.getDescription(),
                    t.isActive());
        }
    }

    /** Seeds the GST slabs applicable at registration time; companies can edit them later. */
    @Override
    public void initialize(Company company) {
        seed(company.getId(), "GST 5%", "5.00", GstClassification.TAXABLE);
        seed(company.getId(), "GST 12%", "12.00", GstClassification.TAXABLE);
        seed(company.getId(), "GST 18%", "18.00", GstClassification.TAXABLE);
        seed(company.getId(), "GST 28%", "28.00", GstClassification.TAXABLE);
        seed(company.getId(), "Nil rated", "0.00", GstClassification.NIL_RATED);
        seed(company.getId(), "Exempt", "0.00", GstClassification.EXEMPT);
    }

    private void seed(Long companyId, String name, String rate, GstClassification classification) {
        TaxRate t = new TaxRate();
        t.setCompanyId(companyId);
        t.setName(name);
        t.setRate(new BigDecimal(rate));
        t.setClassification(classification);
        repository.save(t);
    }

    @Transactional(readOnly = true)
    public List<TaxRateResponse> list() {
        return repository.findByCompanyIdOrderByRateAscNameAsc(SecurityUtils.companyId()).stream()
                .map(TaxRateResponse::of).toList();
    }

    @Transactional
    public TaxRateResponse create(TaxRateRequest r) {
        Long companyId = SecurityUtils.companyId();
        if (repository.existsByCompanyIdAndNameIgnoreCase(companyId, r.name().trim())) {
            throw BusinessException.field("name", "A tax rate with this name already exists");
        }
        TaxRate t = new TaxRate();
        t.setCompanyId(companyId);
        apply(t, r);
        repository.save(t);
        auditService.record("TAX_RATE", t.getId(), "CREATED", Map.of("name", t.getName(), "rate", t.getRate()));
        return TaxRateResponse.of(t);
    }

    @Transactional
    public TaxRateResponse update(Long id, TaxRateRequest r) {
        TaxRate t = repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Tax rate", id));
        apply(t, r);
        auditService.record("TAX_RATE", t.getId(), "UPDATED", Map.of("rate", t.getRate(), "active", t.isActive()));
        return TaxRateResponse.of(t);
    }

    private static void apply(TaxRate t, TaxRateRequest r) {
        t.setName(r.name().trim());
        t.setClassification(r.classification());
        t.setRate(r.classification().carriesRate() ? r.rate() : BigDecimal.ZERO.setScale(2));
        t.setDescription(r.description());
        t.setActive(r.active());
    }
}
