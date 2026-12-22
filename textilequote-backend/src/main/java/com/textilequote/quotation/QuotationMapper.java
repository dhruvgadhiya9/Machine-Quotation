package com.textilequote.quotation;

import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.util.AmountInWords;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.file.StoredFileRepository;
import com.textilequote.user.User;
import com.textilequote.user.UserRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class QuotationMapper {

    private final UserRepository userRepository;
    private final StoredFileRepository fileRepository;
    private final FileService fileService;
    private final QuotationAccess access;

    public QuotationMapper(UserRepository userRepository, StoredFileRepository fileRepository, FileService fileService,
                           QuotationAccess access) {
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.fileService = fileService;
        this.access = access;
    }

    public QuotationDtos.QuotationResponse toResponse(Quotation q, QuotationVersion current,
                                                      List<QuotationVersion> versions, CurrentUser user,
                                                      boolean approvalRequired) {
        Map<Long, String> names = userNames(Set.of(q.getCreatedBy()));
        return new QuotationDtos.QuotationResponse(q.getId(), q.getQuotationNumber(), q.getStatus(),
                new QuotationDtos.Ref(q.getCustomerId(), q.getCustomerName()),
                new QuotationDtos.Ref(q.getCreatedBy(), names.get(q.getCreatedBy())), q.getCurrentVersionNo(),
                q.getQuotationDate(), q.getValidUntil(), q.getCurrency(), q.getGrandTotal(), q.getStatusChangedAt(),
                q.getCreatedAt(), q.getUpdatedAt(), q.getVersion(), toVersion(current),
                versions.stream().map(v -> new QuotationDtos.VersionSummary(v.getVersionNo(), v.isLocked(),
                        v.getGrandTotal(), v.getIssuedAt(), v.getCreatedAt())).toList(),
                access.actions(q, user, approvalRequired));
    }

    public QuotationDtos.VersionResponse toVersion(QuotationVersion v) {
        Map<Long, StoredFile> images = files(v.getItems().stream().map(QuotationItem::getImageFileId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), v.getCompanyId());
        Map<Long, String> names = v.getIssuedBy() == null ? Map.of() : userNames(Set.of(v.getIssuedBy()));
        List<QuotationDtos.ItemResponse> items = v.getItems().stream().map(it -> new QuotationDtos.ItemResponse(
                it.getId(), it.getLineNo(), it.getItemType(), it.getMachineId(), it.getAccessoryId(),
                it.getChargeType(), it.getItemCode(), it.getName(), it.getDescription(), it.getBrand(),
                it.getModelNumber(), it.getCategoryName(), it.getHsnCode(), it.getUnit(), it.getWarrantyText(),
                it.getImageFileId(), fileService.urlOrNull(it.getImageFileId() == null ? null : images.get(it.getImageFileId())), it.isShowSpecs(),
                it.getQuantity(), it.getCataloguePrice(), it.getUnitPrice(), it.getPricingType(),
                it.getDiscountType(), it.getDiscountValue(), it.getGstClassification(), it.getGstRate(),
                it.getGrossAmount(), it.getItemDiscountAmount(), it.getDocumentDiscountAmount(),
                it.getTaxableAmount(), it.getCgstRate(), it.getCgstAmount(), it.getSgstRate(), it.getSgstAmount(),
                it.getIgstRate(), it.getIgstAmount(), it.getTotalAmount(),
                it.getSpecs().stream().map(s -> new QuotationDtos.SpecResponse(s.getLabel(), s.getValue())).toList()))
                .toList();
        QuotationDtos.Totals totals = new QuotationDtos.Totals(v.getSubTotal(), v.getItemDiscountTotal(),
                v.getDocumentDiscountTotal(), v.getItemDiscountTotal().add(v.getDocumentDiscountTotal()),
                v.getTaxableAmount(), v.getCgstTotal(), v.getSgstTotal(), v.getIgstTotal(), v.getTotalTax(),
                v.getRoundOff(), v.getGrandTotal(), AmountInWords.of(v.getGrandTotal(), v.getCurrency()));
        return new QuotationDtos.VersionResponse(v.getId(), v.getVersionNo(), v.isLocked(), v.getSubject(),
                v.getReference(), v.getQuotationDate(), v.getValidUntil(), v.getCurrency(), v.getTemplateCode(),
                v.getCustomerId(), v.getCustomerName(), v.getCustomerCode(), v.getCustomerGstin(),
                v.getCustomerContactPerson(), v.getCustomerMobile(), v.getCustomerEmail(), v.getCustomerStateCode(),
                v.getCustomerCountryCode(), v.getBillingAddressId(), v.getBillingAddress(), v.getBillingStateCode(),
                v.getShippingAddressId(), v.getShippingAddress(), v.getShippingStateCode(), v.getSupplyType(),
                v.getTaxTreatment(), v.getSupplierStateCode(), v.getPlaceOfSupplyStateCode(),
                v.getDocumentDiscountType(), v.getDocumentDiscountValue(), v.isRoundOffEnabled(), v.getPaymentTerms(),
                v.getDeliveryTerms(), v.getWarrantyTerms(), v.getInstallationTerms(), v.getValidityTerms(),
                v.getOtherConditions(), v.getCustomerNotes(), v.getInternalNotes(), items, totals, taxSummary(v),
                v.getIssuedAt(), v.getIssuedBy() == null ? null : new QuotationDtos.Ref(v.getIssuedBy(), names.get(v.getIssuedBy())),
                v.getCreatedAt(), v.getUpdatedAt(), v.getVersion());
    }

    /** Groups stored line amounts by HSN code and rate (sums only; no recalculation). */
    public static List<QuotationDtos.TaxSummaryRow> taxSummary(QuotationVersion v) {
        Map<String, BigDecimal[]> rows = new LinkedHashMap<>();
        Map<String, Object[]> keys = new LinkedHashMap<>();
        for (QuotationItem it : v.getItems()) {
            BigDecimal rate = it.effectiveRate().stripTrailingZeros();
            String key = (it.getHsnCode() == null ? "" : it.getHsnCode()) + "|" + rate.toPlainString();
            keys.putIfAbsent(key, new Object[]{it.getHsnCode(), rate.setScale(2)});
            BigDecimal[] r = rows.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO,
                    BigDecimal.ZERO, BigDecimal.ZERO});
            r[0] = r[0].add(it.getTaxableAmount());
            r[1] = r[1].add(it.getCgstAmount());
            r[2] = r[2].add(it.getSgstAmount());
            r[3] = r[3].add(it.getIgstAmount());
        }
        return rows.entrySet().stream().map(e -> {
            BigDecimal[] r = e.getValue();
            Object[] k = keys.get(e.getKey());
            return new QuotationDtos.TaxSummaryRow((String) k[0], (BigDecimal) k[1], r[0], r[1], r[2], r[3],
                    r[1].add(r[2]).add(r[3]));
        }).toList();
    }

    public List<QuotationDtos.QuotationSummary> toSummaries(List<Quotation> list) {
        Map<Long, String> names = userNames(list.stream().map(Quotation::getCreatedBy).collect(Collectors.toSet()));
        return list.stream().map(q -> new QuotationDtos.QuotationSummary(q.getId(), q.getQuotationNumber(),
                q.getStatus(), q.getCustomerId(), q.getCustomerName(),
                new QuotationDtos.Ref(q.getCreatedBy(), names.get(q.getCreatedBy())), q.getCurrentVersionNo(),
                q.getQuotationDate(), q.getValidUntil(), q.getCurrency(), q.getGrandTotal(), q.getUpdatedAt())).toList();
    }

    public Map<Long, String> userNames(Collection<Long> ids) {
        Set<Long> clean = new HashSet<>(ids);
        clean.remove(null);
        if (clean.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(clean).stream().collect(Collectors.toMap(User::getId, User::getFullName));
    }

    private Map<Long, StoredFile> files(Set<Long> ids, Long companyId) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return fileRepository.findByCompanyIdAndIdIn(companyId, ids).stream()
                .collect(Collectors.toMap(StoredFile::getId, Function.identity()));
    }
}
