package com.textilequote.accessory;

import com.textilequote.audit.AuditService;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.sequence.DocumentSequenceService;
import com.textilequote.company.CompanyService;
import com.textilequote.file.FileCategory;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.file.StoredFileRepository;
import com.textilequote.machine.MachineDtos;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AccessoryService {

    private static final Set<String> SORTABLE = Set.of("name", "accessoryCode", "standardPrice", "updatedAt");

    private final AccessoryRepository repository;
    private final FileService fileService;
    private final StoredFileRepository fileRepository;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public AccessoryService(AccessoryRepository repository, FileService fileService,
                            StoredFileRepository fileRepository, DocumentSequenceService sequenceService,
                            AuditService auditService) {
        this.repository = repository;
        this.fileService = fileService;
        this.fileRepository = fileRepository;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    public record AccessoryRequest(
            @Size(max = 40) @Pattern(regexp = "^$|^[A-Za-z0-9/_.-]+$", message = "Letters, digits, / _ . - only")
            String accessoryCode,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 4000) String description,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal standardPrice,
            @Pattern(regexp = "^$|^[A-Z]{3}$", message = "ISO currency code") String currency,
            @NotNull PricingType pricingType,
            @Size(max = 20) String unit,
            @Pattern(regexp = MachineDtos.HSN_RULE, message = "HSN code must be 4-8 digits") String hsnCode,
            @NotNull GstClassification gstClassification,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal gstRate,
            Long version) {
    }

    public record AccessoryResponse(Long id, String accessoryCode, String name, String description, Long imageFileId,
                                    String imageUrl, BigDecimal standardPrice, String currency,
                                    PricingType pricingType, String unit, String hsnCode,
                                    GstClassification gstClassification, BigDecimal gstRate, RecordStatus status,
                                    Instant updatedAt, long version) {
    }

    @Transactional(readOnly = true)
    public PageResponse<AccessoryResponse> search(String q, RecordStatus status, Long machineId, int page, int size,
                                                  String sort) {
        var result = repository.search(SecurityUtils.companyId(), q == null || q.isBlank() ? null : q.trim(), status,
                machineId, PageRequests.of(page, size, sort, SORTABLE, "name"));
        Map<Long, StoredFile> files = files(result.getContent());
        return PageResponse.of(result, a -> toResponse(a, a.getImageFileId() == null ? null : files.get(a.getImageFileId())));
    }

    @Transactional(readOnly = true)
    public Accessory find(Long id) {
        return repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Accessory", id));
    }

    @Transactional(readOnly = true)
    public AccessoryResponse get(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public AccessoryResponse create(AccessoryRequest r) {
        Long companyId = SecurityUtils.companyId();
        String code = r.accessoryCode() == null || r.accessoryCode().isBlank() ? null : r.accessoryCode().trim();
        if (code == null) {
            code = "ACC-%05d".formatted(sequenceService.next(companyId, "ACCESSORY", 0, 1));
        } else if (repository.existsByCompanyIdAndAccessoryCodeIgnoreCase(companyId, code)) {
            throw BusinessException.field("accessoryCode", "Accessory code is already used");
        }
        Accessory a = new Accessory();
        a.setCompanyId(companyId);
        a.setAccessoryCode(code.toUpperCase(Locale.ROOT));
        apply(a, r);
        repository.save(a);
        auditService.record("ACCESSORY", a.getId(), "CREATED", Map.of("code", a.getAccessoryCode()));
        return toResponse(a);
    }

    @Transactional
    public AccessoryResponse update(Long id, AccessoryRequest r) {
        Accessory a = find(id);
        CompanyService.checkVersion(r.version(), a.getVersion(), Accessory.class);
        String code = r.accessoryCode() == null || r.accessoryCode().isBlank() ? null : r.accessoryCode().trim();
        if (code != null && !code.equalsIgnoreCase(a.getAccessoryCode())) {
            if (repository.existsByCompanyIdAndAccessoryCodeIgnoreCase(a.getCompanyId(), code)) {
                throw BusinessException.field("accessoryCode", "Accessory code is already used");
            }
            a.setAccessoryCode(code.toUpperCase(Locale.ROOT));
        }
        BigDecimal oldPrice = a.getStandardPrice();
        apply(a, r);
        repository.saveAndFlush(a);
        Map<String, Object> details = new HashMap<>();
        if (oldPrice.compareTo(a.getStandardPrice()) != 0) {
            details.put("oldPrice", oldPrice);
            details.put("newPrice", a.getStandardPrice());
        }
        auditService.record("ACCESSORY", a.getId(), "UPDATED", details);
        return toResponse(a);
    }

    @Transactional
    public AccessoryResponse setStatus(Long id, RecordStatus status) {
        Accessory a = find(id);
        a.setStatus(status);
        auditService.record("ACCESSORY", a.getId(), status == RecordStatus.ACTIVE ? "ACTIVATED" : "DEACTIVATED");
        return toResponse(a);
    }

    @Transactional
    public AccessoryResponse uploadImage(Long id, MultipartFile upload) {
        Accessory a = find(id);
        StoredFile file = fileService.upload(upload, FileCategory.ACCESSORY_IMAGE);
        a.setImageFileId(file.getId());
        auditService.record("ACCESSORY", a.getId(), "IMAGE_UPLOADED");
        return toResponse(a, file);
    }

    @Transactional
    public AccessoryResponse removeImage(Long id) {
        Accessory a = find(id);
        a.setImageFileId(null);
        auditService.record("ACCESSORY", a.getId(), "IMAGE_REMOVED");
        return toResponse(a, null);
    }

    @Transactional(readOnly = true)
    public List<Long> machineIds(Long id) {
        return repository.machineIdsOf(find(id).getId());
    }

    private static void apply(Accessory a, AccessoryRequest r) {
        a.setName(r.name().trim());
        a.setDescription(r.description() == null || r.description().isBlank() ? null : r.description().trim());
        a.setStandardPrice(r.standardPrice());
        a.setCurrency(r.currency() == null || r.currency().isBlank() ? "INR" : r.currency());
        a.setPricingType(r.pricingType());
        a.setUnit(r.unit() == null || r.unit().isBlank() ? "Nos" : r.unit().trim());
        a.setHsnCode(r.hsnCode() == null || r.hsnCode().isBlank() ? null : r.hsnCode());
        a.setGstClassification(r.gstClassification());
        a.setGstRate(r.gstClassification().carriesRate() ? r.gstRate() : BigDecimal.ZERO);
        if (r.gstClassification() == GstClassification.TAXABLE && r.gstRate().signum() == 0) {
            throw BusinessException.field("gstRate", "Taxable accessories need a GST rate above 0");
        }
    }

    private AccessoryResponse toResponse(Accessory a) {
        StoredFile file = a.getImageFileId() == null ? null
                : fileRepository.findByIdAndCompanyId(a.getImageFileId(), a.getCompanyId()).orElse(null);
        return toResponse(a, file);
    }

    private AccessoryResponse toResponse(Accessory a, StoredFile image) {
        return new AccessoryResponse(a.getId(), a.getAccessoryCode(), a.getName(), a.getDescription(),
                a.getImageFileId(), fileService.urlOrNull(image), a.getStandardPrice(), a.getCurrency(),
                a.getPricingType(), a.getUnit(), a.getHsnCode(), a.getGstClassification(), a.getGstRate(),
                a.getStatus(), a.getUpdatedAt(), a.getVersion());
    }

    private Map<Long, StoredFile> files(List<Accessory> accessories) {
        List<Long> ids = accessories.stream().map(Accessory::getImageFileId).filter(java.util.Objects::nonNull)
                .distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return fileRepository.findByCompanyIdAndIdIn(SecurityUtils.companyId(), ids).stream()
                .collect(Collectors.toMap(StoredFile::getId, Function.identity()));
    }
}
