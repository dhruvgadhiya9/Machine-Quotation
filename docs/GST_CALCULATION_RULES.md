# GST & Pricing Calculation Rules

Implemented in `com.textilequote.tax.PricingEngine` (backend only). Web and mobile call
`POST /api/v1/quotations/calculate`; they never compute money themselves.

All arithmetic uses `BigDecimal`; every stored amount is rounded to 2 decimals, `RoundingMode.HALF_UP`.

## 1. Tax treatment (per quotation)

| Condition | Treatment | Tax applied |
|---|---|---|
| Supplier has no GSTIN | `UNREGISTERED_SUPPLIER` | none |
| Supply type `EXPORT_WITHOUT_PAYMENT` / `SEZ_WITHOUT_PAYMENT` (LUT/bond) | `ZERO_RATED_LUT` | none |
| Supply type `EXPORT_WITH_PAYMENT` / `SEZ_WITH_PAYMENT` | `IGST` | IGST |
| Domestic, supplier state code = place-of-supply state code | `INTRA_STATE` | CGST + SGST (rate / 2 each) |
| Domestic, different state codes | `INTER_STATE` | IGST |

* **Place of supply** = shipping address state code → billing address state code → customer state code.
* Default supply type: `DOMESTIC` when customer country is India, otherwise `EXPORT_WITHOUT_PAYMENT`
  (user may override).
* GST rates and classifications are data (catalogue + `tax_rates` configured per company),
  never hard-coded business rules.

## 2. Line classification

`TAXABLE` uses the line's rate; `EXEMPT`, `NIL_RATED`, `NON_GST` always carry 0 tax;
`ZERO_RATED` carries 0 tax unless the supply is with payment of IGST.

## 3. Per-line computation

```
gross            = quantity × unitPrice
itemDiscount     = PERCENT: gross × value / 100   | FIXED: value (whole line)  — capped at gross
net              = gross − itemDiscount
docDiscountShare = allocated document discount (see §4)
netAfterDoc      = net − docDiscountShare

TAX_EXCLUSIVE:   taxable = netAfterDoc
                 tax     = taxable × effectiveRate / 100
TAX_INCLUSIVE:   taxable = netAfterDoc × 100 / (100 + effectiveRate)   (no double taxation)
                 tax     = netAfterDoc − taxable
INTRA_STATE:     cgst = round(tax / 2), sgst = tax − cgst
INTER_STATE/IGST:igst = tax
lineTotal        = taxable + tax
```

If the effective rate is 0 (exempt line or zero-rated treatment) an inclusive price is treated as the
net amount.

## 4. Document discount

Applied to **goods lines** (machines and accessories) before tax, which reduces the taxable value.

* `PERCENT`: each goods line gets `net × pct / 100`.
* `FIXED`: allocated proportionally to each goods line's `net`; the last line absorbs the rounding
  remainder so the shares add up exactly. Capped at the goods net total.

Additional charges (installation, transportation, packing, other) are not discounted by the
document discount; they carry their own item discount and tax configuration.

## 5. Totals

```
subTotal        = Σ gross
totalDiscount   = Σ itemDiscount + Σ docDiscountShare
taxableAmount   = Σ taxable
cgst/sgst/igst  = Σ per line
totalBeforeRound= taxableAmount + totalTax
roundOff        = rounding enabled ? round(totalBeforeRound, 0) − totalBeforeRound : 0
grandTotal      = totalBeforeRound + roundOff
```

A tax summary grouped by HSN code + rate is produced for the PDF. Amount in words uses the Indian
numbering system (thousand, lakh, crore) for INR.

Quotation value is **not** revenue: reports label it "quoted value".
