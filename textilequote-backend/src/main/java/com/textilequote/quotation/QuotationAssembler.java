package com.textilequote.quotation;

import com.textilequote.accessory.Accessory;
import com.textilequote.accessory.AccessoryRepository;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.company.Company;
import com.textilequote.company.CompanySettings;
import com.textilequote.customer.Customer;
import com.textilequote.customer.CustomerAddress;
import com.textilequote.machine.Machine;
import com.textilequote.machine.MachineImage;
import com.textilequote.machine.MachineRepository;
import com.textilequote.machine.MachineSpecification;
import com.textilequote.specification.SpecificationValidator;
import com.textilequote.tax.GstClassification;
import com.textilequote.tax.PricingEngine;
import com.textilequote.tax.PricingType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Turns a {@link QuotationDtos.QuotationRequest} into a fully calculated {@link QuotationVersion}:
 * resolves catalogue data server-side (never trusting client copies of names, catalogue prices or
 * specs), applies defaults, and runs the {@link PricingEngine}. Used both for persisted drafts and for
 * the stateless {@code /calculate} preview, so the numbers shown while editing are exactly the numbers saved.
 */
@Component
public class QuotationAssembler {

    private final MachineRepository machineRepository;
    private final AccessoryRepository accessoryRepository;
    private final Clock clock;

    public QuotationAssembler(MachineRepository machineRepository, AccessoryRepository accessoryRepository,
                              Clock clock) {
        this.machineRepository = machineRepository;
        this.accessoryRepository = accessoryRepository;
        this.clock = clock;
    }

    /** Context the request is resolved against. */
    public record Context(Company company, CompanySettings settings, Customer customer,
                          Set<Long> existingMachineIds, Set<Long> existingAccessoryIds) {
    }

    public void populate(QuotationVersion v, QuotationDtos.QuotationRequest r, Context ctx) {
        Company company = ctx.company();
        CompanySettings settings = ctx.settings();
        Customer customer = ctx.customer();

        v.setSubject(blank(r.subject()));
        v.setReference(blank(r.reference()));
        LocalDate date = r.quotationDate() != null ? r.quotationDate() : LocalDate.now(clock);
        v.setQuotationDate(date);
        LocalDate validUntil = r.validUntil() != null ? r.validUntil() : date.plusDays(settings.getDefaultValidityDays());
        if (validUntil.isBefore(date)) {
            throw BusinessException.field("validUntil", "Valid-until date cannot be before the quotation date");
        }
        v.setValidUntil(validUntil);
        v.setCurrency(blank(r.currency()) != null ? r.currency() : company.getDefaultCurrency());
        v.setTemplateCode(blank(r.templateCode()) != null ? r.templateCode() : settings.getDefaultTemplateCode());

        // customer snapshot
        v.setCustomerId(customer.getId());
        v.setCustomerName(customer.getCompanyName());
        v.setCustomerCode(customer.getCustomerCode());
        v.setCustomerGstin(customer.getGstin());
        v.setCustomerContactPerson(customer.getContactPerson());
        v.setCustomerMobile(customer.getMobile());
        v.setCustomerEmail(customer.getEmail());
        v.setCustomerStateCode(customer.getStateCode());
        v.setCustomerCountryCode(customer.getCountryCode());
        CustomerAddress billing = address(customer, r.billingAddressId(), CustomerAddress.Type.BILLING, "billingAddressId");
        CustomerAddress shipping = address(customer, r.shippingAddressId(), CustomerAddress.Type.SHIPPING, "shippingAddressId");
        v.setBillingAddressId(billing == null ? null : billing.getId());
        v.setBillingAddress(billing == null ? null : billing.formatted());
        v.setBillingStateCode(billing == null ? null : billing.getStateCode());
        v.setShippingAddressId(shipping == null ? null : shipping.getId());
        v.setShippingAddress(shipping == null ? null : shipping.formatted());
        v.setShippingStateCode(shipping == null ? null : shipping.getStateCode());

        // tax context
        PricingEngine.SupplyType supplyType = r.supplyType() != null ? r.supplyType() : defaultSupplyType(customer);
        v.setSupplyType(supplyType);
        String pos = firstNonBlank(v.getShippingStateCode(), v.getBillingStateCode(), customer.getStateCode());
        v.setPlaceOfSupplyStateCode(pos);
        boolean registered = company.getGstin() != null && !company.getGstin().isBlank();
        String supplierState = firstNonBlank(company.getStateCode(),
                registered ? company.getGstin().substring(0, 2) : null);
        v.setSupplierStateCode(supplierState);
        v.setDocumentDiscountType(r.documentDiscountType() != null ? r.documentDiscountType() : PricingEngine.DiscountType.NONE);
        v.setDocumentDiscountValue(v.getDocumentDiscountType() == PricingEngine.DiscountType.NONE || r.documentDiscountValue() == null
                ? BigDecimal.ZERO.setScale(2) : r.documentDiscountValue());
        v.setRoundOffEnabled(r.roundOff() != null ? r.roundOff() : settings.isRoundOffEnabled());

        v.setPaymentTerms(blank(r.paymentTerms()));
        v.setDeliveryTerms(blank(r.deliveryTerms()));
        v.setWarrantyTerms(blank(r.warrantyTerms()));
        v.setInstallationTerms(blank(r.installationTerms()));
        v.setValidityTerms(blank(r.validityTerms()));
        v.setOtherConditions(blank(r.otherConditions()));
        v.setCustomerNotes(blank(r.customerNotes()));
        v.setInternalNotes(blank(r.internalNotes()));

        // items
        v.getItems().clear();
        List<QuotationDtos.ItemRequest> requested = r.items() == null ? List.of() : r.items();
        for (int i = 0; i < requested.size(); i++) {
            QuotationItem item = resolve(i, requested.get(i), v, ctx);
            item.setCompanyId(company.getId());
            item.setQuotationVersion(v);
            item.setLineNo(i + 1);
            v.getItems().add(item);
        }
        calculate(v, registered);
    }

