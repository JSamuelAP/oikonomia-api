package dev.jsamuelap.oikonomiaapi.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.jsamuelap.oikonomiaapi.support.IntegrationTestSupport;
import dev.jsamuelap.oikonomiaapi.user.infrastructure.in.rest.LoginResponse;

@DisplayName("Monthly budget E2E tests")
public class MonthlyBudgetFlowTest extends IntegrationTestSupport {
  private static final String PASSWORD = "Password123#";
  private static final String ORIGIN = "http://localhost:4200";

  @Autowired
  private RestTestClient client;

  private String token;

  @BeforeEach
  void login() {
    token = signupAndLogin("sam@example.com");
  }

  @Nested
  @DisplayName("Create monthly budget")
  class Create {
    @Test
    @DisplayName("Should document Location in OpenAPI")
    void shouldDocumentLocationInOpenApi() {
      client.get().uri("/api-docs").exchange().expectStatus().isOk().expectBody()
        .jsonPath("$.paths['/api/v1/monthly-budgets'].post.responses['201'].headers.Location").exists();
    }

    @Test
    @DisplayName("Should return exposed Location when request comes from allowed origin")
    void shouldReturnExposedLocationWhenRequestComesFromAllowedOrigin() {
      UUID categoryId = createCategory();

      client.post().uri("/api/v1/monthly-budgets").header(HttpHeaders.ORIGIN, ORIGIN)
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("categoryId", categoryId, "month", 1, "year", 2026, "expectedAmount", "500.00")).exchange()
        .expectStatus().isCreated().expectHeader()
        .value(HttpHeaders.LOCATION, location -> assertThat(location).startsWith("/api/v1/monthly-budgets/"))
        .expectHeader().value(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
          exposed -> assertThat(exposed).contains(HttpHeaders.LOCATION));
    }
  }

  private UUID createCategory() {
    String location = client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
      .contentType(MediaType.APPLICATION_JSON).body(Map.of("name", "Groceries", "flowType", "EXPENSE")).exchange()
      .expectStatus().isCreated().returnResult().getResponseHeaders().getLocation().getPath();
    return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
  }

  private String signupAndLogin(String email) {
    client.post().uri("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("firstName", "Sam", "lastName", "Aldana", "email", email, "password", PASSWORD)).exchange()
      .expectStatus().isCreated();
    return client.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("email", email, "password", PASSWORD)).exchange().expectStatus().isOk()
      .expectBody(LoginResponse.class).returnResult().getResponseBody().accessToken();
  }
}
