package com.textilequote.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * Converts amounts to words for documents. INR uses the Indian numbering system
 * (thousand, lakh, crore); other currencies use the international system (thousand, million, billion).
 */
public final class AmountInWords {

    private static final String[] ONES = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen",
            "Nineteen"};
    private static final String[] TENS = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty",
            "Ninety"};
    private static final Map<String, String[]> UNITS = Map.of(
            "INR", new String[]{"Rupees", "Paise"},
            "USD", new String[]{"US Dollars", "Cents"},
            "EUR", new String[]{"Euros", "Cents"},
            "GBP", new String[]{"Pounds Sterling", "Pence"},
            "AED", new String[]{"UAE Dirhams", "Fils"},
            "JPY", new String[]{"Japanese Yen", "Sen"},
            "CNY", new String[]{"Chinese Yuan", "Fen"});

    private AmountInWords() {
    }

    public static String of(BigDecimal amount, String currency) {
        BigDecimal value = amount.abs().setScale(2, RoundingMode.HALF_UP);
        long whole = value.longValue();
        int fraction = value.remainder(BigDecimal.ONE).movePointRight(2).intValue();
        String code = currency == null ? "INR" : currency;
        String[] names = UNITS.getOrDefault(code, new String[]{code, "Cents"});
        boolean indian = "INR".equals(code);
        StringBuilder sb = new StringBuilder();
        if (amount.signum() < 0) {
            sb.append("Minus ");
        }
        sb.append(names[0]).append(' ').append(whole == 0 ? "Zero" : indian ? indian(whole) : international(whole));
        if (fraction > 0) {
            sb.append(" and ").append(belowHundred(fraction)).append(' ').append(names[1]);
        }
        return sb.append(" Only").toString();
    }

    static String indian(long n) {
        StringBuilder sb = new StringBuilder();
        long crore = n / 10_000_000;
        long rest = n % 10_000_000;
        if (crore > 0) {
            sb.append(crore >= 100 ? indian(crore) : belowHundred((int) crore)).append(" Crore ");
        }
        long lakh = rest / 100_000;
        rest %= 100_000;
        if (lakh > 0) {
            sb.append(belowHundred((int) lakh)).append(" Lakh ");
        }
        long thousand = rest / 1000;
        rest %= 1000;
        if (thousand > 0) {
            sb.append(belowHundred((int) thousand)).append(" Thousand ");
        }
        if (rest > 0) {
            sb.append(belowThousand((int) rest));
        }
        return sb.toString().trim();
    }

    static String international(long n) {
        String[] scales = {"", " Thousand", " Million", " Billion", " Trillion"};
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (n > 0) {
            int chunk = (int) (n % 1000);
            if (chunk > 0) {
                sb.insert(0, belowThousand(chunk) + scales[i] + " ");
            }
            n /= 1000;
            i++;
        }
        return sb.toString().trim();
    }

    private static String belowThousand(int n) {
        if (n < 100) {
            return belowHundred(n);
        }
        String rest = n % 100 == 0 ? "" : " " + belowHundred(n % 100);
        return ONES[n / 100] + " Hundred" + rest;
    }

    private static String belowHundred(int n) {
        if (n < 20) {
            return ONES[n];
        }
        return TENS[n / 10] + (n % 10 == 0 ? "" : " " + ONES[n % 10]);
    }
}
