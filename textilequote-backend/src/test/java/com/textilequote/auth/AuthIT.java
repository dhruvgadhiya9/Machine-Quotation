package com.textilequote.auth;

import com.textilequote.AbstractIntegrationTest;
import com.textilequote.TestApi;
import com.textilequote.common.util.Hashing;
import com.textilequote.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthIT extends AbstractIntegrationTest {

    @Autowired
    PasswordResetTokenRepository resetTokenRepository;
    @Autowired
    UserRepository userRepository;

    @Test
    void registerCreatesCompanyOwnerWithAllPermissions() throws Exception {
        TestApi.Session owner = api.registerCompany("Surat Textile Machinery");
        assertThat(owner.accessToken()).isNotBlank();
        assertThat(owner.refreshToken()).isNotBlank();

        var me = api.get("/api/v1/auth/me", owner.accessToken());
        assertThat(me.status()).isEqualTo(200);
        assertThat(me.data().path("roleCode").asText()).isEqualTo("COMPANY_OWNER");
        assertThat(me.data().path("permissions").size()).isEqualTo(28);
        assertThat(me.data().path("company").path("name").asText()).isEqualTo("Surat Textile Machinery");

        var roles = api.get("/api/v1/roles", owner.accessToken());
        assertThat(roles.data().size()).isEqualTo(4);
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = TestApi.uniqueEmail("dup");
        Map<String, Object> body = Map.of("companyName", "A", "ownerName", "A", "email", email, "password", "Secret123");
        assertThat(api.post("/api/v1/auth/register", null, body).status()).isEqualTo(201);
        var second = api.post("/api/v1/auth/register", null, body);
        assertThat(second.status()).isEqualTo(400);
        assertThat(second.body().path("errors").get(0).path("field").asText()).isEqualTo("email");
    }

    @Test
    void registrationValidatesInput() throws Exception {
        var r = api.post("/api/v1/auth/register", null, Map.of("companyName", "", "ownerName", "X",
                "email", "not-an-email", "password", "short", "gstin", "INVALID"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body().path("errors").size()).isGreaterThanOrEqualTo(4);
    }

    @Test
    void loginWithWrongPasswordFails() throws Exception {
        TestApi.Session owner = api.registerCompany("Login Co");
        String email = owner.user().path("email").asText();
        var r = api.post("/api/v1/auth/login", null, Map.of("email", email, "password", "Wrong1234"));
        assertThat(r.status()).isEqualTo(401);
        var unknown = api.post("/api/v1/auth/login", null, Map.of("email", "nobody@example.com", "password", "Wrong1234"));
        assertThat(unknown.status()).isEqualTo(401);
        assertThat(unknown.body().path("message").asText()).isEqualTo(r.body().path("message").asText());
    }

    @Test
    void refreshRotatesTokensAndOldTokenStopsWorking() throws Exception {
        TestApi.Session owner = api.registerCompany("Refresh Co");
        var refreshed = api.post("/api/v1/auth/refresh", null, Map.of("refreshToken", owner.refreshToken()));
        assertThat(refreshed.status()).isEqualTo(200);
        String newRefresh = refreshed.data().path("refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(owner.refreshToken());
        assertThat(api.get("/api/v1/auth/me", refreshed.data().path("accessToken").asText()).status()).isEqualTo(200);

        var reuse = api.post("/api/v1/auth/refresh", null, Map.of("refreshToken", owner.refreshToken()));
        assertThat(reuse.status()).isEqualTo(401);
    }

    @Test
    void logoutRevokesSessionImmediately() throws Exception {
        TestApi.Session owner = api.registerCompany("Logout Co");
        assertThat(api.get("/api/v1/auth/me", owner.accessToken()).status()).isEqualTo(200);
        assertThat(api.post("/api/v1/auth/logout", null, Map.of("refreshToken", owner.refreshToken())).status())
                .isEqualTo(200);
        assertThat(api.get("/api/v1/auth/me", owner.accessToken()).status()).isEqualTo(401);
        assertThat(api.post("/api/v1/auth/refresh", null, Map.of("refreshToken", owner.refreshToken())).status())
                .isEqualTo(401);
    }

    @Test
    void sessionsCanBeListedAndRevoked() throws Exception {
        TestApi.Session first = api.registerCompany("Sessions Co");
        TestApi.Session second = api.login(first.user().path("email").asText(), "Secret123");
        var sessions = api.get("/api/v1/auth/sessions", first.accessToken());
        assertThat(sessions.data().size()).isEqualTo(2);
        long otherId = -1;
        for (var s : sessions.data()) {
            if (!s.path("current").asBoolean()) {
                otherId = s.path("id").asLong();
            }
        }
        assertThat(api.delete("/api/v1/auth/sessions/" + otherId, first.accessToken()).status()).isEqualTo(204);
        assertThat(api.get("/api/v1/auth/me", second.accessToken()).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/auth/me", first.accessToken()).status()).isEqualTo(200);
    }

    @Test
    void forgotPasswordNeverRevealsAccountsAndResetWorks() throws Exception {
        TestApi.Session owner = api.registerCompany("Reset Co");
        String email = owner.user().path("email").asText();
        assertThat(api.post("/api/v1/auth/forgot-password", null, Map.of("email", "unknown@example.com")).status())
                .isEqualTo(200);
        assertThat(api.post("/api/v1/auth/forgot-password", null, Map.of("email", email)).status()).isEqualTo(200);

        // the raw token is only mailed; create a known token to exercise the reset endpoint
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(userRepository.findByEmailIgnoreCase(email).orElseThrow());
        token.setTokenHash(Hashing.sha256Hex("known-reset-token"));
        token.setExpiresAt(Instant.now().plusSeconds(600));
        resetTokenRepository.save(token);

        var reset = api.post("/api/v1/auth/reset-password", null,
                Map.of("token", "known-reset-token", "password", "NewSecret456"));
        assertThat(reset.status()).isEqualTo(200);
        assertThat(api.get("/api/v1/auth/me", owner.accessToken()).status()).isEqualTo(401);
        assertThat(api.login(email, "NewSecret456").accessToken()).isNotBlank();

        var reuse = api.post("/api/v1/auth/reset-password", null,
                Map.of("token", "known-reset-token", "password", "Another789"));
        assertThat(reuse.status()).isEqualTo(400);
    }

    @Test
    void changePasswordRequiresCurrentPassword() throws Exception {
        TestApi.Session owner = api.registerCompany("Change Co");
        var wrong = api.post("/api/v1/auth/change-password", owner.accessToken(),
                Map.of("currentPassword", "nope", "newPassword", "Changed123"));
        assertThat(wrong.status()).isEqualTo(400);
        var ok = api.post("/api/v1/auth/change-password", owner.accessToken(),
                Map.of("currentPassword", "Secret123", "newPassword", "Changed123"));
        assertThat(ok.status()).isEqualTo(200);
        assertThat(api.login(owner.user().path("email").asText(), "Changed123").accessToken()).isNotBlank();
    }
}
