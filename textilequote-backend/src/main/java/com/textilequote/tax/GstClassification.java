package com.textilequote.tax;

/** GST treatment of a supply line. Only TAXABLE (and ZERO_RATED with payment of IGST) carry tax. */
public enum GstClassification {
    TAXABLE,
    EXEMPT,
    NIL_RATED,
    NON_GST,
    ZERO_RATED;

    public boolean carriesRate() {
        return this == TAXABLE || this == ZERO_RATED;
    }
}