    private void calculate(QuotationVersion v, boolean registered) {
        List<PricingEngine.LineInput> lines = v.getItems().stream().map(it -> new PricingEngine.LineInput(
                it.getItemType(), it.getQuantity(), it.getUnitPrice(), it.getPricingType(), it.getDiscountType(),
                it.getDiscountValue(), it.getGstClassification(), it.getGstRate(), it.getHsnCode())).toList();
        PricingEngine.Result result;
        try {
            result = PricingEngine.calculate(new PricingEngine.Input(registered, v.getSupplierStateCode(),
                    v.getPlaceOfSupplyStateCode(), v.getSupplyType(), v.getDocumentDiscountType(),
                    v.getDocumentDiscountValue(), v.isRoundOffEnabled(), lines));
        } catch (PricingEngine.PricingException e) {
            String field = e.lineIndex() < 0 ? e.field() : "items[" + e.lineIndex() + "]." + e.field();
            throw BusinessException.field(field, e.lineIndex() < 0 ? e.getMessage()
                    : "Line " + (e.lineIndex() + 1) + ": " + e.getMessage());
        }
        v.setTaxTreatment(result.treatment());
        for (int i = 0; i < lines.size(); i++) {
            PricingEngine.LineResult lr = result.lines().get(i);
            QuotationItem it = v.getItems().get(i);
            it.setGrossAmount(lr.gross());
            it.setItemDiscountAmount(lr.itemDiscount());
            it.setDocumentDiscountAmount(lr.documentDiscount());
            it.setTaxableAmount(lr.taxable());
            it.setCgstRate(lr.cgstRate());
            it.setCgstAmount(lr.cgst());
            it.setSgstRate(lr.sgstRate());
            it.setSgstAmount(lr.sgst());
            it.setIgstRate(lr.igstRate());
            it.setIgstAmount(lr.igst());
            it.setTotalAmount(lr.total());
        }
        v.setSubTotal(result.subTotal());
        v.setItemDiscountTotal(result.itemDiscountTotal());
        v.setDocumentDiscountTotal(result.documentDiscountTotal());
        v.setTaxableAmount(result.taxableAmount());
        v.setCgstTotal(result.cgstTotal());
        v.setSgstTotal(result.sgstTotal());
        v.setIgstTotal(result.igstTotal());
        v.setTotalTax(result.totalTax());
        v.setRoundOff(result.roundOff());
        v.setGrandTotal(result.grandTotal());
    }

