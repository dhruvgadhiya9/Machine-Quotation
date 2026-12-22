package com.textilequote.quotation;

import com.fasterxml.jackson.databind.JsonNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static com.textilequote.quotation.QuotationFixtures.chargeLine;
import static com.textilequote.quotation.QuotationFixtures.machineLine;
import static com.textilequote.quotation.QuotationFixtures.request;
import static org.assertj.core.api.Assertions.assertThat;

class QuotationIT extends AbstractIntegrationTest {

    QuotationFixtures fx;

    @BeforeEach
    void setUp() {
        fx = new QuotationFixtures(api);
    }

    @Test
    void calculateAndCreateDraftWithServerSidePricing() throws Exception {
        TestApi.Session owner = api.registerCompany("Quote Co"); // GSTIN state 24 (Gujarat)
        String t = owner.accessToken();
        long gujarat = fx.customer(t, "Surat Knits", "24", "IN").path("id").asLong();
        long maharashtra = fx.customer(t, "Bhiwandi Fabrics", "27", "IN").path("id").asLong();
        JsonNode machine = fx.machine(t, "SJ 34 Knitting", "1250000.00", "18", "TAX_EXCLUSIVE");
        long machineId = machine.path("id").asLong();

        // intra-state: CGST + SGST; specs copied from the catalogue
        var calc = api.post("/api/v1/quotations/calculate", t,
                request(gujarat, machineLine(machineId, "2"), chargeLine("INSTALLATION", "25000", "18")));
        assertThat(calc.status()).isEqualTo(200);
        JsonNode v = calc.data();
        assertThat(v.path("taxTreatment").asText()).isEqualTo("INTRA_STATE");
        assertThat(v.path("totals").path("cgstTotal").decimalValue()).isEqualByComparingTo("227250.00");
        assertThat(v.path("totals").path("sgstTotal").decimalValue()).isEqualByComparingTo("227250.00");
        assertThat(v.path("totals").path("grandTotal").decimalValue()).isEqualByComparingTo("2979500.00");
        assertThat(v.path("totals").path("amountInWords").asText()).isEqualTo("Rupees Twenty Nine Lakh Seventy Nine Thousand Five Hundred Only");
        JsonNode line = v.path("items").get(0);
        assertThat(line.path("name").asText()).isEqualTo("SJ 34 Knitting");
        assertThat(line.path("cataloguePrice").decimalValue()).isEqualByComparingTo("1250000.00");
        assertThat(line.path("specifications").get(0).path("value").asText()).isEqualTo("34 inch");
        assertThat(v.path("items").get(1).path("name").asText()).isEqualTo("Installation & commissioning charges");

        // inter-state with a document discount; the client-sent "name" for a catalogue price is ignored
        Map<String, Object> req = request(maharashtra, machineLine(machineId, "1"));
        req.put("documentDiscountType", "FIXED");
        req.put("documentDiscountValue", "50000");
        req.put("paymentTerms", "40% advance, balance before dispatch");
        var created = api.post("/api/v1/quotations", t, req);
        assertThat(created.status()).isEqualTo(201);
        JsonNode q = created.data();
        int year = LocalDate.now(ZoneId.of("Asia/Kolkata")).getYear();
        assertThat(q.path("quotationNumber").asText()).isEqualTo("QT-" + year + "-0001");
        assertThat(q.path("status").asText()).isEqualTo("DRAFT");
        assertThat(q.path("current").path("taxTreatment").asText()).isEqualTo("INTER_STATE");
        assertThat(q.path("current").path("totals").path("taxableAmount").decimalValue()).isEqualByComparingTo("1200000.00");
        assertThat(q.path("current").path("totals").path("igstTotal").decimalValue()).isEqualByComparingTo("216000.00");
        assertThat(q.path("grandTotal").decimalValue()).isEqualByComparingTo("1416000.00");
        assertThat(q.path("current").path("billingAddress").asText()).contains("Textile Park");
        assertThat(q.path("actions").path("canEdit").asBoolean()).isTrue();

        // second quotation gets the next number
        var second = api.post("/api/v1/quotations", t, request(gujarat, machineLine(machineId, "1")));
        assertThat(second.data().path("quotationNumber").asText()).isEqualTo("QT-" + year + "-0002");

        // update with the current version succeeds, a stale version is rejected
        long id = q.path("id").asLong();
        Map<String, Object> upd = request(maharashtra, machineLine(machineId, "3"));
        upd.put("version", q.path("version").asLong());
        var updated = api.put("/api/v1/quotations/" + id, t, upd);
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.data().path("grandTotal").decimalValue()).isEqualByComparingTo("4425000.00");
        assertThat(api.put("/api/v1/quotations/" + id, t, upd).status()).isEqualTo(409);

        // listing, search and customer history
        assertThat(api.get("/api/v1/quotations?q=Bhiwandi", t).data().path("totalElements").asInt()).isEqualTo(1);
        assertThat(api.get("/api/v1/quotations?status=DRAFT", t).data().path("totalElements").asInt()).isEqualTo(2);
        assertThat(api.get("/api/v1/customers/" + gujarat + "/quotations", t).data().path("totalElements").asInt()).isEqualTo(1);
        assertThat(api.get("/api/v1/quotations/" + id + "/history", t).data().get(0).path("toStatus").asText()).isEqualTo("DRAFT");

