package com.textilequote.machine;

import com.fasterxml.jackson.databind.JsonNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MachineCatalogueIT extends AbstractIntegrationTest {

    static final byte[] PDF = "%PDF-1.4\n%test\n".getBytes();

    long categoryId(String token, String code) throws Exception {
        for (JsonNode c : api.get("/api/v1/machine-categories", token).data()) {
            if (c.path("code").asText().equals(code)) {
                return c.path("id").asLong();
            }
        }
        throw new AssertionError("category " + code + " not found");
    }

    static Map<String, Object> machine(long categoryId, Map<String, String> specs) {
        Map<String, Object> m = new HashMap<>();
        m.put("name", "Single Jersey Circular Knitting Machine");
        m.put("categoryId", categoryId);
        m.put("brand", "Mayer");
        m.put("modelNumber", "SJ-34");
        m.put("standardPrice", "2450000.00");
        m.put("pricingType", "TAX_EXCLUSIVE");
        m.put("hsnCode", "8447");
        m.put("gstClassification", "TAXABLE");
        m.put("gstRate", "18.00");
        m.put("warrantyPeriod", 12);
        m.put("warrantyUnit", "MONTHS");
        m.put("specifications", specs);
        return m;
    }

    @Test
    void registrationSeedsCategoriesFieldsAndTaxRates() throws Exception {
        TestApi.Session owner = api.registerCompany("Seed Co");
        JsonNode categories = api.get("/api/v1/machine-categories", owner.accessToken()).data();
        assertThat(categories.size()).isEqualTo(9);
        long knitting = categoryId(owner.accessToken(), "KNITTING");
        JsonNode fields = api.get("/api/v1/machine-categories/" + knitting + "/fields", owner.accessToken()).data();
        assertThat(fields.size()).isEqualTo(7);
        assertThat(fields.get(0).path("fieldKey").asText()).isEqualTo("diameter");
        JsonNode rates = api.get("/api/v1/tax-rates", owner.accessToken()).data();
        assertThat(rates.size()).isEqualTo(6);
    }

    @Test
    void machineWithDynamicSpecificationsImagesDocumentsAndAccessories() throws Exception {
        TestApi.Session owner = api.registerCompany("Catalogue Co");
        String t = owner.accessToken();
        long knitting = categoryId(t, "KNITTING");

        // required spec missing
        var missing = api.post("/api/v1/machines", t, machine(knitting, Map.of("gauge", "24")));
        assertThat(missing.status()).isEqualTo(400);
        assertThat(missing.body().path("errors").get(0).path("field").asText()).isEqualTo("specifications.diameter");

        // invalid dropdown
        var badOption = api.post("/api/v1/machines", t,
                machine(knitting, Map.of("diameter", "34", "gauge", "24", "fabric_type", "Denim")));
        assertThat(badOption.status()).isEqualTo(400);

        // invalid number
        var badNumber = api.post("/api/v1/machines", t,
                machine(knitting, Map.of("diameter", "thirty", "gauge", "24")));
        assertThat(badNumber.status()).isEqualTo(400);

        var acc = api.post("/api/v1/accessories", t, Map.of("name", "Lycra attachment", "standardPrice", "45000",
                "pricingType", "TAX_EXCLUSIVE", "gstClassification", "TAXABLE", "gstRate", "18"));
        assertThat(acc.status()).isEqualTo(201);
        assertThat(acc.data().path("accessoryCode").asText()).isEqualTo("ACC-00001");

        Map<String, Object> body = machine(knitting, Map.of("diameter", "34.00", "gauge", "24", "feeders", "102",
                "fabric_type", "single jersey"));
        body.put("accessoryIds", List.of(acc.data().path("id").asLong()));
        var created = api.post("/api/v1/machines", t, body);
        assertThat(created.status()).isEqualTo(201);
        JsonNode m = created.data();
        long id = m.path("id").asLong();
        assertThat(m.path("machineCode").asText()).isEqualTo("M-00001");
        assertThat(m.path("standardPrice").decimalValue()).isEqualByComparingTo("2450000.00");
        Map<String, String> specs = new HashMap<>();
        m.path("specifications").forEach(s -> specs.put(s.path("fieldKey").asText(), s.path("displayValue").asText()));
        assertThat(specs).containsEntry("diameter", "34 inch").containsEntry("fabric_type", "Single jersey")
                .containsEntry("gauge", "24 G");
        assertThat(m.path("accessories").size()).isEqualTo(1);

        // images: first becomes primary; switch primary; reorder; remove
        var img1 = api.upload("/api/v1/machines/" + id + "/images", t, "front.png", TestApi.PNG, Map.of());
        assertThat(img1.status()).isEqualTo(200);
        var img2 = api.upload("/api/v1/machines/" + id + "/images", t, "side.png", TestApi.PNG, Map.of());
        JsonNode images = img2.data().path("images");
        assertThat(images.size()).isEqualTo(2);
        assertThat(images.get(0).path("primary").asBoolean()).isTrue();
        long second = images.get(1).path("id").asLong();
        var primary = api.post("/api/v1/machines/" + id + "/images/" + second + "/primary", t, null);
        assertThat(primary.data().path("images").get(1).path("primary").asBoolean()).isTrue();
        var reordered = api.put("/api/v1/machines/" + id + "/images/order", t,
                Map.of("imageIds", List.of(second, images.get(0).path("id").asLong())));
        assertThat(reordered.data().path("images").get(0).path("id").asLong()).isEqualTo(second);

        // a non-image is rejected for images
        var wrong = api.upload("/api/v1/machines/" + id + "/images", t, "x.png", PDF, Map.of());
        assertThat(wrong.status()).isEqualTo(400);

        var doc = api.upload("/api/v1/machines/" + id + "/documents", t, "brochure.pdf", PDF,
                Map.of("documentType", "BROCHURE", "title", "Product brochure"));
        assertThat(doc.status()).isEqualTo(200);
        assertThat(doc.data().path("documents").get(0).path("title").asText()).isEqualTo("Product brochure");

        // search & filters
        var search = api.get("/api/v1/machines?q=SJ-34&categoryId=" + knitting, t);
        assertThat(search.data().path("totalElements").asInt()).isEqualTo(1);
        assertThat(search.data().path("content").get(0).path("primaryImageUrl").asText()).isNotBlank();
        assertThat(api.get("/api/v1/machines/brands", t).data().get(0).asText()).isEqualTo("Mayer");

        // update with stale version -> 409
        Map<String, Object> update = machine(knitting, Map.of("diameter", "30", "gauge", "28"));
        update.put("version", m.path("version").asLong() + 5);
        assertThat(api.put("/api/v1/machines/" + id, t, update).status()).isEqualTo(409);

        // duplicate creates an inactive copy
        var copy = api.post("/api/v1/machines/" + id + "/duplicate", t, null);
        assertThat(copy.status()).isEqualTo(201);
        assertThat(copy.data().path("status").asText()).isEqualTo("INACTIVE");
        assertThat(copy.data().path("specifications").size()).isEqualTo(m.path("specifications").size());

        // unused machine can be deleted
        assertThat(api.delete("/api/v1/machines/" + copy.data().path("id").asLong(), t).status()).isEqualTo(204);
    }

    @Test
    void specificationFieldLifecycle() throws Exception {
        TestApi.Session owner = api.registerCompany("Spec Co");
        String t = owner.accessToken();
        var cat = api.post("/api/v1/machine-categories", t, Map.of("name", "Laser Cutting Machines"));
        assertThat(cat.status()).isEqualTo(201);
        assertThat(cat.data().path("code").asText()).isEqualTo("LASER_CUTTING_MACHINES");
        long catId = cat.data().path("id").asLong();

        var dropdownNoOptions = api.post("/api/v1/machine-categories/" + catId + "/fields", t,
                Map.of("label", "Laser type", "fieldType", "DROPDOWN"));
        assertThat(dropdownNoOptions.status()).isEqualTo(400);

        var power = api.post("/api/v1/machine-categories/" + catId + "/fields", t,
                Map.of("label", "Laser power", "fieldType", "DECIMAL", "unit", "W", "required", true));
        assertThat(power.data().path("fieldKey").asText()).isEqualTo("laser_power");
        var cooling = api.post("/api/v1/machine-categories/" + catId + "/fields", t,
                Map.of("label", "Water cooling", "fieldType", "BOOLEAN"));
        long powerId = power.data().path("id").asLong();
        long coolingId = cooling.data().path("id").asLong();

        var reorder = api.put("/api/v1/machine-categories/" + catId + "/fields/order", t,
                Map.of("fieldIds", List.of(coolingId, powerId)));
        assertThat(reorder.data().get(0).path("id").asLong()).isEqualTo(coolingId);

        var machine = api.post("/api/v1/machines", t, Map.of("name", "CO2 Laser", "categoryId", catId,
                "standardPrice", "850000", "pricingType", "TAX_INCLUSIVE", "gstClassification", "TAXABLE",
                "gstRate", "18", "specifications", Map.of("laser_power", "150", "water_cooling", "yes")));
        assertThat(machine.status()).isEqualTo(201);

        // type change blocked once values exist; delete deactivates instead
        var typeChange = api.put("/api/v1/specification-fields/" + powerId, t,
                Map.of("label", "Laser power", "fieldType", "TEXT"));
        assertThat(typeChange.status()).isEqualTo(400);
        var deleted = api.delete("/api/v1/specification-fields/" + powerId, t);
        assertThat(deleted.data().path("deactivated").asBoolean()).isTrue();

        // the inactive field's value is preserved on the machine
        long machineId = machine.data().path("id").asLong();
        JsonNode specs = api.get("/api/v1/machines/" + machineId, t).data().path("specifications");
        assertThat(specs.size()).isEqualTo(2);
    }

    @Test
    void catalogueIsTenantIsolatedAndPermissionChecked() throws Exception {
        TestApi.Session a = api.registerCompany("Tenant A");
        TestApi.Session b = api.registerCompany("Tenant B");
        long cat = categoryId(a.accessToken(), "KNITTING");
        var created = api.post("/api/v1/machines", a.accessToken(),
                machine(cat, Map.of("diameter", "30", "gauge", "24")));
        long id = created.data().path("id").asLong();

        assertThat(api.get("/api/v1/machines/" + id, b.accessToken()).status()).isEqualTo(404);
        assertThat(api.get("/api/v1/machines", b.accessToken()).data().path("totalElements").asInt()).isZero();
        // tenant B cannot use tenant A's category
        assertThat(api.post("/api/v1/machines", b.accessToken(), machine(cat, Map.of("diameter", "30", "gauge", "24")))
                .status()).isEqualTo(404);
        assertThat(api.get("/api/v1/machine-categories/" + cat + "/fields", b.accessToken()).status()).isEqualTo(404);

        // sales executive can view but not change the catalogue
        TestApi.Session exec = api.createEmployee(a.accessToken(), "SALES_EXECUTIVE");
        assertThat(api.get("/api/v1/machines/" + id, exec.accessToken()).status()).isEqualTo(200);
        assertThat(api.post("/api/v1/machines/" + id + "/deactivate", exec.accessToken(), null).status()).isEqualTo(403);
        assertThat(api.delete("/api/v1/machines/" + id, exec.accessToken()).status()).isEqualTo(403);
    }
}
