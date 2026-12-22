package com.textilequote.pdf;

import com.textilequote.common.util.MoneyFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatting helpers exposed to PDF templates as {@code fmt}. */
public class PdfFormat {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final String currency;

    public PdfFormat(String currency) {
        this.currency = currency;
    }

    public String money(BigDecimal v) {
        return MoneyFormat.format(v, currency);
    }

    public String amount(BigDecimal v) {
        return MoneyFormat.number(v, currency);
    }

    public String qty(BigDecimal v) {
        return MoneyFormat.quantity(v);
    }

    public String rate(BigDecimal v) {
        return v == null ? "" : MoneyFormat.rate(v) + "%";
    }

    public String date(LocalDate d) {
        return d == null ? "" : DATE.format(d);
    }

    public boolean has(String s) {
        return s != null && !s.isBlank();
    }

    public boolean positive(BigDecimal v) {
        return v != null && v.signum() > 0;
    }

    public boolean nonZero(BigDecimal v) {
        return v != null && v.signum() != 0;
    }

    public BigDecimal sum(BigDecimal a, BigDecimal b) {
        return (a == null ? BigDecimal.ZERO : a).add(b == null ? BigDecimal.ZERO : b);
    }

    public String symbol() {
        return MoneyFormat.symbol(currency).trim();
    }
}