        // a quoted machine cannot be deleted
        assertThat(api.delete("/api/v1/machines/" + machineId, t).status()).isEqualTo(409);
    }

    @Test
    void inclusivePricingExportDefaultsAndValidation() throws Exception {
        TestApi.Session owner = api.registerCompany("Export Co");
        String t = owner.accessToken();
        long dhaka = fx.customer(t, "Dhaka Apparels", "", "BD").path("id").asLong();
        long local = fx.customer(t, "Ahmedabad Mills", "24", "IN").path("id").asLong();
        long incl = fx.machine(t, "Inclusive Machine", "118000", "18", "TAX_INCLUSIVE").path("id").asLong();
        // listings work when nothing has an image yet
        assertThat(api.get("/api/v1/machines", t).status()).isEqualTo(200);
        api.post("/api/v1/accessories", t, Map.of("name", "Creel", "standardPrice", "100", "pricingType",
                "TAX_EXCLUSIVE", "gstClassification", "TAXABLE", "gstRate", "18"));
        assertThat(api.get("/api/v1/accessories", t).status()).isEqualTo(200);

        var local1 = api.post("/api/v1/quotations/calculate", t, request(local, machineLine(incl, "1")));
        assertThat(local1.data().path("totals").path("taxableAmount").decimalValue()).isEqualByComparingTo("100000.00");
        assertThat(local1.data().path("totals").path("grandTotal").decimalValue()).isEqualByComparingTo("118000.00");

        var export = api.post("/api/v1/quotations/calculate", t, request(dhaka, machineLine(incl, "1")));
        assertThat(export.data().path("supplyType").asText()).isEqualTo("EXPORT_WITHOUT_PAYMENT");
        assertThat(export.data().path("taxTreatment").asText()).isEqualTo("ZERO_RATED_LUT");
        assertThat(export.data().path("totals").path("totalTax").decimalValue()).isEqualByComparingTo("0");

        // percentage over 100 is rejected with a line-specific field
        Map<String, Object> line = machineLine(incl, "1");
        line.put("discountType", "PERCENT");
        line.put("discountValue", "150");
        var bad = api.post("/api/v1/quotations/calculate", t, request(local, line));
        assertThat(bad.status()).isEqualTo(400);
        assertThat(bad.body().path("errors").get(0).path("field").asText()).isEqualTo("items[0].discountValue");

        // unknown machine id from another tenant -> 404
        TestApi.Session other = api.registerCompany("Other Co");
        long foreign = fx.machine(other.accessToken(), "Foreign", "1000", "18", "TAX_EXCLUSIVE").path("id").asLong();
        assertThat(api.post("/api/v1/quotations/calculate", t, request(local, machineLine(foreign, "1"))).status())
                .isEqualTo(404);
    }

    @Test
    void ownVisibilityAndTenantIsolation() throws Exception {
        TestApi.Session owner = api.registerCompany("Team Co");
        String t = owner.accessToken();
        long customer = fx.customer(t, "Team Customer", "24", "IN").path("id").asLong();
        long machine = fx.machine(t, "Team Machine", "50000", "12", "TAX_EXCLUSIVE").path("id").asLong();
        TestApi.Session exec1 = api.createEmployee(t, "SALES_EXECUTIVE");
        TestApi.Session exec2 = api.createEmployee(t, "SALES_EXECUTIVE");

        long q1 = api.post("/api/v1/quotations", exec1.accessToken(), request(customer, machineLine(machine, "1")))
                .data().path("id").asLong();
        api.post("/api/v1/quotations", exec2.accessToken(), request(customer, machineLine(machine, "1")));

        // each executive sees only their own; the owner sees both
        assertThat(api.get("/api/v1/quotations", exec1.accessToken()).data().path("totalElements").asInt()).isEqualTo(1);
        assertThat(api.get("/api/v1/quotations", t).data().path("totalElements").asInt()).isEqualTo(2);
        assertThat(api.get("/api/v1/quotations/" + q1, exec2.accessToken()).status()).isEqualTo(404);
        Map<String, Object> upd = request(customer, machineLine(machine, "2"));
        assertThat(api.put("/api/v1/quotations/" + q1, exec2.accessToken(), upd).status()).isEqualTo(404);

        // another company cannot see or change it
        TestApi.Session intruder = api.registerCompany("Intruder Co");
        assertThat(api.get("/api/v1/quotations/" + q1, intruder.accessToken()).status()).isEqualTo(404);
        assertThat(api.get("/api/v1/quotations", intruder.accessToken()).data().path("totalElements").asInt()).isZero();
        // and cannot quote the first company's customer
        long theirMachine = fx.machine(intruder.accessToken(), "M", "1000", "18", "TAX_EXCLUSIVE").path("id").asLong();
        assertThat(api.post("/api/v1/quotations", intruder.accessToken(),
                request(customer, machineLine(theirMachine, "1"))).status()).isEqualTo(404);

        // catalogue managers cannot create quotations
        TestApi.Session cat = api.createEmployee(t, "CATALOGUE_MANAGER");
        assertThat(api.post("/api/v1/quotations", cat.accessToken(), request(customer, machineLine(machine, "1")))
                .status()).isEqualTo(403);
        assertThat(api.get("/api/v1/quotation-templates", t).data().size()).isEqualTo(3);
    }
}
