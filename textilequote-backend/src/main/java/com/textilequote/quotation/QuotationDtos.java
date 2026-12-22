package com.textilequote.quotation;

import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingEngine;
import com.textilequote.tax.PricingType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class QuotationDtos {

    private QuotationDtos() {
    }

    // ---- requests ------------------------------------------------------------------------------

    public record SpecRequest(@NotBlank @Size(max = 120) String label, @NotBlank @Size(max = 2000) String value) {
    }

    public record ItemRequest(
            @NotNull PricingEngine.LineKind itemType,
            Long machineId,
            Long accessoryId,
            QuotationItem.ChargeType chargeType,
            @Size(max = 200) String name,
            @Size(max = 10000) String description,
            @Pattern(regexp = "^$|^[0-9]{4,8}$", message = "HSN/SAC code must be 4-8 digits") String hsnCode,
            @Size(max = 20) String unit,
            @NotNull @DecimalMin(value = "0.001") @Digits(integer = 9, fraction = 3) BigDecimal quantity,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal unitPrice,
            PricingType pricingType,
            PricingEngine.DiscountType discountType,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal discountValue,
            GstClassification gstClassification,
            @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal gstRate,
            Boolean showSpecs,
            @Size(max = 100) List<@Valid SpecRequest> specifications) {
    }

    public record QuotationRequest(
            @NotNull Long customerId,
            Long billingAddressId,
            Long shippingAddressId,
            @Size(max = 255) String subject,
            @Size(max = 255) String reference,
            LocalDate quotationDate,
            LocalDate validUntil,
            @Pattern(regexp = "^$|^[A-Z]{3}$", message = "ISO currency code") String currency,
            @Size(max = 40) String templateCode,
            PricingEngine.SupplyType supplyType,
            PricingEngine.DiscountType documentDiscountType,
            @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal documentDiscountValue,
            Boolean roundOff,
            @Size(max = 4000) String paymentTerms,
            @Size(max = 4000) String deliveryTerms,
            @Size(max = 4000) String warrantyTerms,
            @Size(max = 4000) String installationTerms,
            @Size(max = 4000) String validityTerms,
            @Size(max = 8000) String otherConditions,
            @Size(max = 4000) String customerNotes,
            @Size(max = 4000) String internalNotes,
            @Size(max = 200) List<@Valid ItemRequest> items,
            Long version) {
    }

    // ---- responses -----------------------------------------------------------------------------

    public record Ref(Long id, String name) {
    }

    public record SpecResponse(String label, String value) {
    }

    public record ItemResponse(Long id, int lineNo, PricingEngine.LineKind itemType, Long machineId, Long accessoryId,
                               QuotationItem.ChargeType chargeType, String itemCode, String name, String description,
                               String brand, String modelNumber, String categoryName, String hsnCode, String unit,
                               String warrantyText, Long imageFileId, String imageUrl, boolean showSpecs,
                               BigDecimal quantity, BigDecimal cataloguePrice, BigDecimal unitPrice,
                               PricingType pricingType, PricingEngine.DiscountType discountType,
                               BigDecimal discountValue, GstClassification gstClassification, BigDecimal gstRate,
                               BigDecimal grossAmount, BigDecimal itemDiscountAmount,
                               BigDecimal documentDiscountAmount, BigDecimal taxableAmount, BigDecimal cgstRate,
                               BigDecimal cgstAmount, BigDecimal sgstRate, BigDecimal sgstAmount, BigDecimal igstRate,
                               BigDecimal igstAmount, BigDecimal totalAmount, List<SpecResponse> specifications) {
    }

    public record TaxSummaryRow(String hsnCode, BigDecimal rate, BigDecimal taxableAmount, BigDecimal cgst,
                                BigDecimal sgst, BigDecimal igst, BigDecimal totalTax) {
    }

    public record Totals(BigDecimal subTotal, BigDecimal itemDiscountTotal, BigDecimal documentDiscountTotal,
                         BigDecimal totalDiscount, BigDecimal taxableAmount, BigDecimal cgstTotal,
                         BigDecimal sgstTotal, BigDecimal igstTotal, BigDecimal totalTax, BigDecimal roundOff,
                         BigDecimal grandTotal, String amountInWords) {
    }

    public record VersionResponse(Long id, int versionNo, boolean locked, String subject, String reference,
                                  LocalDate quotationDate, LocalDate validUntil, String currency,
                                  String templateCode, Long customerId, String customerName, String customerCode,
                                  String customerGstin, String customerContactPerson, String customerMobile,
                                  String customerEmail, String customerStateCode, String customerCountryCode,
                                  Long billingAddressId, String billingAddress, String billingStateCode,
                                  Long shippingAddressId, String shippingAddress, String shippingStateCode,
                                  PricingEngine.SupplyType supplyType, PricingEngine.TaxTreatment taxTreatment,
                                  String supplierStateCode, String placeOfSupplyStateCode,
                                  PricingEngine.DiscountType documentDiscountType, BigDecimal documentDiscountValue,
                                  boolean roundOffEnabled, String paymentTerms, String deliveryTerms,
                                  String warrantyTerms, String installationTerms, String validityTerms,
                                  String otherConditions, String customerNotes, String internalNotes,
                                  List<ItemResponse> items, Totals totals, List<TaxSummaryRow> taxSummary,
                                  Instant issuedAt, Ref issuedBy, Instant createdAt, Instant updatedAt,
                                  long version) {
    }

    public record VersionSummary(int versionNo, boolean locked, BigDecimal grandTotal, Instant issuedAt,
                                 Instant createdAt) {
    }

    public record Actions(boolean canEdit, boolean canSubmit, boolean canIssue, boolean canApprove,
                          boolean canRevise, boolean canCancel, boolean canMarkSent, boolean canRecordOutcome,
                          boolean canDownload) {
    }

    public record QuotationResponse(Long id, String quotationNumber, QuotationStatus status, Ref customer,
                                    Ref createdBy, int currentVersionNo, LocalDate quotationDate,
                                    LocalDate validUntil, String currency, BigDecimal grandTotal,
                                    Instant statusChangedAt, Instant createdAt, Instant updatedAt, long version,
                                    VersionResponse current, List<VersionSummary> versions, Actions actions) {
    }

    public record QuotationSummary(Long id, String quotationNumber, QuotationStatus status, Long customerId,
                                   String customerName, Ref createdBy, int currentVersionNo,
                                   LocalDate quotationDate, LocalDate validUntil, String currency,
                                   BigDecimal grandTotal, Instant updatedAt) {
    }

    public record Defaults(LocalDate quotationDate, LocalDate validUntil, String currency, String templateCode,
                           boolean roundOff, boolean approvalRequired, PricingEngine.SupplyType supplyType,
                           String supplierStateCode, boolean supplierRegistered, String paymentTerms,
                           String deliveryTerms, String warrantyTerms, String installationTerms,
                           String otherConditions) {
    }

    public record HistoryEntry(QuotationStatus fromStatus, QuotationStatus toStatus, int versionNo, Ref changedBy,
                               String comment, Instant at) {
    }

    public record TemplateResponse(Long id, String code, String name, String description, String accentColor,
                                   boolean showImages, boolean showSpecs, boolean showBank, boolean showHsn,
                                   String footerText, boolean active) {
    }

    public record TemplateRequest(@NotBlank @Size(max = 120) String name, @Size(max = 500) String description,
                                  @NotBlank @Pattern(regexp = "^#[0-9a-fA-F]{6}$") String accentColor,
                                  boolean showImages, boolean showSpecs, boolean showBank, boolean showHsn,
                                  @Size(max = 500) String footerText, boolean active) {
    }
}
