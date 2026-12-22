package com.textilequote.common.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CsvTest {

    @Test
    void escapesAndNeutralisesFormulas() {
        String out = new Csv().row("Name, Ltd", "say \"hi\"", "=HYPERLINK(\"x\")", new BigDecimal("-12.50"), null, "+91 98", "ok")
                .toString();
        assertThat(out).startsWith("\uFEFF")
                .contains("\"Name, Ltd\",\"say \"\"hi\"\"\",\"'=HYPERLINK(\"\"x\"\")\",-12.50,,'+91 98,ok\r\n");
    }
}
