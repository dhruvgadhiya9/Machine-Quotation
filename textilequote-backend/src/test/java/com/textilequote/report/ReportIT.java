package com.textilequote.report;

import com.fasterxml.jackson.databind.JsonNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import com.textilequote.quotation.QuotationFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static com.textilequote.quotation.QuotationFixtures.machineLine;
import static com.textilequote.quotation.QuotationFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class ReportIT extends AbstractIntegrationTest {

    QuotationFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new QuotationFixtures(api);
    }

    @Test
    void dashboardAndReportsReflectQuotationsWithinScope() throws Exception {
        TestApi.Session owner = api.registerCompany("Report Co");
        String t = owner.accessToken();
        TestApi.Session exec = api.createEmployee(t, "SALES_EXECUTIVE");
        long customer = fx.customer(t, "Report Customer", "27", "IN").path("id").asLong();
        long machine = fx.machine(t, "Report Machine", "100000", "18", "TAX_EXCLUSIVE").path("id").asLong();

        // owner: one accepted (118000), one issued (236000); exec: one draft
        long a = api.post("/api/v1/quotations", t, request(customer, machineLine(machine, "1"))).data().path("id").asLong();
        api.post("/api/v1/quotations/" + a + "/issue", t, null);
        api.post("/api/v1/quotations/" + a + "/status", t, Map.of("status", "ACCEPTED", "comment", "PO 12"));
        long b = api.post("/api/v1/quotations", t, request(customer, machineLine(machine, "2"))).data().path("id").asLong();
        api.post("/api/v1/quotations/" + b + "/issue", t, null);
        api.post("/api/v1/quotations", exec.accessToken(), request(customer, machineLine(machine, "3")));

        JsonNode d = api.get("/api/v1/dashboard", t).data();
        assertThat(d.path("companyWide").asBoolean()).isTrue();
        JsonNode k = d.path("kpis");
        assertThat(k.path("created").asLong()).isEqualTo(3);
        assertThat(k.path("quoted").asLong()).isEqualTo(2);
        assertThat(k.path("accepted").asLong()).isEqualTo(1);
        assertThat(k.path("winRatePercent").decimalValue()).isEqualByComparingTo("100.0");
        assertThat(k.path("quotedValue").get(0).path("amount").decimalValue()).isEqualByComparingTo("354000.00");
        assertThat(k.path("acceptedValue").get(0).path("amount").decimalValue()).isEqualByComparingTo("118000.00");
        assertThat(k.path("openPipeline").get(0).path("amount").decimalValue()).isEqualByComparingTo("236000.00");
        assertThat(d.path("trend").size()).isEqualTo(12);
        assertThat(d.path("trend").get(11).path("created").asLong()).isEqualTo(3);
        assertThat(d.path("topMachines").get(0).path("quantity").decimalValue()).isEqualByComparingTo("3");
        assertThat(d.path("recent").size()).isEqualTo(3);

        // the executive sees only their own figures
        JsonNode own = api.get("/api/v1/dashboard", exec.accessToken()).data();
        assertThat(own.path("companyWide").asBoolean()).isFalse();
        assertThat(own.path("kpis").path("created").asLong()).isEqualTo(1);
        assertThat(own.path("kpis").path("quoted").asLong()).isZero();
        // and has no access to reports
        assertThat(api.get("/api/v1/reports/sales", exec.accessToken()).status()).isEqualTo(403);

        var register = api.get("/api/v1/reports/quotations?status=ISSUED,ACCEPTED", t).data();
        assertThat(register.path("totalElements").asLong()).isEqualTo(2);
        assertThat(register.path("content").get(0).path("totalTax").decimalValue()).isPositive();

        assertThat(api.get("/api/v1/reports/sales", t).data().size()).isEqualTo(2);
        JsonNode tax = api.get("/api/v1/reports/tax", t).data();
        assertThat(tax.get(0).path("taxableAmount").decimalValue()).isEqualByComparingTo("300000.00");
        assertThat(tax.get(0).path("totalTax").decimalValue()).isEqualByComparingTo("54000.00");
        assertThat(api.get("/api/v1/reports/machines", t).data().get(0).path("acceptedQuantity").decimalValue())
                .isEqualByComparingTo("1");
        assertThat(api.get("/api/v1/reports/customers", t).data().get(0).path("quotations").asLong()).isEqualTo(3);

        var csv = api.raw(get("/api/v1/reports/quotations/export"), t).getResponse();
        assertThat(csv.getStatus()).isEqualTo(200);
        assertThat(csv.getContentType()).startsWith("text/csv");
        String body = new String(csv.getContentAsByteArray(), StandardCharsets.UTF_8);
        assertThat(body.lines().count()).isEqualTo(4);
        assertThat(body).contains("Quotation no.").contains("Report Customer").contains("118000.00");
        assertThat(api.raw(get("/api/v1/reports/unknown/export"), t).getResponse().getStatus()).isEqualTo(404);
        assertThat(api.get("/api/v1/dashboard?from=2026-12-31&to=2026-01-01", t).status()).isEqualTo(400);

        // a different company sees nothing of this
        TestApi.Session other = api.registerCompany("Other Report Co");
        assertThat(api.get("/api/v1/dashboard", other.accessToken()).data().path("kpis").path("created").asLong()).isZero();

        // audit log: names resolved, export recorded
        JsonNode logs = api.get("/api/v1/audit-logs?entityType=REPORT", t).data().path("content");
        assertThat(logs.get(0).path("action").asText()).isEqualTo("EXPORTED");
        assertThat(logs.get(0).path("userName").asText()).isNotBlank();
        assertThat(api.get("/api/v1/audit-logs/entity-types", t).data().toString()).contains("QUOTATION");
        var auditCsv = api.raw(get("/api/v1/audit-logs/export?entityType=QUOTATION"), t).getResponse();
        assertThat(auditCsv.getStatus()).isEqualTo(200);
        assertThat(new String(auditCsv.getContentAsByteArray(), StandardCharsets.UTF_8)).contains("ISSUED");
    }
}
