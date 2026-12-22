package com.textilequote;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Small HTTP helper for integration tests. */
public class TestApi {

    public static final byte[] PNG = new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    private final MockMvc mvc;
    private final ObjectMapper mapper;

    public TestApi(MockMvc mvc, ObjectMapper mapper) {
        this.mvc = mvc;
        this.mapper = mapper;
    }

    public record Response(int status, JsonNode body) {
        public JsonNode data() {
            return body.path("data");
        }
    }

    public record Session(String accessToken, String refreshToken, JsonNode user) {
    }

    public Response call(MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body));
        }
        MvcResult result = mvc.perform(request).andReturn();
        byte[] content = result.getResponse().getContentAsByteArray();
        JsonNode json = content.length == 0 || !String.valueOf(result.getResponse().getContentType()).contains("json")
                ? mapper.createObjectNode() : mapper.readTree(content);
        return new Response(result.getResponse().getStatus(), json);
    }

    public MvcResult raw(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request).andReturn();
    }

    public Response get(String url, String token) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url), token, null);
    }

    public Response post(String url, String token, Object body) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url), token, body);
    }

    public Response put(String url, String token, Object body) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url), token, body);
    }

    public Response delete(String url, String token) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url), token, null);
    }

    public Response upload(String url, String token, String filename, byte[] content, Map<String, String> params)
            throws Exception {
        var request = multipart(url).file(new MockMultipartFile("file", filename, "application/octet-stream", content));
        params.forEach(request::param);
        return call(request, token, null);
    }

    public static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }

    /** Registers a new company (Gujarat, state code 24) and returns the owner's session. */
    public Session registerCompany(String companyName) throws Exception {
        Response r = post("/api/v1/auth/register", null, Map.of(
                "companyName", companyName,
                "gstin", "24AABCT1332L1ZZ",
                "state", "Gujarat",
                "stateCode", "24",
                "city", "Surat",
                "ownerName", "Owner of " + companyName,
                "email", uniqueEmail("owner"),
                "mobile", "+91 98250 00000",
                "password", "Secret123"));
        if (r.status() != 201) {
            throw new IllegalStateException("Registration failed: " + r.body());
        }
        return session(r);
    }

    public Session login(String email, String password) throws Exception {
        Response r = post("/api/v1/auth/login", null, Map.of("email", email, "password", password));
        if (r.status() != 200) {
            throw new IllegalStateException("Login failed: " + r.body());
        }
        return session(r);
    }

    public long roleId(String token, String code) throws Exception {
        for (JsonNode role : get("/api/v1/roles", token).data()) {
            if (role.path("code").asText().equals(code)) {
                return role.path("id").asLong();
            }
        }
        throw new IllegalStateException("Role not found: " + code);
    }

    /** Creates an employee with the given role code and returns their session. */
    public Session createEmployee(String ownerToken, String roleCode) throws Exception {
        String email = uniqueEmail(roleCode.toLowerCase());
        Response r = post("/api/v1/users", ownerToken, Map.of("fullName", "Employee " + roleCode, "email", email,
                "mobile", "9876543210", "roleId", roleId(ownerToken, roleCode), "password", "Employee123"));
        if (r.status() != 201) {
            throw new IllegalStateException("Employee creation failed: " + r.body());
        }
        return login(email, "Employee123");
    }

    private static Session session(Response r) {
        return new Session(r.data().path("accessToken").asText(), r.data().path("refreshToken").asText(),
                r.data().path("user"));
    }

}
