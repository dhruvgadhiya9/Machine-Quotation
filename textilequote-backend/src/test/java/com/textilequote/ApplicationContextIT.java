package com.textilequote;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationContextIT extends AbstractIntegrationTest {

    @Test
    void healthEndpointIsUp() throws Exception {
        var r = api.get("/actuator/health", null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().path("status").asText()).isEqualTo("UP");
    }

    @Test
    void openApiDocumentIsPublished() throws Exception {
        var r = api.get("/api/v1/api-docs", null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.body().path("info").path("title").asText()).isEqualTo("TextileQuote API");
    }

    @Test
    void protectedEndpointsRequireAuthentication() throws Exception {
        assertThat(api.get("/api/v1/users", null).status()).isEqualTo(401);
        assertThat(api.get("/api/v1/users", "not-a-valid-token").status()).isEqualTo(401);
    }
}
