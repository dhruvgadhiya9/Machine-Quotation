package com.textilequote.user;

import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class UserAndRoleIT extends AbstractIntegrationTest {

    @Test
    void ownerCreatesSalespersonWithRestrictedPermissions() throws Exception {
        TestApi.Session owner = api.registerCompany("Users Co");
        TestApi.Session sales = api.createEmployee(owner.accessToken(), "SALES_EXECUTIVE");

        assertThat(sales.user().path("roleCode").asText()).isEqualTo("SALES_EXECUTIVE");
        assertThat(api.get("/api/v1/users", sales.accessToken()).status()).isEqualTo(403);
        assertThat(api.post("/api/v1/users", sales.accessToken(), Map.of("fullName", "X", "email", "x@example.com",
                "roleId", 1, "password", "Secret123")).status()).isEqualTo(403);
        assertThat(api.get("/api/v1/users?q=SALES", owner.accessToken()).data().path("totalElements").asLong())
                .isEqualTo(1);
    }

    @Test
    void deactivatedEmployeeIsSignedOutAndCannotLogIn() throws Exception {
        TestApi.Session owner = api.registerCompany("Deactivate Co");
        TestApi.Session sales = api.createEmployee(owner.accessToken(), "SALES_MANAGER");
        long id = sales.user().path("id").asLong();

        assertThat(api.post("/api/v1/users/" + id + "/deactivate", owner.accessToken(), null).status()).isEqualTo(200);
        assertThat(api.get("/api/v1/auth/me", sales.accessToken()).status()).isEqualTo(401);
        var login = api.post("/api/v1/auth/login", null,
                Map.of("email", sales.user().path("email").asText(), "password", "Employee123"));
        assertThat(login.status()).isEqualTo(403);

        assertThat(api.post("/api/v1/users/" + id + "/activate", owner.accessToken(), null).status()).isEqualTo(200);
        assertThat(api.login(sales.user().path("email").asText(), "Employee123").accessToken()).isNotBlank();
    }

    @Test
    void ownerCannotDeactivateThemselves() throws Exception {
        TestApi.Session owner = api.registerCompany("Self Co");
        long id = owner.user().path("id").asLong();
        assertThat(api.post("/api/v1/users/" + id + "/deactivate", owner.accessToken(), null).status()).isEqualTo(400);
    }

    @Test
    void customRolePermissionsAreEnforcedImmediately() throws Exception {
        TestApi.Session owner = api.registerCompany("Roles Co");
        var role = api.post("/api/v1/roles", owner.accessToken(), Map.of("name", "Auditor",
                "permissions", List.of("VIEW_USERS", "VIEW_AUDIT_LOGS")));
        assertThat(role.status()).isEqualTo(201);
        assertThat(role.data().path("code").asText()).isEqualTo("CUSTOM_AUDITOR");

        TestApi.Session auditor = api.createEmployee(owner.accessToken(), "CUSTOM_AUDITOR");
        assertThat(api.get("/api/v1/users", auditor.accessToken()).status()).isEqualTo(200);
        assertThat(api.get("/api/v1/audit-logs", auditor.accessToken()).status()).isEqualTo(200);

        long roleId = role.data().path("id").asLong();
        assertThat(api.put("/api/v1/roles/" + roleId, owner.accessToken(), Map.of("name", "Auditor",
                "permissions", List.of("VIEW_AUDIT_LOGS"))).status()).isEqualTo(200);
        assertThat(api.get("/api/v1/users", auditor.accessToken()).status()).isEqualTo(403);

        assertThat(api.delete("/api/v1/roles/" + roleId, owner.accessToken()).status()).isEqualTo(409);
    }

    @Test
    void ownerRoleCannotBeEditedAndUnknownPermissionsAreRejected() throws Exception {
        TestApi.Session owner = api.registerCompany("Owner Role Co");
        long ownerRole = api.roleId(owner.accessToken(), "COMPANY_OWNER");
        assertThat(api.put("/api/v1/roles/" + ownerRole, owner.accessToken(),
                Map.of("name", "X", "permissions", List.of())).status()).isEqualTo(400);
        assertThat(api.post("/api/v1/roles", owner.accessToken(),
                Map.of("name", "Bad", "permissions", List.of("DOES_NOT_EXIST"))).status()).isEqualTo(400);
    }

    @Test
    void employeesOfAnotherCompanyAreInvisible() throws Exception {
        TestApi.Session a = api.registerCompany("Tenant A");
        TestApi.Session b = api.registerCompany("Tenant B");
        TestApi.Session salesA = api.createEmployee(a.accessToken(), "SALES_EXECUTIVE");
        long idA = salesA.user().path("id").asLong();

        assertThat(api.get("/api/v1/users/" + idA, b.accessToken()).status()).isEqualTo(404);
        assertThat(api.post("/api/v1/users/" + idA + "/deactivate", b.accessToken(), null).status()).isEqualTo(404);
        long roleA = api.roleId(a.accessToken(), "SALES_MANAGER");
        assertThat(api.put("/api/v1/roles/" + roleA, b.accessToken(),
                Map.of("name", "Hijack", "permissions", List.of())).status()).isEqualTo(404);
        // B cannot assign A's role to its own users
        assertThat(api.post("/api/v1/users", b.accessToken(), Map.of("fullName", "X",
                "email", TestApi.uniqueEmail("x"), "roleId", roleA, "password", "Secret123")).status()).isEqualTo(404);
        assertThat(api.get("/api/v1/users", b.accessToken()).data().path("totalElements").asLong()).isEqualTo(1);
    }
}
