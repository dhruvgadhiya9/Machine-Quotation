package com.textilequote.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AmountInWordsTest {

    @Test
    void indianNumberingSystem() {
        assertThat(AmountInWords.of(new BigDecimal("2950000.00"), "INR"))
                .isEqualTo("Rupees Twenty Nine Lakh Fifty Thousand Only");
        assertThat(AmountInWords.of(new BigDecimal("123456789.50"), "INR"))
                .isEqualTo("Rupees Twelve Crore Thirty Four Lakh Fifty Six Thousand Seven Hundred Eighty Nine and Fifty Paise Only");
        assertThat(AmountInWords.of(new BigDecimal("101"), "INR")).isEqualTo("Rupees One Hundred One Only");
        assertThat(AmountInWords.of(BigDecimal.ZERO, "INR")).isEqualTo("Rupees Zero Only");
    }

    @Test
    void internationalSystemForOtherCurrencies() {
        assertThat(AmountInWords.of(new BigDecimal("1250000.05"), "USD"))
                .isEqualTo("US Dollars One Million Two Hundred Fifty Thousand and Five Cents Only");
    }
}
