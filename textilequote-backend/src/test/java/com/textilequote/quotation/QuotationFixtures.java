package com.textilequote.quotation;

import com.fasterxml.jackson.databind.JsonNode;
import com.textilequote.TestApi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Builds customers, machines and quotation requests for integration tests through the public API. */
public final class QuotationFixtures {

    private final TestApi api;

    public QuotationFixtures(TestApi api) {
        this.api = api;
    }

    public JsonNode customer(String token, String name, String stateCode, String countryCode) throws Exception {
        Map<String, Object> c = new HashMap<>();
        c.put("customerType", "MANUFACTURER");
        c.put("companyName", name);
        c.put("contactPerson", "Purchase Head");
        c.put("stateCode", stateCode);
        c.put("countryCode", countryCode);
        c.put("country", "IN".equals(countryCode) ? "India" : "Bangladesh");
        c.put("confirmDuplicate", true);
        Map<String, Object> billing = new HashMap<>();
        billing.put("addressType", "BILLING");
        billing.put("line1", "Plot 7, Textile Park");
        billing.put("city", "City");
        billing.put("stateCode", stateCode);
        billing.put("countryCode", countryCode);
        c.put("addresses", List.of(billing));
        var r = api.post("/api/v1/customers", token, c);
        if (r.status() != 201) {
            throw new AssertionError("customer: " + r.body());
        }
        return r.data();
    }

    public long categoryId(String token, String code) throws Exception {
        for (JsonNode c : api.get("/api/v1/machine-categories", token).data()) {
            if (c.path("code").asText().equals(code)) {
                return c.path("id").asLong();
            }
        }
        throw new AssertionError(code);
    }

    public JsonNode machine(String token, String name, String price, String rate, String pricingType) throws Exception {
        Map<String, Object> m = new HashMap<>();
        m.put("name", name);
        m.put("categoryId", categoryId(token, "KNITTING"));
        m.put("standardPrice", price);
        m.put("pricingType", pricingType);
        m.put("hsnCode", "8447");
        m.put("gstClassification", "TAXABLE");
        m.put("gstRate", rate);
        m.put("specifications", Map.of("diameter", "34", "gauge", "24"));
        var r = api.post("/api/v1/machines", token, m);
        if (r.status() != 201) {
            throw new AssertionError("machine: " + r.body());
        }
        return r.data();
    }

    public static Map<String, Object> machineLine(long machineId, String qty) {
        Map<String, Object> l = new HashMap<>();
        l.put("itemType", "MACHINE");
        l.put("machineId", machineId);
        l.put("quantity", qty);
        return l;
    }

    public static Map<String, Object> chargeLine(String type, String amount, String rate) {
        Map<String, Object> l = new HashMap<>();
        l.put("itemType", "CHARGE");
        l.put("chargeType", type);
        l.put("quantity", "1");
        l.put("unitPrice", amount);
        l.put("gstClassification", "TAXABLE");
        l.put("gstRate", rate);
        return l;
    }

    @SafeVarargs
    public static Map<String, Object> request(long customerId, Map<String, Object>... lines) {
        Map<String, Object> r = new HashMap<>();
        r.put("customerId", customerId);
        r.put("items", new ArrayList<>(List.of(lines)));
        return r;
    }
}
