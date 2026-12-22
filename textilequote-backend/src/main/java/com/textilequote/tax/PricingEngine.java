package com.textilequote.tax;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The single source of truth for quotation money calculations (see docs/GST_CALCULATION_RULES.md).
 * Pure and stateless: no persistence, no floating point. Every amount is rounded to 2 decimals
 * with HALF_UP; derived amounts are computed so that the parts always add up to the totals.
 */
public final class PricingEngine {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWO = new BigDecimal("2");

    private PricingEngine() {
    }

    public enum SupplyType {
        DOMESTIC, SEZ_WITH_PAYMENT, SEZ_WITHOUT_PAYMENT, EXPORT_WITH_PAYMENT, EXPORT_WITHOUT_PAYMENT;

        public boolean isExportOrSez() {
            return this != DOMESTIC;
        }

        public boolean withPayment() {
            return this == SEZ_WITH_PAYMENT || this == EXPORT_WITH_PAYMENT;
        }
    }

    public enum TaxTreatment { INTRA_STATE, INTER_STATE, IGST, ZERO_RATED_LUT, UNREGISTERED_SUPPLIER }

    public enum DiscountType { NONE, PERCENT, FIXED }

    public enum LineKind {
        MACHINE, ACCESSORY, CHARGE;

        public boolean isGoods() {
            return this != CHARGE;
        }
    }

    public record LineInput(LineKind kind, BigDecimal quantity, BigDecimal unitPrice, PricingType pricingType,
                            DiscountType discountType, BigDecimal discountValue,
                            GstClassification classification, BigDecimal gstRate, String hsnCode) {
    }

    public record Input(boolean supplierRegistered, String supplierStateCode, String placeOfSupplyStateCode,
                        SupplyType supplyType, DiscountType documentDiscountType, BigDecimal documentDiscountValue,
                        boolean roundOff, List<LineInput> lines) {
    }

    public record LineResult(BigDecimal gross, BigDecimal itemDiscount, BigDecimal documentDiscount,
                             BigDecimal taxable, BigDecimal effectiveRate, BigDecimal cgstRate, BigDecimal cgst,
                             BigDecimal sgstRate, BigDecimal sgst, BigDecimal igstRate, BigDecimal igst,
                             BigDecimal totalTax, BigDecimal total) {
    }

    public record TaxSummaryRow(String hsnCode, BigDecimal rate, BigDecimal taxable, BigDecimal cgst,
                                BigDecimal sgst, BigDecimal igst, BigDecimal totalTax) {
    }

    public record Result(TaxTreatment treatment, List<LineResult> lines, BigDecimal subTotal,
                         BigDecimal itemDiscountTotal, BigDecimal documentDiscountTotal, BigDecimal totalDiscount,
                         BigDecimal taxableAmount, BigDecimal cgstTotal, BigDecimal sgstTotal, BigDecimal igstTotal,
                         BigDecimal totalTax, BigDecimal totalBeforeRoundOff, BigDecimal roundOff,
                         BigDecimal grandTotal, List<TaxSummaryRow> taxSummary) {
    }

    public static class PricingException extends RuntimeException {
        private final int lineIndex;
        private final String field;

        PricingException(int lineIndex, String field, String message) {
            super(message);
            this.lineIndex = lineIndex;
            this.field = field;
        }

        /** -1 for document-level problems. */
        public int lineIndex() {
            return lineIndex;
        }

        public String field() {
            return field;
        }
    }

    public static TaxTreatment treatment(boolean supplierRegistered, String supplierStateCode,
                                         String placeOfSupplyStateCode, SupplyType supplyType) {
        if (!supplierRegistered) {
            return TaxTreatment.UNREGISTERED_SUPPLIER;
        }
        SupplyType type = supplyType == null ? SupplyType.DOMESTIC : supplyType;
        if (type.isExportOrSez()) {
            return type.withPayment() ? TaxTreatment.IGST : TaxTreatment.ZERO_RATED_LUT;
        }
        if (supplierStateCode != null && supplierStateCode.equals(placeOfSupplyStateCode)) {
            return TaxTreatment.INTRA_STATE;
        }
        return TaxTreatment.INTER_STATE;
    }

    /** The rate actually charged on a line under the given treatment. */
    public static BigDecimal effectiveRate(TaxTreatment treatment, GstClassification classification, BigDecimal rate) {
        BigDecimal r = rate == null ? BigDecimal.ZERO : rate;
        return switch (treatment) {
            case UNREGISTERED_SUPPLIER, ZERO_RATED_LUT -> BigDecimal.ZERO;
            case IGST -> classification.carriesRate() ? r : BigDecimal.ZERO;
            case INTRA_STATE, INTER_STATE -> classification == GstClassification.TAXABLE ? r : BigDecimal.ZERO;
        };
    }