    private QuotationItem resolve(int i, QuotationDtos.ItemRequest r, QuotationVersion v, Context ctx) {
        String path = "items[" + i + "].";
        QuotationItem it = new QuotationItem();
        it.setCompanyId(ctx.company().getId());
        it.setItemType(r.itemType());
        it.setQuantity(r.quantity());
        it.setDiscountType(r.discountType() != null ? r.discountType() : PricingEngine.DiscountType.NONE);
        it.setDiscountValue(it.getDiscountType() == PricingEngine.DiscountType.NONE || r.discountValue() == null
                ? BigDecimal.ZERO.setScale(2) : r.discountValue());
        it.setShowSpecs(r.showSpecs() == null || r.showSpecs());
        String sourceCurrency;
        BigDecimal catalogueRate;
        GstClassification catalogueClassification;
        switch (r.itemType()) {
            case MACHINE -> {
                if (r.machineId() == null) {
                    throw BusinessException.field(path + "machineId", "Line " + (i + 1) + ": select a machine");
                }
                Machine m = machineRepository.findByIdAndCompanyId(r.machineId(), ctx.company().getId())
                        .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Machine not found", path + "machineId"));
                if (m.getStatus() != RecordStatus.ACTIVE && !ctx.existingMachineIds().contains(m.getId())) {
                    throw BusinessException.field(path + "machineId", "Line " + (i + 1) + ": " + m.getName() + " is inactive");
                }
                it.setMachineId(m.getId());
                it.setItemCode(m.getMachineCode());
                it.setName(blank(r.name()) != null ? r.name().trim() : m.getName());
                it.setDescription(r.description() != null ? blank(r.description()) : m.getDescription());
                it.setBrand(m.getBrand());
                it.setModelNumber(m.getModelNumber());
                it.setCategoryName(m.getCategory().getName());
                it.setHsnCode(blank(r.hsnCode()) != null ? r.hsnCode() : m.getHsnCode());
                it.setUnit(blank(r.unit()) != null ? r.unit().trim() : m.getUnit());
                it.setWarrantyText(m.warrantyText());
                it.setImageFileId(m.getImages().stream().filter(MachineImage::isPrimary).findFirst()
                        .or(() -> m.getImages().stream().findFirst()).map(MachineImage::getFileId).orElse(null));
                it.setCataloguePrice(m.getStandardPrice());
                it.setPricingType(r.pricingType() != null ? r.pricingType() : m.getPricingType());
                sourceCurrency = m.getCurrency();
                catalogueRate = m.getGstRate();
                catalogueClassification = m.getGstClassification();
                if (r.specifications() == null) {
                    copyMachineSpecs(it, m);
                }
            }
            case ACCESSORY -> {
                if (r.accessoryId() == null) {
                    throw BusinessException.field(path + "accessoryId", "Line " + (i + 1) + ": select an accessory");
                }
                Accessory a = accessoryRepository.findByIdAndCompanyId(r.accessoryId(), ctx.company().getId())
                        .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Accessory not found", path + "accessoryId"));
                if (a.getStatus() != RecordStatus.ACTIVE && !ctx.existingAccessoryIds().contains(a.getId())) {
                    throw BusinessException.field(path + "accessoryId", "Line " + (i + 1) + ": " + a.getName() + " is inactive");
                }
                it.setAccessoryId(a.getId());
                it.setItemCode(a.getAccessoryCode());
                it.setName(blank(r.name()) != null ? r.name().trim() : a.getName());
                it.setDescription(r.description() != null ? blank(r.description()) : a.getDescription());
                it.setHsnCode(blank(r.hsnCode()) != null ? r.hsnCode() : a.getHsnCode());
                it.setUnit(blank(r.unit()) != null ? r.unit().trim() : a.getUnit());
                it.setImageFileId(a.getImageFileId());
                it.setCataloguePrice(a.getStandardPrice());
                it.setPricingType(r.pricingType() != null ? r.pricingType() : a.getPricingType());
                sourceCurrency = a.getCurrency();
                catalogueRate = a.getGstRate();
                catalogueClassification = a.getGstClassification();
            }
            default -> {
                QuotationItem.ChargeType type = r.chargeType() != null ? r.chargeType() : QuotationItem.ChargeType.OTHER;
                it.setChargeType(type);
                String name = blank(r.name()) != null ? r.name().trim() : switch (type) {
                    case INSTALLATION -> "Installation & commissioning charges";
                    case TRANSPORTATION -> "Transportation charges";
                    case PACKING -> "Packing & forwarding charges";
                    case OTHER -> null;
                };
                if (name == null) {
                    throw BusinessException.field(path + "name", "Line " + (i + 1) + ": enter a description for the charge");
                }
                if (r.unitPrice() == null) {
                    throw BusinessException.field(path + "unitPrice", "Line " + (i + 1) + ": enter the charge amount");
                }
                if (r.gstClassification() == null) {
                    throw BusinessException.field(path + "gstClassification", "Line " + (i + 1) + ": select the GST treatment");
                }
                it.setName(name);
                it.setDescription(blank(r.description()));
                it.setHsnCode(blank(r.hsnCode()));
                it.setUnit(blank(r.unit()) != null ? r.unit().trim() : "Job");
                it.setPricingType(r.pricingType() != null ? r.pricingType() : PricingType.TAX_EXCLUSIVE);
                it.setShowSpecs(false);
                sourceCurrency = v.getCurrency();
                catalogueRate = BigDecimal.ZERO;
                catalogueClassification = GstClassification.TAXABLE;
            }
        }
        if (r.unitPrice() != null) {
            it.setUnitPrice(r.unitPrice());
        } else if (!sourceCurrency.equals(v.getCurrency())) {
            throw BusinessException.field(path + "unitPrice", "Line " + (i + 1) + ": the catalogue price is in "
                    + sourceCurrency + "; enter the selling price in " + v.getCurrency());
        } else {
            it.setUnitPrice(it.getCataloguePrice());
        }
        it.setGstClassification(r.gstClassification() != null ? r.gstClassification() : catalogueClassification);
        BigDecimal rate = r.gstRate() != null ? r.gstRate() : catalogueRate;
        it.setGstRate(it.getGstClassification().carriesRate() ? rate : BigDecimal.ZERO.setScale(2));
        if (r.specifications() != null) {
            int order = 0;
            for (QuotationDtos.SpecRequest s : r.specifications()) {
                addSpec(it, s.label().trim(), s.value().trim(), order += 10);
            }
        }
        return it;
    }

