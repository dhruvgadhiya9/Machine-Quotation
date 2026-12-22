package com.textilequote.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/** Document formatting of amounts: Indian digit grouping (12,34,567.89) for INR, western grouping otherwise. */
public final class MoneyFormat {

    private static final Map<String, String> SYMBOLS = Map.of("INR", "₹", "USD", "$", "EUR", "€", "GBP", "£",
            "JPY", "¥", "CNY", "¥");

    private MoneyFormat() {
    }

    public static String symbol(String currency) {
        return SYMBOLS.getOrDefault(currency, currency + " ");
    }

    public static String format(BigDecimal amount, String currency) {
        if (amount == null) {
            return "";
        }
        return symbol(currency) + number(amount, currency);
    }

    /** Grouped number with 2 decimals, no symbol. */
    public static String number(BigDecimal amount, String currency) {
        if (amount == null) {
            return "";
        }
        BigDecimal v = amount.setScale(2, RoundingMode.HALF_UP);
        boolean negative = v.signum() < 0;
        String plain = v.abs().toPlainString();
        int dot = plain.indexOf('.');
        String whole = plain.substring(0, dot);
        String fraction = plain.substring(dot);
        String grouped = "INR".equals(currency) || currency == null ? indian(whole) : western(whole);
        return (negative ? "-" : "") + grouped + fraction;
    }

    static String indian(String digits) {
        if (digits.length() <= 3) {
            return digits;
        }
        String last3 = digits.substring(digits.length() - 3);
        String rest = digits.substring(0, digits.length() - 3);
        StringBuilder sb = new StringBuilder();
        int first = rest.length() % 2;
        if (first > 0) {
            sb.append(rest, 0, first);
        }
        for (int i = first; i < rest.length(); i += 2) {
            if (!sb.isEmpty()) {
                sb.append(',');
            }
            sb.append(rest, i, i + 2);
        }
        return sb + "," + last3;
    }

    static String western(String digits) {
        StringBuilder sb = new StringBuilder();
        int lead = digits.length() % 3;
        if (lead > 0) {
            sb.append(digits, 0, lead);
        }
        for (int i = lead; i < digits.length(); i += 3) {
            if (!sb.isEmpty()) {
                sb.append(',');
            }
            sb.append(digits, i, i + 3);
        }
        return sb.toString();
    }

    /** Quantity without trailing zeros (2, 2.5, 0.125). */
    public static String quantity(BigDecimal q) {
        return q == null ? "" : q.stripTrailingZeros().toPlainString();
    }

    /** Rate without trailing zeros (18, 2.5). */
    public static String rate(BigDecimal r) {
        return r == null ? "" : r.stripTrailingZeros().toPlainString();
    }
}
