package dev.jsamuelap.oikonomiaapi.e2e;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.StatusAssertions;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

@DisplayName("Category E2E tests")
public class CategoryFlowTest extends ApiFlowTestSupport {
  private String token;

  @BeforeEach
  void login() {
    token = signupAndLogin("sam@example.com");
  }

  @Nested
  @DisplayName("Create category")
  class Create {
    @Test
    @DisplayName("Should document Location in OpenAPI")
    void shouldDocumentLocationInOpenApi() {
      assertLocationDocumented("/api/v1/categories");
    }

    @Test
    @DisplayName("Should return exposed Location when request comes from allowed origin")
    void shouldReturnExposedLocationWhenRequestComesFromAllowedOrigin() {
      assertExposedLocation(
        postFromAllowedOrigin(token, "/api/v1/categories", Map.of("name", "Groceries", "flowType", "EXPENSE")),
        "/api/v1/categories/");
    }
  }

  @Nested
  @DisplayName("Update category")
  class Update {
    @Test
    @DisplayName("Should rename keeping flow type when name is valid")
    void shouldRenameKeepingFlowTypeWhenNameIsValid() {
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", "  Food  ", "flowType", "INCOME")).isNoContent();

      client.get().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()
        .expectStatus().isOk().expectBody().jsonPath("$.id").isEqualTo(id.toString()).jsonPath("$.name")
        .isEqualTo("Food").jsonPath("$.flowType").isEqualTo("EXPENSE");
    }

    @Test
    @DisplayName("Should reject when another active category has same name and flow type")
    void shouldRejectWhenAnotherActiveCategoryHasSameNameAndFlowType() {
      createCategory(token, "Comida", "EXPENSE");
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", "Comida")).isEqualTo(HttpStatus.CONFLICT).expectBody().jsonPath("$.title")
        .isEqualTo("Conflicto");
    }

    @Test
    @DisplayName("Should rename when same name exists with other flow type")
    void shouldRenameWhenSameNameExistsWithOtherFlowType() {
      createCategory(token, "Comida", "INCOME");
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", "Comida")).isNoContent();
    }

    @Test
    @DisplayName("Should accept when name is unchanged")
    void shouldAcceptWhenNameIsUnchanged() {
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", "Groceries")).isNoContent();
    }

    @Test
    @DisplayName("Should rename when same name belongs to deleted category")
    void shouldRenameWhenSameNameBelongsToDeletedCategory() {
      deleteCategory(createCategory(token, "Comida", "EXPENSE"));
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", "Comida")).isNoContent();
    }

    @ParameterizedTest(name = "should reject: \"{0}\"")
    @DisplayName("Should reject when name is invalid")
    @ValueSource(strings = {"", "   ", "a", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void shouldRejectWhenNameIsInvalid(String name) {
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      rename(token, id, Map.of("name", name)).isBadRequest();
    }

    @Test
    @DisplayName("Should return not found when category does not exist")
    void shouldReturnNotFoundWhenCategoryDoesNotExist() {
      rename(token, UUID.randomUUID(), Map.of("name", "Food")).isNotFound();
    }

    @Test
    @DisplayName("Should return not found when category belongs to another user")
    void shouldReturnNotFoundWhenCategoryBelongsToAnotherUser() {
      UUID foreign = createCategory(signupAndLogin("other@example.com"), "Groceries", "EXPENSE");

      rename(token, foreign, Map.of("name", "Food")).isNotFound();
    }

    @Test
    @DisplayName("Should return not found when category is deleted")
    void shouldReturnNotFoundWhenCategoryIsDeleted() {
      UUID id = createCategory(token, "Groceries", "EXPENSE");
      deleteCategory(id);

      rename(token, id, Map.of("name", "Food")).isNotFound();
    }

    @Test
    @DisplayName("Should reject when token is missing")
    void shouldRejectWhenTokenIsMissing() {
      UUID id = createCategory(token, "Groceries", "EXPENSE");

      client.put().uri("/api/v1/categories/{id}", id).contentType(MediaType.APPLICATION_JSON)
        .body(Map.of("name", "Food")).exchange().expectStatus().isUnauthorized();
    }
  }

  @Nested
  @DisplayName("Delete category")
  class Delete {
    @Test
    @DisplayName("Should return not found when category is already deleted")
    void shouldReturnNotFoundWhenCategoryIsAlreadyDeleted() {
      UUID id = createCategory(token, "Groceries", "EXPENSE");
      deleteCategory(id);

      client.delete().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()
        .expectStatus().isNotFound();
    }
  }

  private StatusAssertions rename(String accessToken, UUID id, Map<String, String> body) {
    return client.put().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus();
  }

  private void deleteCategory(UUID id) {
    client.delete().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()
      .expectStatus().isNoContent();
  }
}
