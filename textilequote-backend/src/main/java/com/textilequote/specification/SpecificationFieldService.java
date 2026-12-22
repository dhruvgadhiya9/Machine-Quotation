package com.textilequote.specification;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.machinecategory.MachineCategory;
import com.textilequote.machinecategory.MachineCategoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class SpecificationFieldService {

    private final SpecificationFieldRepository repository;
    private final MachineCategoryService categoryService;
    private final SpecificationValidator validator;
    private final AuditService auditService;

    public SpecificationFieldService(SpecificationFieldRepository repository, MachineCategoryService categoryService,
                                     SpecificationValidator validator, AuditService auditService) {
        this.repository = repository;
        this.categoryService = categoryService;
        this.validator = validator;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<SpecificationField> fieldsOf(Long categoryId) {
        return repository.findByCompanyIdAndCategoryIdOrderByDisplayOrderAscIdAsc(SecurityUtils.companyId(), categoryId);
    }

    @Transactional(readOnly = true)
    public List<SpecificationDtos.FieldResponse> list(Long categoryId) {
        categoryService.find(categoryId);
        return fieldsOf(categoryId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public SpecificationDtos.FieldResponse create(Long categoryId, SpecificationDtos.FieldRequest r) {
        MachineCategory category = categoryService.find(categoryId);
        String key = r.fieldKey() == null || r.fieldKey().isBlank() ? keyFromLabel(r.label()) : r.fieldKey();
        if (repository.existsByCategoryIdAndFieldKey(category.getId(), key)) {
            throw BusinessException.field("fieldKey", "A field with key '" + key + "' already exists in this category");
        }
        SpecificationField f = new SpecificationField();
        f.setCompanyId(category.getCompanyId());
        f.setCategoryId(category.getId());
        f.setFieldKey(key);
        f.setDisplayOrder(r.displayOrder() != null ? r.displayOrder() : repository.maxDisplayOrder(category.getId()) + 10);
        apply(f, r);
        repository.save(f);
        auditService.record("SPECIFICATION_FIELD", f.getId(), "CREATED",
                Map.of("categoryId", categoryId, "key", key, "type", r.fieldType()));
        return toResponse(f);
    }

    /** Create without auditing/security context, used when seeding sample categories at registration. */
    public void seed(Long companyId, Long categoryId, int order, String key, String label,
                     SpecificationField.Type type, String unit, boolean required, List<String> options) {
        SpecificationField f = new SpecificationField();
        f.setCompanyId(companyId);
        f.setCategoryId(categoryId);
        f.setFieldKey(key);
        f.setLabel(label);
        f.setFieldType(type);
        f.setUnit(unit);
        f.setRequired(required);
        f.setOptionsJson(validator.optionsJson(options));
        f.setDisplayOrder(order);
        repository.save(f);
    }

    @Transactional
    public SpecificationDtos.FieldResponse update(Long fieldId, SpecificationDtos.FieldRequest r) {
        SpecificationField f = find(fieldId);
        if (r.fieldKey() != null && !r.fieldKey().isBlank() && !r.fieldKey().equals(f.getFieldKey())) {
            throw BusinessException.field("fieldKey", "The field key cannot be changed once created");
        }
        if (r.fieldType() != f.getFieldType() && repository.countValues(f.getId()) > 0) {
            throw BusinessException.field("fieldType",
                    "The type cannot change because machines already have values for this field");
        }
        if (r.displayOrder() != null) {
            f.setDisplayOrder(r.displayOrder());
        }
        apply(f, r);
        auditService.record("SPECIFICATION_FIELD", f.getId(), "UPDATED", Map.of("key", f.getFieldKey()));
        return toResponse(f);
    }

    /** Deletes an unused field; a field with stored values is deactivated instead, keeping history intact. */
    @Transactional
    public SpecificationDtos.DeleteResult delete(Long fieldId) {
        SpecificationField f = find(fieldId);
        if (repository.countValues(f.getId()) > 0) {
            f.setActive(false);
            auditService.record("SPECIFICATION_FIELD", f.getId(), "DEACTIVATED", Map.of("key", f.getFieldKey()));
            return new SpecificationDtos.DeleteResult(false, true,
                    "Machines use this field, so it was deactivated instead of deleted");
        }
        repository.delete(f);
        auditService.record("SPECIFICATION_FIELD", fieldId, "DELETED", Map.of("key", f.getFieldKey()));
        return new SpecificationDtos.DeleteResult(true, false, "Field deleted");
    }

    @Transactional
    public List<SpecificationDtos.FieldResponse> reorder(Long categoryId, List<Long> fieldIds) {
        categoryService.find(categoryId);
        List<SpecificationField> fields = fieldsOf(categoryId);
        if (fields.size() != fieldIds.size() || !fields.stream().map(SpecificationField::getId).toList()
                .containsAll(fieldIds)) {
            throw BusinessException.field("fieldIds", "Provide every field of the category exactly once");
        }
        for (SpecificationField f : fields) {
            f.setDisplayOrder((fieldIds.indexOf(f.getId()) + 1) * 10);
        }
        return fields.stream().sorted(java.util.Comparator.comparingInt(SpecificationField::getDisplayOrder))
                .map(this::toResponse).toList();
    }

    private SpecificationField find(Long id) {
        return repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Specification field", id));
    }

    private void apply(SpecificationField f, SpecificationDtos.FieldRequest r) {
        f.setLabel(r.label().trim());
        f.setFieldType(r.fieldType());
        f.setUnit(r.unit() == null || r.unit().isBlank() ? null : r.unit().trim());
        f.setRequired(r.required());
        if (r.showInPdf() != null) {
            f.setShowInPdf(r.showInPdf());
        }
        if (r.active() != null) {
            f.setActive(r.active());
        }
        if (r.fieldType() == SpecificationField.Type.DROPDOWN) {
            if (r.options() == null || r.options().isEmpty()) {
                throw BusinessException.field("options", "Dropdown fields need at least one option");
            }
            f.setOptionsJson(validator.optionsJson(r.options()));
        } else {
            f.setOptionsJson(null);
        }
        String def = r.defaultValue() == null || r.defaultValue().isBlank() ? null : r.defaultValue().trim();
        f.setDefaultValue(def == null ? null : validator.normalize(f, def));
    }

    SpecificationDtos.FieldResponse toResponse(SpecificationField f) {
        return new SpecificationDtos.FieldResponse(f.getId(), f.getCategoryId(), f.getFieldKey(), f.getLabel(),
                f.getFieldType(), f.getUnit(), f.isRequired(), f.getDefaultValue(), validator.options(f),
                f.getDisplayOrder(), f.isShowInPdf(), f.isActive());
    }

    static String keyFromLabel(String label) {
        String key = label.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (key.isEmpty() || !Character.isLetter(key.charAt(0))) {
            key = "f_" + key;
        }
        return key.length() > 60 ? key.substring(0, 60) : key;
    }
}
