package com.textilequote.machine;

import com.textilequote.common.entity.RecordStatus;
import com.textilequote.specification.SpecificationField;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class MachineDtos {

    public static final String HSN_RULE = "^$|^[0-9]{4,8}$";

    private MachineDtos() {
    }

    public record MachineRequest(
            @Size(max = 40) @Pattern(regexp = "^$|^[A-Za-z0-9/_.-]+$", message = "Letters, digits, / _ . - only")
            String machineCode,
            @NotBlank @Size(max = 200) String name,
            @NotNull Long categoryId,
            @Size(max = 100) String brand,
            @Size(max = 150) String manufacturer,
            @Size(max = 100) String modelNumber,
            @Size(max = 10000) String description,
            @NotNull @DecimalMin("0.00") @Digits(integer = 13, fraction = 2) BigDecimal standardPrice,
            @Pattern(regexp = "^$|^[A-Z]{3}$", message = "ISO currency code") String currency,
            @NotNull PricingType pricingType,
            @Pattern(regexp = HSN_RULE, message = "HSN code must be 4-8 digits") String hsnCode,
            @NotNull GstClassification gstClassification,
            @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal gstRate,
            @Size(max = 20) String unit,
            @Min(0) @Max(600) Integer warrantyPeriod,
            Machine.WarrantyUnit warrantyUnit,
            @Size(max = 4000) String defaultPaymentTerms,
            @Size(max = 4000) String defaultDeliveryTerms,
            Map<String, String> specifications,
            List<Long> accessoryIds,
            Long version) {
    }

    public record CategoryRef(Long id, String name) {
    }

    public record SpecValue(Long fieldId, String fieldKey, String label, SpecificationField.Type fieldType,
                            String unit, String value, String displayValue, boolean showInPdf, int displayOrder,
                            boolean active) {
    }

    public record ImageResponse(Long id, Long fileId, String caption, boolean primary, int displayOrder, String url) {
    }

    public record DocumentResponse(Long id, Long fileId, MachineDocument.Type documentType, String title,
                                   String originalName, long sizeBytes, String url) {
    }

    public record AccessoryRef(Long id, String accessoryCode, String name, BigDecimal standardPrice,
                               RecordStatus status) {
    }

    public record MachineSummary(Long id, String machineCode, String name, CategoryRef category, String brand,
                                 String modelNumber, BigDecimal standardPrice, String currency,
                                 PricingType pricingType, BigDecimal gstRate, RecordStatus status,
                                 String primaryImageUrl, Instant updatedAt) {
    }

    public record MachineResponse(Long id, String machineCode, String name, CategoryRef category, String brand,
                                  String manufacturer, String modelNumber, String description,
                                  BigDecimal standardPrice, String currency, PricingType pricingType, String hsnCode,
                                  GstClassification gstClassification, BigDecimal gstRate, String unit,
                                  Integer warrantyPeriod, Machine.WarrantyUnit warrantyUnit,
                                  String defaultPaymentTerms, String defaultDeliveryTerms, RecordStatus status,
                                  List<SpecValue> specifications, List<ImageResponse> images,
                                  List<DocumentResponse> documents, List<AccessoryRef> accessories,
                                  Instant createdAt, Instant updatedAt, long version) {
    }

    public record ImageOrderRequest(@NotEmpty List<@NotNull Long> imageIds) {
    }
}