    public static Result calculate(Input in) {
        TaxTreatment treatment = treatment(in.supplierRegistered(), in.supplierStateCode(),
                in.placeOfSupplyStateCode(), in.supplyType());
        int n = in.lines().size();
        BigDecimal[] gross = new BigDecimal[n];
        BigDecimal[] itemDiscount = new BigDecimal[n];
        BigDecimal[] net = new BigDecimal[n];

        for (int i = 0; i < n; i++) {
            LineInput l = in.lines().get(i);
            validate(i, l);
            gross[i] = money(l.quantity().multiply(l.unitPrice()));
            itemDiscount[i] = discount(i, gross[i], l.discountType(), l.discountValue());
            net[i] = gross[i].subtract(itemDiscount[i]);
        }

        BigDecimal[] docShare = allocateDocumentDiscount(in, net);

        List<LineResult> results = new ArrayList<>(n);
        Map<String, BigDecimal[]> summary = new LinkedHashMap<>();
        BigDecimal subTotal = zero(), itemDiscTotal = zero(), docDiscTotal = zero(), taxableTotal = zero();
        BigDecimal cgstTotal = zero(), sgstTotal = zero(), igstTotal = zero();

        for (int i = 0; i < n; i++) {
            LineInput l = in.lines().get(i);
            BigDecimal amount = net[i].subtract(docShare[i]);
            BigDecimal rate = effectiveRate(treatment, l.classification(), l.gstRate());
            BigDecimal taxable;
            BigDecimal tax;
            if (rate.signum() == 0) {
                taxable = amount;
                tax = zero();
            } else if (l.pricingType() == PricingType.TAX_INCLUSIVE) {
                taxable = amount.multiply(HUNDRED).divide(HUNDRED.add(rate), SCALE, ROUNDING);
                tax = amount.subtract(taxable);
            } else {
                taxable = amount;
                tax = money(taxable.multiply(rate).divide(HUNDRED, 10, ROUNDING));
            }
            BigDecimal cgst = zero(), sgst = zero(), igst = zero();
            BigDecimal cgstRate = zero(), sgstRate = zero(), igstRate = zero();
            if (rate.signum() > 0) {
                if (treatment == TaxTreatment.INTRA_STATE) {
                    cgst = tax.divide(TWO, SCALE, ROUNDING);
                    sgst = tax.subtract(cgst);
                    cgstRate = rate.divide(TWO, 3, ROUNDING).stripTrailingZeros();
                    sgstRate = cgstRate;
                } else {
                    igst = tax;
                    igstRate = rate;
                }
            }
            BigDecimal total = taxable.add(tax);
            results.add(new LineResult(gross[i], itemDiscount[i], docShare[i], taxable, rate, scale(cgstRate), cgst,
                    scale(sgstRate), sgst, scale(igstRate), igst, tax, total));

            subTotal = subTotal.add(gross[i]);
            itemDiscTotal = itemDiscTotal.add(itemDiscount[i]);
            docDiscTotal = docDiscTotal.add(docShare[i]);
            taxableTotal = taxableTotal.add(taxable);
            cgstTotal = cgstTotal.add(cgst);
            sgstTotal = sgstTotal.add(sgst);
            igstTotal = igstTotal.add(igst);

            String hsn = l.hsnCode() == null || l.hsnCode().isBlank() ? "" : l.hsnCode();
            String key = hsn + "|" + rate.stripTrailingZeros().toPlainString();
            BigDecimal[] row = summary.computeIfAbsent(key, k -> new BigDecimal[]{zero(), zero(), zero(), zero()});
            row[0] = row[0].add(taxable);
            row[1] = row[1].add(cgst);
            row[2] = row[2].add(sgst);
            row[3] = row[3].add(igst);
        }

        BigDecimal totalTax = cgstTotal.add(sgstTotal).add(igstTotal);
        BigDecimal beforeRound = taxableTotal.add(totalTax);
        BigDecimal roundOff = in.roundOff()
                ? beforeRound.setScale(0, ROUNDING).setScale(SCALE, ROUNDING).subtract(beforeRound)
                : zero();
        BigDecimal grand = beforeRound.add(roundOff);

        List<TaxSummaryRow> taxSummary = new ArrayList<>();
        summary.forEach((key, v) -> {
            String[] parts = key.split("\\|", -1);
            taxSummary.add(new TaxSummaryRow(parts[0].isEmpty() ? null : parts[0], scale(new BigDecimal(parts[1])),
                    v[0], v[1], v[2], v[3], v[1].add(v[2]).add(v[3])));
        });

        return new Result(treatment, results, subTotal, itemDiscTotal, docDiscTotal, itemDiscTotal.add(docDiscTotal),
                taxableTotal, cgstTotal, sgstTotal, igstTotal, totalTax, beforeRound, roundOff, grand, taxSummary);
    }

