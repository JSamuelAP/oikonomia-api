package dev.jsamuelap.oikonomiaapi.e2e;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

@DisplayName("Transaction E2E tests")
public class TransactionFlowTest extends ApiFlowTestSupport {
  private String token;

  @BeforeEach
  void login() {
    token = signupAndLogin("sam@example.com");
  }

  @Nested
  @DisplayName("Create transaction")
  class Create {
    @Test
    @DisplayName("Should document Location in OpenAPI")
    void shouldDocumentLocationInOpenApi() {
      assertLocationDocumented("/api/v1/transactions");
    }

    @Test
    @DisplayName("Should return exposed Location when request comes from allowed origin")
    void shouldReturnExposedLocationWhenRequestComesFromAllowedOrigin() {
      UUID categoryId = createCategory(token, "Groceries", "EXPENSE");

      assertExposedLocation(postFromAllowedOrigin(token, "/api/v1/transactions",
        Map.of("categoryId", categoryId, "amount", "25.50", "date", "2026-01-15")), "/api/v1/transactions/");
    }
  }

  @Nested
  @DisplayName("Delete transaction")
  class Delete {
    @Test
    @DisplayName("Should return not found when transaction is already deleted")
    void shouldReturnNotFoundWhenTransactionIsAlreadyDeleted() {
      UUID categoryId = createCategory(token, "Groceries", "EXPENSE");
      String path = postFromAllowedOrigin(token, "/api/v1/transactions",
        Map.of("categoryId", categoryId, "amount", "25.50", "date", "2026-01-15")).returnResult().getResponseHeaders()
        .getLocation().getPath();

      client.delete().uri(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange().expectStatus()
        .isNoContent();
      client.delete().uri(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange().expectStatus()
        .isNotFound();
    }
  }
}
