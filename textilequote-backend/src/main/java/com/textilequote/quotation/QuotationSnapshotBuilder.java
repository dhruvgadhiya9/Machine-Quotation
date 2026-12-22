package com.textilequote.quotation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.textilequote.company.Company;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Builds the immutable JSON snapshot stored when a version is issued. It contains everything needed
 * to render the issued document (company branding, customer, items, taxes, terms, template), so
 * issued PDFs never depend on later changes to the company profile, customer or catalogue.
 */
@Component
public class QuotationSnapshotBuilder {

    public static final int SCHEMA_VERSION = 1;

    private final ObjectMapper mapper;
    private final QuotationMapper quotationMapper;

    public QuotationSnapshotBuilder(QuotationMapper quotationMapper) {
        this.quotationMapper = quotationMapper;
        this.mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .disable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public record Snapshot(int schemaVersion, String quotationNumber, int versionNo, String status, Instant issuedAt,
                           String issuedByName, Map<String, Object> company, Map<String, Object> template,
                           QuotationDtos.VersionResponse version) {
    }

    public String build(Quotation q, QuotationVersion v, Company c, QuotationTemplate template, String issuedByName) {
        Map<String, Object> company = new LinkedHashMap<>();
        company.put("name", c.getName());
        company.put("registeredAddress", c.getRegisteredAddress());
        company.put("officeAddress", c.getOfficeAddress());
        company.put("gstin", c.getGstin());
        company.put("pan", c.getPan());
        company.put("email", c.getEmail());
        company.put("mobile", c.getMobile());
        company.put("website", c.getWebsite());
        company.put("city", c.getCity());
        company.put("state", c.getState());
        company.put("stateCode", c.getStateCode());
        company.put("pincode", c.getPincode());
        company.put("country", c.getCountry());
        company.put("bankName", c.getBankName());
        company.put("accountHolder", c.getAccountHolder());
        company.put("accountNumber", c.getAccountNumber());
        company.put("ifsc", c.getIfsc());
        company.put("bankBranch", c.getBankBranch());
        company.put("upiId", c.getUpiId());
        company.put("authorizedSignatory", c.getAuthorizedSignatory());
        company.put("signatoryDesignation", c.getSignatoryDesignation());
        company.put("logoFileId", c.getLogoFileId());
        company.put("signatureFileId", c.getSignatureFileId());
        company.put("sealFileId", c.getSealFileId());

        Map<String, Object> tpl = new LinkedHashMap<>();
        tpl.put("code", template.getCode());
        tpl.put("name", template.getName());
        tpl.put("accentColor", template.getAccentColor());
        tpl.put("showImages", template.isShowImages());
        tpl.put("showSpecs", template.isShowSpecs());
        tpl.put("showBank", template.isShowBank());
        tpl.put("showHsn", template.isShowHsn());
        tpl.put("footerText", template.getFooterText());

        QuotationDtos.VersionResponse content = quotationMapper.toVersion(v);
        // presigned image URLs expire; the snapshot keeps the file ids only
        content = withoutUrls(content);
        Snapshot s = new Snapshot(SCHEMA_VERSION, q.getQuotationNumber(), v.getVersionNo(), QuotationStatus.ISSUED.name(),
                v.getIssuedAt(), issuedByName, company, tpl, content);
        try {
            return mapper.writeValueAsString(s);
        } catch (Exception e) {
            throw new IllegalStateException("Could not serialise quotation snapshot", e);
        }
    }

    public Snapshot read(String json) {
        try {
            return mapper.readValue(json, Snapshot.class);
        } catch (Exception e) {
            throw new IllegalStateException("Corrupt quotation snapshot", e);
        }
    }

    private static QuotationDtos.VersionResponse withoutUrls(QuotationDtos.VersionResponse v) {
        var items = v.items().stream().map(i -> new QuotationDtos.ItemResponse(i.id(), i.lineNo(), i.itemType(),
                i.machineId(), i.accessoryId(), i.chargeType(), i.itemCode(), i.name(), i.description(), i.brand(),
                i.modelNumber(), i.categoryName(), i.hsnCode(), i.unit(), i.warrantyText(), i.imageFileId(), null,
                i.showSpecs(), i.quantity(), i.cataloguePrice(), i.unitPrice(), i.pricingType(), i.discountType(),
                i.discountValue(), i.gstClassification(), i.gstRate(), i.grossAmount(), i.itemDiscountAmount(),
                i.documentDiscountAmount(), i.taxableAmount(), i.cgstRate(), i.cgstAmount(), i.sgstRate(),
                i.sgstAmount(), i.igstRate(), i.igstAmount(), i.totalAmount(), i.specifications())).toList();
        return new QuotationDtos.VersionResponse(v.id(), v.versionNo(), true, v.subject(), v.reference(),
                v.quotationDate(), v.validUntil(), v.currency(), v.templateCode(), v.customerId(), v.customerName(),
                v.customerCode(), v.customerGstin(), v.customerContactPerson(), v.customerMobile(), v.customerEmail(),
                v.customerStateCode(), v.customerCountryCode(), v.billingAddressId(), v.billingAddress(),
                v.billingStateCode(), v.shippingAddressId(), v.shippingAddress(), v.shippingStateCode(),
                v.supplyType(), v.taxTreatment(), v.supplierStateCode(), v.placeOfSupplyStateCode(),
                v.documentDiscountType(), v.documentDiscountValue(), v.roundOffEnabled(), v.paymentTerms(),
                v.deliveryTerms(), v.warrantyTerms(), v.installationTerms(), v.validityTerms(), v.otherConditions(),
                v.customerNotes(), null, items, v.totals(), v.taxSummary(), v.issuedAt(), v.issuedBy(),
                v.createdAt(), v.updatedAt(), v.version());
    }
}