    private static BigDecimal[] allocateDocumentDiscount(Input in, BigDecimal[] net) {
        int n = net.length;
        BigDecimal[] share = new BigDecimal[n];
        java.util.Arrays.fill(share, zero());
        DiscountType type = in.documentDiscountType() == null ? DiscountType.NONE : in.documentDiscountType();
        BigDecimal value = in.documentDiscountValue() == null ? BigDecimal.ZERO : in.documentDiscountValue();
        if (type == DiscountType.NONE || value.signum() == 0) {
            return share;
        }
        if (value.signum() < 0) {
            throw new PricingException(-1, "documentDiscountValue", "Discount cannot be negative");
        }
        if (type == DiscountType.PERCENT) {
            if (value.compareTo(HUNDRED) > 0) {
                throw new PricingException(-1, "documentDiscountValue", "Discount percentage cannot exceed 100");
            }
            for (int i = 0; i < n; i++) {
                if (in.lines().get(i).kind().isGoods()) {
                    share[i] = money(net[i].multiply(value).divide(HUNDRED, 10, ROUNDING));
                }
            }
            return share;
        }
        BigDecimal goodsNet = zero();
        int last = -1;
        for (int i = 0; i < n; i++) {
            if (in.lines().get(i).kind().isGoods() && net[i].signum() > 0) {
                goodsNet = goodsNet.add(net[i]);
                last = i;
            }
        }
        if (last < 0) {
            throw new PricingException(-1, "documentDiscountValue",
                    "A fixed discount needs at least one machine or accessory with a value");
        }
        BigDecimal amount = money(value).min(goodsNet);
        BigDecimal allocated = zero();
        for (int i = 0; i < n; i++) {
            if (!in.lines().get(i).kind().isGoods() || net[i].signum() <= 0) {
                continue;
            }
            if (i == last) {
                share[i] = amount.subtract(allocated);
            } else {
                share[i] = amount.multiply(net[i]).divide(goodsNet, SCALE, ROUNDING);
                allocated = allocated.add(share[i]);
            }
        }
        return share;
    }

    private static BigDecimal discount(int i, BigDecimal gross, DiscountType type, BigDecimal value) {
        DiscountType t = type == null ? DiscountType.NONE : type;
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        if (t == DiscountType.NONE || v.signum() == 0) {
            return zero();
        }
        if (v.signum() < 0) {
            throw new PricingException(i, "discountValue", "Discount cannot be negative");
        }
        if (t == DiscountType.PERCENT) {
            if (v.compareTo(HUNDRED) > 0) {
                throw new PricingException(i, "discountValue", "Discount percentage cannot exceed 100");
            }
            return money(gross.multiply(v).divide(HUNDRED, 10, ROUNDING));
        }
        return money(v).min(gross);
    }

    private static void validate(int i, LineInput l) {
        Objects.requireNonNull(l.kind(), "kind");
        if (l.quantity() == null || l.quantity().signum() <= 0) {
            throw new PricingException(i, "quantity", "Quantity must be greater than 0");
        }
        if (l.unitPrice() == null || l.unitPrice().signum() < 0) {
            throw new PricingException(i, "unitPrice", "Price cannot be negative");
        }
        if (l.classification() == null) {
            throw new PricingException(i, "gstClassification", "GST treatment is required");
        }
        BigDecimal rate = l.gstRate() == null ? BigDecimal.ZERO : l.gstRate();
        if (rate.signum() < 0 || rate.compareTo(HUNDRED) > 0) {
            throw new PricingException(i, "gstRate", "GST rate must be between 0 and 100");
        }
        if (l.classification() == GstClassification.TAXABLE && rate.signum() == 0) {
            throw new PricingException(i, "gstRate", "Taxable items need a GST rate above 0");
        }
    }

    public static BigDecimal money(BigDecimal v) {
        return v.setScale(SCALE, ROUNDING);
    }

    private static BigDecimal scale(BigDecimal v) {
        return v.setScale(Math.max(2, v.scale()), ROUNDING);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE);
    }
}
