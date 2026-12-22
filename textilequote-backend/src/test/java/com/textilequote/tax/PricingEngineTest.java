package com.textilequote.tax;

import com.textilequote.tax.PricingEngine.DiscountType;
import com.textilequote.tax.PricingEngine.Input;
import com.textilequote.tax.PricingEngine.LineInput;
import com.textilequote.tax.PricingEngine.LineKind;
import com.textilequote.tax.PricingEngine.Result;
import com.textilequote.tax.PricingEngine.SupplyType;
import com.textilequote.tax.PricingEngine.TaxTreatment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingEngineTest {

    static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    static LineInput machine(String qty, String price, String rate) {
        return new LineInput(LineKind.MACHINE, d(qty), d(price), PricingType.TAX_EXCLUSIVE, DiscountType.NONE, null,
                GstClassification.TAXABLE, d(rate), "8447");
    }

    static Input domestic(String pos, List<LineInput> lines) {
        return new Input(true, "24", pos, SupplyType.DOMESTIC, DiscountType.NONE, null, false, lines);
    }

    @ParameterizedTest
    @CsvSource({
            "true, 24, 24, DOMESTIC, INTRA_STATE",
            "true, 24, 27, DOMESTIC, INTER_STATE",
            "true, 24, , DOMESTIC, INTER_STATE",
            "true, 24, 24, EXPORT_WITHOUT_PAYMENT, ZERO_RATED_LUT",
            "true, 24, 24, SEZ_WITHOUT_PAYMENT, ZERO_RATED_LUT",
            "true, 24, 24, EXPORT_WITH_PAYMENT, IGST",
            "true, 24, 24, SEZ_WITH_PAYMENT, IGST",
            "false, 24, 24, DOMESTIC, UNREGISTERED_SUPPLIER",
    })
    void treatment(boolean registered, String supplier, String pos, SupplyType type, TaxTreatment expected) {
        assertThat(PricingEngine.treatment(registered, supplier, pos, type)).isEqualTo(expected);
    }

    @Test
    void intraStateSplitsIntoCgstAndSgst() {
        Result r = PricingEngine.calculate(domestic("24", List.of(machine("2", "1250000.00", "18"))));
        assertThat(r.treatment()).isEqualTo(TaxTreatment.INTRA_STATE);
        var l = r.lines().getFirst();
        assertThat(l.gross()).isEqualByComparingTo("2500000.00");
        assertThat(l.taxable()).isEqualByComparingTo("2500000.00");
        assertThat(l.cgstRate()).isEqualByComparingTo("9");
        assertThat(l.cgst()).isEqualByComparingTo("225000.00");
        assertThat(l.sgst()).isEqualByComparingTo("225000.00");
        assertThat(l.igst()).isEqualByComparingTo("0");
        assertThat(r.grandTotal()).isEqualByComparingTo("2950000.00");
    }

    @Test
    void interStateUsesIgst() {
        Result r = PricingEngine.calculate(domestic("27", List.of(machine("1", "100000", "18"))));
        assertThat(r.treatment()).isEqualTo(TaxTreatment.INTER_STATE);
        assertThat(r.igstTotal()).isEqualByComparingTo("18000.00");
        assertThat(r.cgstTotal()).isEqualByComparingTo("0");
        assertThat(r.grandTotal()).isEqualByComparingTo("118000.00");
    }

    @Test
    void oddTaxPaiseSplitKeepsTotalExact() {
        // 0.05 tax split -> 0.03 + 0.02 (never 0.03 + 0.03)
        Result r = PricingEngine.calculate(domestic("24", List.of(machine("1", "0.28", "18"))));
        var l = r.lines().getFirst();
        assertThat(l.totalTax()).isEqualByComparingTo("0.05");
        assertThat(l.cgst().add(l.sgst())).isEqualByComparingTo("0.05");
    }

    @Test
    void inclusivePriceDerivesTaxableValueWithoutDoubleTax() {
        var line = new LineInput(LineKind.MACHINE, d("1"), d("118000.00"), PricingType.TAX_INCLUSIVE,
                DiscountType.NONE, null, GstClassification.TAXABLE, d("18"), "8447");
        Result r = PricingEngine.calculate(domestic("27", List.of(line)));
        assertThat(r.taxableAmount()).isEqualByComparingTo("100000.00");
        assertThat(r.igstTotal()).isEqualByComparingTo("18000.00");
        assertThat(r.grandTotal()).isEqualByComparingTo("118000.00");
    }

    @Test
    void inclusiveRoundingAlwaysReconcilesToEnteredAmount() {
        var line = new LineInput(LineKind.MACHINE, d("3"), d("999.99"), PricingType.TAX_INCLUSIVE,
                DiscountType.NONE, null, GstClassification.TAXABLE, d("12"), null);
        Result r = PricingEngine.calculate(domestic("24", List.of(line)));
        assertThat(r.grandTotal()).isEqualByComparingTo("2999.97");
        assertThat(r.taxableAmount().add(r.totalTax())).isEqualByComparingTo("2999.97");
    }

    @Test
    void exemptAndNilRatedLinesCarryNoTax() {
        var exempt = new LineInput(LineKind.ACCESSORY, d("1"), d("5000"), PricingType.TAX_EXCLUSIVE,
                DiscountType.NONE, null, GstClassification.EXEMPT, d("18"), null);
        var nil = new LineInput(LineKind.ACCESSORY, d("1"), d("2000"), PricingType.TAX_INCLUSIVE,
                DiscountType.NONE, null, GstClassification.NIL_RATED, d("0"), null);
        Result r = PricingEngine.calculate(domestic("24", List.of(exempt, nil)));
        assertThat(r.totalTax()).isEqualByComparingTo("0");
        assertThat(r.lines().get(0).effectiveRate()).isEqualByComparingTo("0");
        assertThat(r.grandTotal()).isEqualByComparingTo("7000.00");
    }

    @Test
    void exportUnderLutIsZeroRatedAndWithPaymentChargesIgst() {
        var lines = List.of(machine("1", "50000", "18"));
        Result lut = PricingEngine.calculate(new Input(true, "24", null, SupplyType.EXPORT_WITHOUT_PAYMENT,
                DiscountType.NONE, null, false, lines));
        assertThat(lut.totalTax()).isEqualByComparingTo("0");
        Result paid = PricingEngine.calculate(new Input(true, "24", "24", SupplyType.EXPORT_WITH_PAYMENT,
                DiscountType.NONE, null, false, lines));
        assertThat(paid.igstTotal()).isEqualByComparingTo("9000.00");
        assertThat(paid.cgstTotal()).isEqualByComparingTo("0");
    }

    @Test
    void unregisteredSupplierChargesNoGst() {
        Result r = PricingEngine.calculate(new Input(false, null, "24", SupplyType.DOMESTIC, DiscountType.NONE,
                null, false, List.of(machine("1", "1000", "18"))));
        assertThat(r.treatment()).isEqualTo(TaxTreatment.UNREGISTERED_SUPPLIER);
        assertThat(r.grandTotal()).isEqualByComparingTo("1000.00");
    }

    @Test
    void itemPercentAndFixedDiscounts() {
        var pct = new LineInput(LineKind.MACHINE, d("2"), d("1000"), PricingType.TAX_EXCLUSIVE,
                DiscountType.PERCENT, d("10"), GstClassification.TAXABLE, d("18"), null);
        var fixed = new LineInput(LineKind.ACCESSORY, d("1"), d("500"), PricingType.TAX_EXCLUSIVE,
                DiscountType.FIXED, d("800"), GstClassification.TAXABLE, d("18"), null);
        Result r = PricingEngine.calculate(domestic("27", List.of(pct, fixed)));
        assertThat(r.lines().get(0).itemDiscount()).isEqualByComparingTo("200.00");
        assertThat(r.lines().get(0).taxable()).isEqualByComparingTo("1800.00");
        // fixed discount capped at the line value
        assertThat(r.lines().get(1).itemDiscount()).isEqualByComparingTo("500.00");
        assertThat(r.lines().get(1).total()).isEqualByComparingTo("0.00");
        assertThat(r.grandTotal()).isEqualByComparingTo("2124.00");
    }

    @Test
    void fixedDocumentDiscountIsAllocatedToGoodsOnlyAndAddsUp() {
        var a = machine("1", "100000", "18");
        var b = machine("1", "50000", "12");
        var c = machine("1", "25000", "5");
        var charge = new LineInput(LineKind.CHARGE, d("1"), d("10000"), PricingType.TAX_EXCLUSIVE,
                DiscountType.NONE, null, GstClassification.TAXABLE, d("18"), "9987");
        Result r = PricingEngine.calculate(new Input(true, "24", "24", SupplyType.DOMESTIC, DiscountType.FIXED,
                d("10000"), false, List.of(a, b, c, charge)));
        BigDecimal shares = r.lines().stream().map(PricingEngine.LineResult::documentDiscount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(shares).isEqualByComparingTo("10000.00");
        assertThat(r.lines().get(0).documentDiscount()).isEqualByComparingTo("5714.29");
        assertThat(r.lines().get(1).documentDiscount()).isEqualByComparingTo("2857.14");
        assertThat(r.lines().get(2).documentDiscount()).isEqualByComparingTo("1428.57");
        assertThat(r.lines().get(3).documentDiscount()).isEqualByComparingTo("0");
        assertThat(r.documentDiscountTotal()).isEqualByComparingTo("10000.00");
        assertThat(r.taxableAmount()).isEqualByComparingTo("175000.00");
    }

    @Test
    void percentDocumentDiscountReducesTaxableValue() {
        Result r = PricingEngine.calculate(new Input(true, "24", "27", SupplyType.DOMESTIC, DiscountType.PERCENT,
                d("5"), false, List.of(machine("1", "200000", "18"))));
        assertThat(r.taxableAmount()).isEqualByComparingTo("190000.00");
        assertThat(r.igstTotal()).isEqualByComparingTo("34200.00");
    }

    @Test
    void roundOffAndTaxSummary() {
        var a = new LineInput(LineKind.MACHINE, d("1"), d("1234.56"), PricingType.TAX_EXCLUSIVE, DiscountType.NONE,
                null, GstClassification.TAXABLE, d("18"), "8447");
        var b = new LineInput(LineKind.ACCESSORY, d("1"), d("100.10"), PricingType.TAX_EXCLUSIVE, DiscountType.NONE,
                null, GstClassification.TAXABLE, d("18"), "8447");
        Result r = PricingEngine.calculate(new Input(true, "24", "24", SupplyType.DOMESTIC, DiscountType.NONE, null,
                true, List.of(a, b)));
        // 1334.66 + 240.24 = 1574.90 -> 1575.00
        assertThat(r.totalBeforeRoundOff()).isEqualByComparingTo("1574.90");
        assertThat(r.roundOff()).isEqualByComparingTo("0.10");
        assertThat(r.grandTotal()).isEqualByComparingTo("1575.00");
        assertThat(r.taxSummary()).hasSize(1);
        assertThat(r.taxSummary().getFirst().taxable()).isEqualByComparingTo("1334.66");
    }

    @Test
    void validationErrorsPointAtTheLine() {
        var bad = new LineInput(LineKind.MACHINE, d("0"), d("100"), PricingType.TAX_EXCLUSIVE, DiscountType.NONE,
                null, GstClassification.TAXABLE, d("18"), null);
        assertThatThrownBy(() -> PricingEngine.calculate(domestic("24", List.of(machine("1", "1", "18"), bad))))
                .isInstanceOfSatisfying(PricingEngine.PricingException.class, e -> {
                    assertThat(e.lineIndex()).isEqualTo(1);
                    assertThat(e.field()).isEqualTo("quantity");
                });
        var pct = new LineInput(LineKind.MACHINE, d("1"), d("100"), PricingType.TAX_EXCLUSIVE, DiscountType.PERCENT,
                d("101"), GstClassification.TAXABLE, d("18"), null);
        assertThatThrownBy(() -> PricingEngine.calculate(domestic("24", List.of(pct))))
                .hasMessageContaining("exceed 100");
        var noRate = new LineInput(LineKind.MACHINE, d("1"), d("100"), PricingType.TAX_EXCLUSIVE, DiscountType.NONE,
                null, GstClassification.TAXABLE, d("0"), null);
        assertThatThrownBy(() -> PricingEngine.calculate(domestic("24", List.of(noRate))))
                .hasMessageContaining("GST rate");
    }

    @Test
    void fractionalQuantities() {
        Result r = PricingEngine.calculate(domestic("27", List.of(machine("2.5", "333.33", "5"))));
        assertThat(r.lines().getFirst().gross()).isEqualByComparingTo("833.33");
        assertThat(r.igstTotal()).isEqualByComparingTo("41.67");
    }
}