    private static void copyMachineSpecs(QuotationItem it, Machine m) {
        List<MachineSpecification> specs = new ArrayList<>(m.getSpecifications());
        specs.sort(Comparator.comparingInt(s -> s.getField().getDisplayOrder()));
        int order = 0;
        for (MachineSpecification s : specs) {
            if (!s.getField().isActive() || !s.getField().isShowInPdf()) {
                continue;
            }
            addSpec(it, s.getField().getLabel(),
                    SpecificationValidator.display(s.getField().getFieldType(), s.getValue(), s.getField().getUnit()),
                    order += 10);
        }
    }

    private static void addSpec(QuotationItem it, String label, String value, int order) {
        QuotationItemSpec spec = new QuotationItemSpec();
        spec.setCompanyId(it.getCompanyId());
        spec.setItem(it);
        spec.setLabel(label.length() > 120 ? label.substring(0, 120) : label);
        spec.setValue(value);
        spec.setDisplayOrder(order);
        it.getSpecs().add(spec);
    }

    private static CustomerAddress address(Customer c, Long id, CustomerAddress.Type type, String field) {
        if (id != null) {
            return c.getAddresses().stream().filter(a -> a.getId().equals(id)).findFirst()
                    .orElseThrow(() -> BusinessException.field(field, "The address does not belong to this customer"));
        }
        return c.getAddresses().stream().filter(a -> a.getAddressType() == type && a.isDefaultAddress()).findFirst()
                .orElse(null);
    }

    public static PricingEngine.SupplyType defaultSupplyType(Customer customer) {
        String cc = customer.getCountryCode();
        return cc == null || cc.isBlank() || "IN".equalsIgnoreCase(cc)
                ? PricingEngine.SupplyType.DOMESTIC : PricingEngine.SupplyType.EXPORT_WITHOUT_PAYMENT;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
