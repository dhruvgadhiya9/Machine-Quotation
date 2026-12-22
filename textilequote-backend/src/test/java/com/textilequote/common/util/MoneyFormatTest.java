package com.textilequote.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyFormatTest {

    @Test
    void indianGrouping() {
        assertThat(MoneyFormat.format(new BigDecimal("2950000"), "INR")).isEqualTo("₹29,50,000.00");
        assertThat(MoneyFormat.format(new BigDecimal("123456789.5"), "INR")).isEqualTo("₹12,34,56,789.50");
        assertThat(MoneyFormat.format(new BigDecimal("999.999"), "INR")).isEqualTo("₹1,000.00");
        assertThat(MoneyFormat.format(new BigDecimal("-1500"), "INR")).isEqualTo("₹-1,500.00");
        assertThat(MoneyFormat.number(new BigDecimal("12"), "INR")).isEqualTo("12.00");
    }

    @Test
    void westernGroupingForOtherCurrencies() {
        assertThat(MoneyFormat.format(new BigDecimal("1234567.8"), "USD")).isEqualTo("$1,234,567.80");
        assertThat(MoneyFormat.format(new BigDecimal("1000"), "AED")).isEqualTo("AED 1,000.00");
        assertThat(MoneyFormat.quantity(new BigDecimal("2.500"))).isEqualTo("2.5");
    }
}
