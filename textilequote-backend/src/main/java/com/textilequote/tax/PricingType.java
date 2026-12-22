package com.textilequote.tax;

public enum PricingType {
    /** Price excludes GST; tax is added on top. */
    TAX_EXCLUSIVE,
    /** Price includes GST; the taxable value is derived from it (no double taxation). */
    TAX_INCLUSIVE
}
