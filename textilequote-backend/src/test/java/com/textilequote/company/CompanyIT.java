package com.textilequote.company;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyIT extends AbstractIntegrationTest {

    @Test
    void ownerUpdatesProfileWithOptimisticLocking() throws Exception {
        TestApi.Session owner = api.registerCompany("Profile Co");
        var profile = api.get("/api/v1/company", owner.accessToken());
        assertThat(profile.data().path("stateCode").asText()).isEqualTo("24");
        assertThat(profile.data().path("pan").asText()).isEqualTo("AABCT1332L");

        ObjectNode update = (ObjectNode) profile.data().deepCopy();
        update.put("name", "Profile Co Pvt Ltd").put("ifsc", "HDFC0001234").put("bankName", "HDFC Bank");
        var updated = api.put("/api/v1/company", owner.accessToken(), update);
        assertThat(updated.status()).isEqualTo(200);
        assertThat(updated.data().path("name").asText()).isEqualTo("Profile Co Pvt Ltd");

        // same (now stale) version again -> conflict
        var stale = api.put("/api/v1/company", owner.accessToken(), update);
        assertThat(stale.status()).isEqualTo(409);
    }

    @Test
    void invalidIdentifiersAreRejected() throws Exception {
        TestApi.Session owner = api.registerCompany("Validation Co");
        ObjectNode update = (ObjectNode) api.get("/api/v1/company", owner.accessToken()).data().deepCopy();
        update.put("gstin", "123").put("ifsc", "BAD");
        assertThat(api.put("/api/v1/company", owner.accessToken(), update).status()).isEqualTo(400);
    }

    @Test
    void logoUploadValidatesContent() throws Exception {
        TestApi.Session owner = api.registerCompany("Logo Co");
        var ok = api.upload("/api/v1/company/branding/logo", owner.accessToken(), "logo.png", TestApi.PNG, Map.of());
        assertThat(ok.status()).isEqualTo(200);
        assertThat(ok.data().path("logoFileId").asLong()).isPositive();
        assertThat(ok.data().path("logoUrl").asText()).contains("/api/v1/files/public/");

        var fake = api.upload("/api/v1/company/branding/logo", owner.accessToken(), "logo.png",
                "not an image".getBytes(), Map.of());
        assertThat(fake.status()).isEqualTo(400);
        var exe = api.upload("/api/v1/company/branding/seal", owner.accessToken(), "seal.exe", TestApi.PNG, Map.of());
        assertThat(exe.status()).isEqualTo(400);

        // the signed URL serves the file without a bearer token
        String url = ok.data().path("logoUrl").asText();
        var result = api.raw(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get(url.substring(url.indexOf("/api/v1"))), null);
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        assertThat(result.getResponse().getContentType()).isEqualTo("image/png");

        // tampered signature is refused
        var tampered = api.raw(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get(url.substring(url.indexOf("/api/v1")).replaceAll("sig=.", "sig=0")), null);
        assertThat(tampered.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void settingsRequireManageSettingsPermission() throws Exception {
        TestApi.Session owner = api.registerCompany("Settings Co");
        TestApi.Session sales = api.createEmployee(owner.accessToken(), "SALES_EXECUTIVE");
        var settings = api.get("/api/v1/company/settings", sales.accessToken());
        assertThat(settings.status()).isEqualTo(200);
        assertThat(settings.data().path("quotationPrefix").asText()).isEqualTo("QT");

        ObjectNode update = (ObjectNode) settings.data().deepCopy();
        update.put("approvalRequired", true).put("quotationPrefix", "TQ");
        assertThat(api.put("/api/v1/company/settings", sales.accessToken(), update).status()).isEqualTo(403);
        var ok = api.put("/api/v1/company/settings", owner.accessToken(), update);
        assertThat(ok.status()).isEqualTo(200);
        assertThat(ok.data().path("approvalRequired").asBoolean()).isTrue();
        var profile = api.get("/api/v1/company", owner.accessToken()).data();
        assertThat(api.put("/api/v1/company", sales.accessToken(), profile).status()).isEqualTo(403);
    }

    @Test
    void auditLogRecordsChanges() throws Exception {
        TestApi.Session owner = api.registerCompany("Audit Co");
        var logs = api.get("/api/v1/audit-logs?entityType=COMPANY", owner.accessToken());
        assertThat(logs.status()).isEqualTo(200);
        assertThat(logs.data().path("content").get(0).path("action").asText()).isEqualTo("REGISTERED");
    }
}
