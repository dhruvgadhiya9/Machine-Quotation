package com.textilequote.quotation;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.company.Company;
import com.textilequote.company.CompanyInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class QuotationTemplateService implements CompanyInitializer {

    private final QuotationTemplateRepository repository;
    private final AuditService auditService;

    public QuotationTemplateService(QuotationTemplateRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Override
    public void initialize(Company company) {
        seed(company.getId(), QuotationTemplate.STANDARD, "Standard quotation",
                "Customer, machines with key specifications, prices, GST and terms", "#1f4e79", true, true);
        seed(company.getId(), QuotationTemplate.DETAILED, "Detailed technical quotation",
                "Full specifications, images and accessories for each machine", "#0b6e4f", true, true);
        seed(company.getId(), QuotationTemplate.EXPORT, "Export quotation",
                "Export / SEZ format with supply type and currency details", "#7a3e00", false, true);
    }

    private void seed(Long companyId, String code, String name, String description, String color, boolean images,
                      boolean specs) {
        QuotationTemplate t = new QuotationTemplate();
        t.setCompanyId(companyId);
        t.setCode(code);
        t.setName(name);
        t.setDescription(description);
        t.setAccentColor(color);
        t.setShowImages(images);
        t.setShowSpecs(specs);
        repository.save(t);
    }

    @Transactional(readOnly = true)
    public List<QuotationDtos.TemplateResponse> list() {
        return repository.findByCompanyIdOrderByIdAsc(SecurityUtils.companyId()).stream().map(QuotationTemplateService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public QuotationTemplate byCode(Long companyId, String code) {
        return repository.findByCompanyIdAndCode(companyId, code)
                .or(() -> repository.findByCompanyIdAndCode(companyId, QuotationTemplate.STANDARD))
                .orElseThrow(() -> new NotFoundException("Quotation template " + code));
    }

    @Transactional
    public QuotationDtos.TemplateResponse update(Long id, QuotationDtos.TemplateRequest r) {
        QuotationTemplate t = repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Quotation template", id));
        t.setName(r.name().trim());
        t.setDescription(r.description());
        t.setAccentColor(r.accentColor());
        t.setShowImages(r.showImages());
        t.setShowSpecs(r.showSpecs());
        t.setShowBank(r.showBank());
        t.setShowHsn(r.showHsn());
        t.setFooterText(r.footerText());
        t.setActive(r.active());
        auditService.record("QUOTATION_TEMPLATE", t.getId(), "UPDATED", Map.of("code", t.getCode()));
        return toResponse(t);
    }

    static QuotationDtos.TemplateResponse toResponse(QuotationTemplate t) {
        return new QuotationDtos.TemplateResponse(t.getId(), t.getCode(), t.getName(), t.getDescription(),
                t.getAccentColor(), t.isShowImages(), t.isShowSpecs(), t.isShowBank(), t.isShowHsn(),
                t.getFooterText(), t.isActive());
    }
}
