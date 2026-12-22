package com.textilequote.machine;

import com.textilequote.accessory.Accessory;
import com.textilequote.accessory.AccessoryRepository;
import com.textilequote.audit.AuditService;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.sequence.DocumentSequenceService;
import com.textilequote.company.CompanyService;
import com.textilequote.file.FileCategory;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.machinecategory.MachineCategory;
import com.textilequote.machinecategory.MachineCategoryService;
import com.textilequote.specification.SpecificationField;
import com.textilequote.specification.SpecificationFieldService;
import com.textilequote.specification.SpecificationValidator;
import com.textilequote.tax.GstClassification;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MachineService {

    private static final Set<String> SORTABLE = Set.of("name", "machineCode", "standardPrice", "brand", "updatedAt",
            "createdAt");
    private static final int MAX_IMAGES = 20;

    private final MachineRepository repository;
    private final MachineCategoryService categoryService;
    private final SpecificationFieldService fieldService;
    private final SpecificationValidator validator;
    private final AccessoryRepository accessoryRepository;
    private final FileService fileService;
    private final DocumentSequenceService sequenceService;
    private final MachineMapper mapper;
    private final AuditService auditService;
    private final ObjectProvider<MachineUsageChecker> usageCheckers;

    public MachineService(MachineRepository repository, MachineCategoryService categoryService,
                          SpecificationFieldService fieldService, SpecificationValidator validator,
                          AccessoryRepository accessoryRepository, FileService fileService,
                          DocumentSequenceService sequenceService, MachineMapper mapper, AuditService auditService,
                          ObjectProvider<MachineUsageChecker> usageCheckers) {
        this.repository = repository;
        this.categoryService = categoryService;
        this.fieldService = fieldService;
        this.validator = validator;
        this.accessoryRepository = accessoryRepository;
        this.fileService = fileService;
        this.sequenceService = sequenceService;
        this.mapper = mapper;
        this.auditService = auditService;
        this.usageCheckers = usageCheckers;
    }

    @Transactional(readOnly = true)
    public PageResponse<MachineDtos.MachineSummary> search(String q, RecordStatus status, Long categoryId, String brand,
                                                           int page, int size, String sort) {
        var pageable = PageRequests.of(page, size, sort, SORTABLE, "updatedAt");
        var result = repository.search(SecurityUtils.companyId(), blank(q), status, categoryId, blank(brand), pageable);
        List<MachineDtos.MachineSummary> mapped = mapper.toSummaries(result.getContent());
        return new PageResponse<>(mapped, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<String> brands() {
        return repository.brands(SecurityUtils.companyId());
    }

    @Transactional(readOnly = true)
    public Machine find(Long id) {
        return repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Machine", id));
    }

    @Transactional(readOnly = true)
    public MachineDtos.MachineResponse get(Long id) {
        return mapper.toResponse(find(id));
    }

    @Transactional
    public MachineDtos.MachineResponse create(MachineDtos.MachineRequest r) {
        CurrentUser user = SecurityUtils.current();
        Machine m = new Machine();
        m.setCompanyId(user.companyId());
        m.setCreatedBy(user.userId());
        String code = blank(r.machineCode());
        if (code == null) {
            code = "M-%05d".formatted(sequenceService.next(user.companyId(), "MACHINE", 0, 1));
        } else if (repository.existsByCompanyIdAndMachineCodeIgnoreCase(user.companyId(), code)) {
            throw BusinessException.field("machineCode", "Machine code is already used");
        }
        m.setMachineCode(code.toUpperCase(Locale.ROOT));
        apply(m, r, true);
        repository.save(m);
        auditService.record("MACHINE", m.getId(), "CREATED", Map.of("code", m.getMachineCode(), "name", m.getName()));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse update(Long id, MachineDtos.MachineRequest r) {
        Machine m = find(id);
        CompanyService.checkVersion(r.version(), m.getVersion(), Machine.class);
        String code = blank(r.machineCode());
        if (code != null && !code.equalsIgnoreCase(m.getMachineCode())) {
            if (repository.existsByCompanyIdAndMachineCodeIgnoreCase(m.getCompanyId(), code)) {
                throw BusinessException.field("machineCode", "Machine code is already used");
            }
            m.setMachineCode(code.toUpperCase(Locale.ROOT));
        }
        BigDecimal oldPrice = m.getStandardPrice();
        apply(m, r, false);
        repository.saveAndFlush(m);
        Map<String, Object> details = new HashMap<>();
        if (oldPrice.compareTo(m.getStandardPrice()) != 0) {
            details.put("oldPrice", oldPrice);
            details.put("newPrice", m.getStandardPrice());
        }
        auditService.record("MACHINE", m.getId(), "UPDATED", details);
        return mapper.toResponse(m);
    }

    /** Copies a machine (fields, specifications, accessories, images) under a new code. */
    @Transactional
    public MachineDtos.MachineResponse duplicate(Long id) {
        Machine src = find(id);
        Machine m = new Machine();
        m.setCompanyId(src.getCompanyId());
        m.setCreatedBy(SecurityUtils.current().userId());
        String base = src.getMachineCode() + "-COPY";
        String code = base;
        for (int i = 2; repository.existsByCompanyIdAndMachineCodeIgnoreCase(src.getCompanyId(), code); i++) {
            code = base + i;
        }
        m.setMachineCode(code.length() > 40 ? code.substring(code.length() - 40) : code);
        m.setName(src.getName() + " (Copy)");
        m.setCategory(src.getCategory());
        m.setBrand(src.getBrand());
        m.setManufacturer(src.getManufacturer());
        m.setModelNumber(src.getModelNumber());
        m.setDescription(src.getDescription());
        m.setStandardPrice(src.getStandardPrice());
        m.setCurrency(src.getCurrency());
        m.setPricingType(src.getPricingType());
        m.setHsnCode(src.getHsnCode());
        m.setGstClassification(src.getGstClassification());
        m.setGstRate(src.getGstRate());
        m.setUnit(src.getUnit());
        m.setWarrantyPeriod(src.getWarrantyPeriod());
        m.setWarrantyUnit(src.getWarrantyUnit());
        m.setDefaultPaymentTerms(src.getDefaultPaymentTerms());
        m.setDefaultDeliveryTerms(src.getDefaultDeliveryTerms());
        m.setStatus(RecordStatus.INACTIVE);
        m.getAccessories().addAll(src.getAccessories());
        for (MachineSpecification s : src.getSpecifications()) {
            MachineSpecification copy = new MachineSpecification();
            copy.setCompanyId(m.getCompanyId());
            copy.setMachine(m);
            copy.setField(s.getField());
            copy.setValue(s.getValue());
            m.getSpecifications().add(copy);
        }
        for (MachineImage i : src.getImages()) {
            MachineImage copy = new MachineImage();
            copy.setCompanyId(m.getCompanyId());
            copy.setMachine(m);
            copy.setFileId(i.getFileId());
            copy.setCaption(i.getCaption());
            copy.setPrimary(i.isPrimary());
            copy.setDisplayOrder(i.getDisplayOrder());
            m.getImages().add(copy);
        }
        repository.save(m);
        auditService.record("MACHINE", m.getId(), "DUPLICATED", Map.of("sourceId", src.getId()));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse setStatus(Long id, RecordStatus status) {
        Machine m = find(id);
        if (status == RecordStatus.ACTIVE && m.getCategory().getStatus() != RecordStatus.ACTIVE) {
            throw new BusinessException("Activate the machine's category first");
        }
        m.setStatus(status);
        auditService.record("MACHINE", m.getId(), status == RecordStatus.ACTIVE ? "ACTIVATED" : "DEACTIVATED");
        return mapper.toResponse(m);
    }

    /** Physically deletes a machine that has never been quoted; quoted machines can only be deactivated. */
    @Transactional
    public void delete(Long id) {
        Machine m = find(id);
        boolean used = usageCheckers.stream().anyMatch(c -> c.isMachineUsed(m.getId()));
        if (used) {
            throw BusinessException.conflict("This machine is used in quotations and cannot be deleted. Deactivate it instead.");
        }
        repository.delete(m);
        auditService.record("MACHINE", id, "DELETED", Map.of("code", m.getMachineCode()));
    }

    // --- images ---------------------------------------------------------------------------------

    @Transactional
    public MachineDtos.MachineResponse addImages(Long id, List<MultipartFile> uploads) {
        Machine m = find(id);
        if (uploads == null || uploads.isEmpty()) {
            throw BusinessException.field("files", "Select at least one image");
        }
        if (m.getImages().size() + uploads.size() > MAX_IMAGES) {
            throw new BusinessException("A machine can have at most " + MAX_IMAGES + " images");
        }
        int order = m.getImages().stream().mapToInt(MachineImage::getDisplayOrder).max().orElse(0);
        for (MultipartFile upload : uploads) {
            StoredFile file = fileService.upload(upload, FileCategory.MACHINE_IMAGE);
            MachineImage image = new MachineImage();
            image.setCompanyId(m.getCompanyId());
            image.setMachine(m);
            image.setFileId(file.getId());
            image.setDisplayOrder(order += 10);
            image.setPrimary(m.getImages().isEmpty());
            m.getImages().add(image);
        }
        repository.flush();
        auditService.record("MACHINE", m.getId(), "IMAGES_ADDED", Map.of("count", uploads.size()));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse setPrimaryImage(Long id, Long imageId) {
        Machine m = find(id);
        MachineImage target = image(m, imageId);
        m.getImages().forEach(i -> i.setPrimary(i == target));
        auditService.record("MACHINE", m.getId(), "PRIMARY_IMAGE_SET", Map.of("imageId", imageId));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse reorderImages(Long id, List<Long> imageIds) {
        Machine m = find(id);
        Set<Long> existing = m.getImages().stream().map(MachineImage::getId).collect(Collectors.toSet());
        if (existing.size() != imageIds.size() || !existing.equals(new HashSet<>(imageIds))) {
            throw BusinessException.field("imageIds", "Provide every image of the machine exactly once");
        }
        m.getImages().forEach(i -> i.setDisplayOrder((imageIds.indexOf(i.getId()) + 1) * 10));
        m.getImages().sort(java.util.Comparator.comparingInt(MachineImage::getDisplayOrder));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse removeImage(Long id, Long imageId) {
        Machine m = find(id);
        MachineImage target = image(m, imageId);
        m.getImages().remove(target);
        if (target.isPrimary() && !m.getImages().isEmpty()) {
            m.getImages().getFirst().setPrimary(true);
        }
        auditService.record("MACHINE", m.getId(), "IMAGE_REMOVED", Map.of("imageId", imageId));
        return mapper.toResponse(m);
    }

    private static MachineImage image(Machine m, Long imageId) {
        return m.getImages().stream().filter(i -> i.getId().equals(imageId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Image", imageId));
    }

    // --- documents ------------------------------------------------------------------------------

    @Transactional
    public MachineDtos.MachineResponse addDocument(Long id, MultipartFile upload, MachineDocument.Type type, String title) {
        Machine m = find(id);
        StoredFile file = fileService.upload(upload, FileCategory.MACHINE_DOCUMENT);
        MachineDocument doc = new MachineDocument();
        doc.setCompanyId(m.getCompanyId());
        doc.setMachine(m);
        doc.setFileId(file.getId());
        doc.setDocumentType(type == null ? MachineDocument.Type.OTHER : type);
        String t = title == null || title.isBlank() ? file.getOriginalName() : title.trim();
        doc.setTitle(t.length() > 200 ? t.substring(0, 200) : t);
        m.getDocuments().add(doc);
        repository.flush();
        auditService.record("MACHINE", m.getId(), "DOCUMENT_ADDED", Map.of("title", doc.getTitle()));
        return mapper.toResponse(m);
    }

    @Transactional
    public MachineDtos.MachineResponse removeDocument(Long id, Long documentId) {
        Machine m = find(id);
        if (!m.getDocuments().removeIf(d -> d.getId().equals(documentId))) {
            throw new NotFoundException("Document", documentId);
        }
        auditService.record("MACHINE", m.getId(), "DOCUMENT_REMOVED", Map.of("documentId", documentId));
        return mapper.toResponse(m);
    }

    // --- helpers --------------------------------------------------------------------------------

    private void apply(Machine m, MachineDtos.MachineRequest r, boolean creating) {
        MachineCategory category = categoryService.find(r.categoryId());
        boolean categoryChanged = m.getCategory() == null || !m.getCategory().getId().equals(category.getId());
        if (categoryChanged && category.getStatus() != RecordStatus.ACTIVE) {
            throw BusinessException.field("categoryId", "The selected category is inactive");
        }
        m.setCategory(category);
        m.setName(r.name().trim());
        m.setBrand(blank(r.brand()));
        m.setManufacturer(blank(r.manufacturer()));
        m.setModelNumber(blank(r.modelNumber()));
        m.setDescription(blank(r.description()));
        m.setStandardPrice(r.standardPrice());
        m.setCurrency(blank(r.currency()) != null ? r.currency() : "INR");
        m.setPricingType(r.pricingType());
        m.setHsnCode(blank(r.hsnCode()));
        m.setGstClassification(r.gstClassification());
        m.setGstRate(r.gstClassification().carriesRate() ? r.gstRate() : BigDecimal.ZERO);
        if (r.gstClassification() == GstClassification.TAXABLE && r.gstRate().signum() == 0) {
            throw BusinessException.field("gstRate", "Taxable machines need a GST rate above 0");
        }
        m.setUnit(blank(r.unit()) != null ? r.unit().trim() : "Nos");
        if ((r.warrantyPeriod() == null) != (r.warrantyUnit() == null)) {
            throw BusinessException.field("warrantyUnit", "Provide both the warranty period and its unit");
        }
        m.setWarrantyPeriod(r.warrantyPeriod());
        m.setWarrantyUnit(r.warrantyUnit());
        m.setDefaultPaymentTerms(blank(r.defaultPaymentTerms()));
        m.setDefaultDeliveryTerms(blank(r.defaultDeliveryTerms()));
        applySpecifications(m, r.specifications(), categoryChanged && !creating);
        applyAccessories(m, r.accessoryIds());
    }

    private void applySpecifications(Machine m, Map<String, String> input, boolean categoryChanged) {
        List<SpecificationField> fields = fieldService.fieldsOf(m.getCategory().getId());
        Map<Long, String> values = validator.validate(fields, input);
        Map<Long, SpecificationField> fieldById = fields.stream()
                .collect(Collectors.toMap(SpecificationField::getId, Function.identity()));
        if (categoryChanged) {
            m.getSpecifications().clear();
        }
        // remove values of active fields that are no longer provided; keep values of inactive fields
        m.getSpecifications().removeIf(s -> s.getField().isActive() && !values.containsKey(s.getField().getId()));
        Map<Long, MachineSpecification> existing = m.getSpecifications().stream()
                .collect(Collectors.toMap(s -> s.getField().getId(), Function.identity()));
        values.forEach((fieldId, value) -> {
            MachineSpecification s = existing.get(fieldId);
            if (s == null) {
                s = new MachineSpecification();
                s.setCompanyId(m.getCompanyId());
                s.setMachine(m);
                s.setField(fieldById.get(fieldId));
                m.getSpecifications().add(s);
            }
            s.setValue(value);
        });
    }

    private void applyAccessories(Machine m, List<Long> accessoryIds) {
        m.getAccessories().clear();
        if (accessoryIds == null || accessoryIds.isEmpty()) {
            return;
        }
        Set<Long> ids = new HashSet<>(accessoryIds);
        List<Accessory> found = accessoryRepository.findByCompanyIdAndIdIn(m.getCompanyId(), ids);
        if (found.size() != ids.size()) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Accessory not found", "accessoryIds");
        }
        m.getAccessories().addAll(found);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
