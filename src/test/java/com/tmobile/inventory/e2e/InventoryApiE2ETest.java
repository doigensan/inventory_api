package com.tmobile.inventory.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InventoryApiE2ETest extends AbstractIntegrationTest {

    @LocalServerPort int port;
    final ObjectMapper mapper = new ObjectMapper();

    private RestTemplate client() {
        return new RestTemplateBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .readTimeout(Duration.ofSeconds(10))
            .build();
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private String login(String username, String password) throws Exception {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        var body = mapper.writeValueAsString(Map.of("username", username, "password", password));
        var response = client().postForEntity(baseUrl() + "/api/v1/auth/login",
            new HttpEntity<>(body, headers), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return mapper.readTree(response.getBody()).get("accessToken").asText();
    }

    private HttpHeaders authJson(String token) {
        var headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        return headers;
    }

    // @Test
    // void anonymousAccess_isRejected() {
    //     assertThatThrownBy(() ->
    //         client().getForEntity(baseUrl() + "/api/v1/products", String.class)
    //     ).isInstanceOfSatisfying(HttpClientErrorException.class,
    //         ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    // }

    @Test
    void managerCanCreateAndStaffCanAdjustStock() throws Exception {
        var managerToken = login("manager", "manager-password");
        var staffToken   = login("staff",   "staff-password");

        var createBody = mapper.writeValueAsString(Map.ofEntries(
            Map.entry("sku", "APL-IPH17-256-BLK"),
            Map.entry("name", "iPhone 17"),
            Map.entry("brand", "Apple"),
            Map.entry("model", "iPhone 17"),
            Map.entry("deviceType", "PHONE"),
            Map.entry("color", "Black"),
            Map.entry("storageGb", 256),
            Map.entry("price", 999.99),
            Map.entry("quantityAvailable", 25),
            Map.entry("reorderThreshold", 5)
        ));

        var created = client().exchange(baseUrl() + "/api/v1/products",
            HttpMethod.POST, new HttpEntity<>(createBody, authJson(managerToken)), String.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode createdJson = mapper.readTree(created.getBody());
        var productId = createdJson.get("id").asText();
        assertThat(createdJson.get("quantityAvailable").asInt()).isEqualTo(25);

        // Staff adjusts stock
        var adjustBody = mapper.writeValueAsString(Map.of(
            "delta", -3, "reason", "SALE", "note", "POS-1"));
        var adjusted = client().exchange(baseUrl() + "/api/v1/products/" + productId + "/stock",
            HttpMethod.PATCH, new HttpEntity<>(adjustBody, authJson(staffToken)), String.class);
        assertThat(adjusted.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Verify resulting stock via GET
        var fetched = client().exchange(baseUrl() + "/api/v1/products/" + productId,
            HttpMethod.GET, new HttpEntity<>(authJson(staffToken)), String.class);
        assertThat(mapper.readTree(fetched.getBody()).get("quantityAvailable").asInt()).isEqualTo(22);
    }

    @Test
    void viewerCannotCreate() throws Exception {
        var viewerToken = login("viewer", "viewer-password");

        var body = mapper.writeValueAsString(Map.ofEntries(
            Map.entry("sku", "SAM-S25-128-BLK"),
            Map.entry("name", "Galaxy S25"),
            Map.entry("brand", "Samsung"),
            Map.entry("model", "Galaxy S25"),
            Map.entry("deviceType", "PHONE"),
            Map.entry("color", "Black"),
            Map.entry("storageGb", 128),
            Map.entry("price", 799.00),
            Map.entry("quantityAvailable", 10),
            Map.entry("reorderThreshold", 3)
        ));

        assertThatThrownBy(() ->
            client().exchange(baseUrl() + "/api/v1/products",
                HttpMethod.POST, new HttpEntity<>(body, authJson(viewerToken)), String.class)
        ).isInstanceOfSatisfying(HttpClientErrorException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void invalidPayload_returnsProblemDetailWithViolations() throws Exception {
        var managerToken = login("manager", "manager-password");
        var invalid = mapper.writeValueAsString(Map.ofEntries(
            Map.entry("sku", ""),
            Map.entry("name", "x"),
            Map.entry("brand", "Brand"),
            Map.entry("model", "m"),
            Map.entry("deviceType", "PHONE"),
            Map.entry("color", "Black"),
            Map.entry("storageGb", 0),
            Map.entry("price", "-1"),
            Map.entry("quantityAvailable", -5),
            Map.entry("reorderThreshold", 0)
        ));

        assertThatThrownBy(() ->
            client().exchange(baseUrl() + "/api/v1/products",
                HttpMethod.POST, new HttpEntity<>(invalid, authJson(managerToken)), String.class)
        ).isInstanceOfSatisfying(HttpClientErrorException.class, httpEx -> {
            assertThat(httpEx.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            try {
                var body = mapper.readTree(httpEx.getResponseBodyAsString());
                assertThat(body.get("violations")).isNotNull();
                assertThat(body.get("violations").size()).isGreaterThan(0);
            } catch (Exception parseEx) {
                throw new RuntimeException(parseEx);
            }
        });
    }
}
