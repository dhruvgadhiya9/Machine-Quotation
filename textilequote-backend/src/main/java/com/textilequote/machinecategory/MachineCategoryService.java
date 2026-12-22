package com.textilequote.machinecategory;

import com.textilequote.audit.AuditService;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.company.CompanyService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MachineCategoryService {

    private final MachineCategoryRepository repository;
    private final AuditService auditService;

    public MachineCategoryService(MachineCategoryRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    public record CategoryRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 40) @Pattern(regexp = "^$|^[A-Za-z0-9_-]+$", message = "Letters, digits, _ and - only") String code,
            @Size(max = 500) String description,
            Integer displayOrder,
            Long version) {
    }

    public record CategoryResponse(Long id, String code, String name, String description, int displayOrder,
                                   RecordStatus status, long version) {
        public static CategoryResponse of(MachineCategory c) {
            return new CategoryResponse(c.getId(), c.getCode(), c.getName(), c.getDescription(), c.getDisplayOrder(),
                    c.getStatus(), c.getVersion());
        }
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(RecordStatus status) {
        return repository.list(SecurityUtils.companyId(), status).stream().map(CategoryResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public MachineCategory find(Long id) {
        return repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Machine category", id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest r) {
        Long companyId = SecurityUtils.companyId();
        String code = r.code() == null || r.code().isBlank()
                ? r.name().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "")
                : r.code().trim().toUpperCase(Locale.ROOT);
        if (code.length() > 40) {
            code = code.substring(0, 40);
        }
        if (repository.existsByCompanyIdAndCodeIgnoreCase(companyId, code)) {
            throw BusinessException.field("code", "Category code already exists");
        }
        if (repository.existsByCompanyIdAndNameIgnoreCase(companyId, r.name().trim())) {
            throw BusinessException.field("name", "A category with this name already exists");
        }
        MachineCategory c = new MachineCategory();
        c.setCompanyId(companyId);
        c.setCode(code);
        c.setName(r.name().trim());
        c.setDescription(r.description());
        c.setDisplayOrder(r.displayOrder() != null ? r.displayOrder() : repository.maxDisplayOrder(companyId) + 10);
        repository.save(c);
        auditService.record("MACHINE_CATEGORY", c.getId(), "CREATED", Map.of("name", c.getName()));
        return CategoryResponse.of(c);
    }

    /** Seeding helper (registration). */
    public MachineCategory seed(Long companyId, String code, String name, int order) {
        MachineCategory c = new MachineCategory();
        c.setCompanyId(companyId);
        c.setCode(code);
        c.setName(name);
        c.setDisplayOrder(order);
        return repository.save(c);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest r) {
        MachineCategory c = find(id);
        CompanyService.checkVersion(r.version(), c.getVersion(), MachineCategory.class);
        if (repository.existsByCompanyIdAndNameIgnoreCaseAndIdNot(c.getCompanyId(), r.name().trim(), c.getId())) {
            throw BusinessException.field("name", "A category with this name already exists");
        }
        c.setName(r.name().trim());
        c.setDescription(r.description());
        if (r.displayOrder() != null) {
            c.setDisplayOrder(r.displayOrder());
        }
        repository.saveAndFlush(c);
        auditService.record("MACHINE_CATEGORY", c.getId(), "UPDATED", Map.of("name", c.getName()));
        return CategoryResponse.of(c);
    }

    @Transactional
    public CategoryResponse setStatus(Long id, RecordStatus status) {
        MachineCategory c = find(id);
        c.setStatus(status);
        auditService.record("MACHINE_CATEGORY", c.getId(), status == RecordStatus.ACTIVE ? "ACTIVATED" : "DEACTIVATED");
        return CategoryResponse.of(c);
    }
}
