package dev.jsamuelap.oikonomiaapi.e2e;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

@DisplayName("Monthly budget E2E tests")
public class MonthlyBudgetFlowTest extends ApiFlowTestSupport {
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
      assertLocationDocumented("/api/v1/monthly-budgets");
    }

    @Test
    @DisplayName("Should return exposed Location when request comes from allowed origin")
    void shouldReturnExposedLocationWhenRequestComesFromAllowedOrigin() {
      UUID categoryId = createCategory(token, "Groceries", "EXPENSE");

      assertExposedLocation(
        postFromAllowedOrigin(token, "/api/v1/monthly-budgets",
          Map.of("categoryId", categoryId, "month", 1, "year", 2026, "expectedAmount", "500.00")),
        "/api/v1/monthly-budgets/");
    }
  }

  @Nested
  @DisplayName("Delete monthly budget")
  class Delete {
    @Test
    @DisplayName("Should return not found when budget is already deleted")
    void shouldReturnNotFoundWhenBudgetIsAlreadyDeleted() {
      UUID categoryId = createCategory(token, "Groceries", "EXPENSE");
      String path = postFromAllowedOrigin(token, "/api/v1/monthly-budgets",
        Map.of("categoryId", categoryId, "month", 1, "year", 2026, "expectedAmount", "500.00")).returnResult()
        .getResponseHeaders().getLocation().getPath();

      client.delete().uri(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange().expectStatus()
        .isNoContent();
      client.delete().uri(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange().expectStatus()
        .isNotFound();
    }
  }
}
