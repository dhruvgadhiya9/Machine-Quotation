package com.textilequote.machine;

import com.textilequote.common.security.SecurityUtils;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.file.StoredFileRepository;
import com.textilequote.specification.SpecificationField;
import com.textilequote.specification.SpecificationValidator;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class MachineMapper {

    private final StoredFileRepository fileRepository;
    private final FileService fileService;

    public MachineMapper(StoredFileRepository fileRepository, FileService fileService) {
        this.fileRepository = fileRepository;
        this.fileService = fileService;
    }

    public MachineDtos.MachineResponse toResponse(Machine m) {
        Map<Long, StoredFile> files = files(m.getImages().stream().map(MachineImage::getFileId).toList(),
                m.getDocuments().stream().map(MachineDocument::getFileId).toList());
        List<MachineDtos.SpecValue> specs = m.getSpecifications().stream()
                .map(s -> spec(s.getField(), s.getValue()))
                .sorted(Comparator.comparingInt(MachineDtos.SpecValue::displayOrder))
                .toList();
        return new MachineDtos.MachineResponse(m.getId(), m.getMachineCode(), m.getName(),
                new MachineDtos.CategoryRef(m.getCategory().getId(), m.getCategory().getName()), m.getBrand(),
                m.getManufacturer(), m.getModelNumber(), m.getDescription(), m.getStandardPrice(), m.getCurrency(),
                m.getPricingType(), m.getHsnCode(), m.getGstClassification(), m.getGstRate(), m.getUnit(),
                m.getWarrantyPeriod(), m.getWarrantyUnit(), m.getDefaultPaymentTerms(), m.getDefaultDeliveryTerms(),
                m.getStatus(), specs,
                m.getImages().stream().map(i -> new MachineDtos.ImageResponse(i.getId(), i.getFileId(), i.getCaption(),
                        i.isPrimary(), i.getDisplayOrder(), fileService.urlOrNull(files.get(i.getFileId())))).toList(),
                m.getDocuments().stream().map(d -> {
                    StoredFile f = files.get(d.getFileId());
                    return new MachineDtos.DocumentResponse(d.getId(), d.getFileId(), d.getDocumentType(), d.getTitle(),
                            f == null ? null : f.getOriginalName(), f == null ? 0 : f.getSizeBytes(),
                            fileService.urlOrNull(f));
                }).toList(),
                m.getAccessories().stream().sorted(Comparator.comparing(a -> a.getName()))
                        .map(a -> new MachineDtos.AccessoryRef(a.getId(), a.getAccessoryCode(), a.getName(),
                                a.getStandardPrice(), a.getStatus())).toList(),
                m.getCreatedAt(), m.getUpdatedAt(), m.getVersion());
    }

    public static MachineDtos.SpecValue spec(SpecificationField f, String value) {
        return new MachineDtos.SpecValue(f.getId(), f.getFieldKey(), f.getLabel(), f.getFieldType(), f.getUnit(),
                value, SpecificationValidator.display(f.getFieldType(), value, f.getUnit()), f.isShowInPdf(),
                f.getDisplayOrder(), f.isActive());
    }

    /** Maps a page of machines, loading primary images for all of them in one query. */
    public List<MachineDtos.MachineSummary> toSummaries(List<Machine> machines) {
        Map<Long, Long> primaryFileByMachine = machines.stream()
                .filter(m -> !m.getImages().isEmpty())
                .collect(Collectors.toMap(Machine::getId, m -> m.getImages().stream().filter(MachineImage::isPrimary)
                        .findFirst().orElse(m.getImages().getFirst()).getFileId()));
        Map<Long, StoredFile> files = files(primaryFileByMachine.values(), List.of());
        return machines.stream().map(m -> new MachineDtos.MachineSummary(m.getId(), m.getMachineCode(), m.getName(),
                new MachineDtos.CategoryRef(m.getCategory().getId(), m.getCategory().getName()), m.getBrand(),
                m.getModelNumber(), m.getStandardPrice(), m.getCurrency(), m.getPricingType(), m.getGstRate(),
                m.getStatus(), fileService.urlOrNull(primaryFileByMachine.containsKey(m.getId()) ? files.get(primaryFileByMachine.get(m.getId())) : null),
                m.getUpdatedAt())).toList();
    }

    private Map<Long, StoredFile> files(Collection<Long> a, Collection<Long> b) {
        List<Long> ids = java.util.stream.Stream.concat(a.stream(), b.stream()).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return fileRepository.findByCompanyIdAndIdIn(SecurityUtils.companyId(), ids).stream()
                .collect(Collectors.toMap(StoredFile::getId, Function.identity()));
    }
}
