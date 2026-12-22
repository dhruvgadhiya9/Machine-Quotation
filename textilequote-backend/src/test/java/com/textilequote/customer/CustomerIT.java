package com.textilequote.customer;

import com.fasterxml.jackson.databind.JsonNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CustomerIT extends AbstractIntegrationTest {

    static Map<String, Object> customer(String name, String mobile, String gstin) {
        Map<String, Object> m = new HashMap<>();
        m.put("customerType", "MANUFACTURER");
        m.put("companyName", name);
        m.put("contactPerson", "Ramesh Patel");
        m.put("mobile", mobile);
        m.put("email", "purchase@example.com");
        if (gstin != null) {
            m.put("gstin", gstin);
        }
        m.put("state", "Maharashtra");
        m.put("stateCode", "27");
        m.put("city", "Bhiwandi");
        m.put("contacts", List.of(Map.of("name", "Ramesh Patel", "mobile", mobile, "primary", true),
                Map.of("name", "Suresh", "designation", "Accounts")));
        m.put("addresses", List.of(
                Map.of("addressType", "BILLING", "line1", "Plot 12, MIDC", "city", "Bhiwandi", "state", "Maharashtra",
                        "stateCode", "27", "pincode", "421302"),
                Map.of("addressType", "SHIPPING", "label", "Factory", "line1", "Gala 4, Textile Park",
                        "city", "Surat", "state", "Gujarat", "stateCode", "24", "pincode", "395010")));
        return m;
    }

    @Test
    void createWithContactsAndAddressesAndAutoCode() throws Exception {
        TestApi.Session owner = api.registerCompany("Customer Co");
        var created = api.post("/api/v1/customers", owner.accessToken(),
                customer("Shree Fabrics", "9820011111", "27AAPFU0939F1ZV"));
        assertThat(created.status()).isEqualTo(201);
        JsonNode c = created.data();
        assertThat(c.path("customerCode").asText()).isEqualTo("CUST-00001");
        assertThat(c.path("pan").asText()).isEqualTo("AAPFU0939F");
        assertThat(c.path("contacts").size()).isEqualTo(2);
        assertThat(c.path("contacts").get(0).path("primary").asBoolean()).isTrue();
        assertThat(c.path("addresses").size()).isEqualTo(2);
        for (JsonNode a : c.path("addresses")) {
            assertThat(a.path("defaultAddress").asBoolean()).isTrue();
        }

        var second = api.post("/api/v1/customers", owner.accessToken(), customer("Om Textiles", "9820022222", null));
        assertThat(second.data().path("customerCode").asText()).isEqualTo("CUST-00002");
    }

    @Test
    void duplicatesArePrevented() throws Exception {
        TestApi.Session owner = api.registerCompany("Dup Customer Co");
        api.post("/api/v1/customers", owner.accessToken(), customer("Shree Fabrics", "9820011111", "27AAPFU0939F1ZV"));

        var sameGstin = api.post("/api/v1/customers", owner.accessToken(),
                customer("Other Name", "9000000000", "27AAPFU0939F1ZV"));
        assertThat(sameGstin.status()).isEqualTo(409);
        assertThat(sameGstin.body().path("errors").get(0).path("field").asText()).isEqualTo("gstin");

        var sameMobile = api.post("/api/v1/customers", owner.accessToken(), customer("New Name", "9820011111", null));
        assertThat(sameMobile.status()).isEqualTo(409);
        assertThat(sameMobile.body().path("errors").get(0).path("field").asText()).isEqualTo("confirmDuplicate");

        Map<String, Object> confirmed = customer("New Name", "9820011111", null);
        confirmed.put("confirmDuplicate", true);
        assertThat(api.post("/api/v1/customers", owner.accessToken(), confirmed).status()).isEqualTo(201);

        var check = api.get("/api/v1/customers/check-duplicate?mobile=9820011111", owner.accessToken());
        assertThat(check.data().size()).isEqualTo(2);
    }

    @Test
    void searchFiltersAndPagination() throws Exception {
        TestApi.Session owner = api.registerCompany("Search Co");
        api.post("/api/v1/customers", owner.accessToken(), customer("Alpha Knits", "9811111111", "27AAPFU0939F1ZV"));
        api.post("/api/v1/customers", owner.accessToken(), customer("Beta Weaves", "9822222222", null));
        Map<String, Object> gamma = customer("Gamma Dyeing", "9833333333", null);
        gamma.put("customerType", "TRADER");
        api.post("/api/v1/customers", owner.accessToken(), gamma);

        String t = owner.accessToken();
        assertThat(api.get("/api/v1/customers?q=beta", t).data().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/customers?q=9833333", t).data().path("content").get(0).path("companyName").asText())
                .isEqualTo("Gamma Dyeing");
        assertThat(api.get("/api/v1/customers?q=27AAPFU", t).data().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/customers?q=CUST-00002", t).data().path("totalElements").asLong()).isEqualTo(1);
        assertThat(api.get("/api/v1/customers?type=TRADER", t).data().path("totalElements").asLong()).isEqualTo(1);
        var paged = api.get("/api/v1/customers?size=2&sort=companyName,asc", t).data();
        assertThat(paged.path("totalPages").asInt()).isEqualTo(2);
        assertThat(paged.path("content").get(0).path("companyName").asText()).isEqualTo("Alpha Knits");
    }

    @Test
    void updateUsesOptimisticLockingAndManagesSubRecords() throws Exception {
        TestApi.Session owner = api.registerCompany("Update Customer Co");
        String t = owner.accessToken();
        JsonNode c = api.post("/api/v1/customers", t, customer("Delta Mills", "9844444444", null)).data();
        long id = c.path("id").asLong();

        Map<String, Object> update = customer("Delta Mills Pvt Ltd", "9844444444", null);
        update.put("version", c.path("version").asLong());
        assertThat(api.put("/api/v1/customers/" + id, t, update).status()).isEqualTo(200);
        assertThat(api.put("/api/v1/customers/" + id, t, update).status()).isEqualTo(409);

        var withShipping = api.post("/api/v1/customers/" + id + "/addresses", t, Map.of("addressType", "SHIPPING",
                "line1", "Unit 2", "city", "Erode", "stateCode", "33", "defaultAddress", true)).data();
        long shippingDefaults = 0;
        for (JsonNode a : withShipping.path("addresses")) {
            if (a.path("addressType").asText().equals("SHIPPING") && a.path("defaultAddress").asBoolean()) {
                shippingDefaults++;
                assertThat(a.path("city").asText()).isEqualTo("Erode");
            }
        }
        assertThat(shippingDefaults).isEqualTo(1);

        long contactId = withShipping.path("contacts").get(1).path("id").asLong();
        var afterRemove = api.delete("/api/v1/customers/" + id + "/contacts/" + contactId, t).data();
        assertThat(afterRemove.path("contacts").size()).isEqualTo(1);
    }

    @Test
    void deactivatedCustomersRemainReadable() throws Exception {
        TestApi.Session owner = api.registerCompany("Deactivate Customer Co");
        String t = owner.accessToken();
        long id = api.post("/api/v1/customers", t, customer("Epsilon", "9855555555", null)).data().path("id").asLong();
        assertThat(api.post("/api/v1/customers/" + id + "/deactivate", t, null).data().path("status").asText())
                .isEqualTo("INACTIVE");
        assertThat(api.get("/api/v1/customers/" + id, t).status()).isEqualTo(200);
        assertThat(api.get("/api/v1/customers?status=ACTIVE", t).data().path("totalElements").asLong()).isZero();
    }

    @Test
    void permissionsAndTenantIsolation() throws Exception {
        TestApi.Session a = api.registerCompany("Customer Tenant A");
        TestApi.Session b = api.registerCompany("Customer Tenant B");
        long id = api.post("/api/v1/customers", a.accessToken(), customer("Secret Buyer", "9866666666", null))
                .data().path("id").asLong();

        assertThat(api.get("/api/v1/customers/" + id, b.accessToken()).status()).isEqualTo(404);
        assertThat(api.put("/api/v1/customers/" + id, b.accessToken(), customer("X", "9000000001", null)).status())
                .isEqualTo(404);
        assertThat(api.post("/api/v1/customers/" + id + "/contacts", b.accessToken(), Map.of("name", "Spy")).status())
                .isEqualTo(404);
        assertThat(api.get("/api/v1/customers?q=Secret", b.accessToken()).data().path("totalElements").asLong()).isZero();

        TestApi.Session catalogue = api.createEmployee(a.accessToken(), "CATALOGUE_MANAGER");
        assertThat(api.get("/api/v1/customers", catalogue.accessToken()).status()).isEqualTo(200);
        assertThat(api.post("/api/v1/customers", catalogue.accessToken(), customer("No", "9000000002", null)).status())
                .isEqualTo(403);
        TestApi.Session exec = api.createEmployee(a.accessToken(), "SALES_EXECUTIVE");
        assertThat(api.post("/api/v1/customers/" + id + "/deactivate", exec.accessToken(), null).status())
                .isEqualTo(403);
    }
}
