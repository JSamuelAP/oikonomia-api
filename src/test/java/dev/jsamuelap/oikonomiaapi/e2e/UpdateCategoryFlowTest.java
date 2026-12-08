package dev.jsamuelap.oikonomiaapi.e2e;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.web.servlet.client.StatusAssertions;

import dev.jsamuelap.oikonomiaapi.support.IntegrationTestSupport;
import dev.jsamuelap.oikonomiaapi.user.infrastructure.in.rest.LoginResponse;

@DisplayName("Update category E2E tests")
public class UpdateCategoryFlowTest extends IntegrationTestSupport {
  private static final String PASSWORD = "Password123#";

  @Autowired
  private RestTestClient client;

  private String token;

  @BeforeEach
  void login() {
    token = signupAndLogin("sam@example.com");
  }

  @Test
  @DisplayName("Should rename keeping flow type when name is valid")
  void shouldRenameKeepingFlowTypeWhenNameIsValid() {
    UUID id = createCategory(token, "Groceries", "EXPENSE");

    rename(token, id, Map.of("name", "  Food  ", "flowType", "INCOME")).isNoContent();

    client.get().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()
      .expectStatus().isOk().expectBody().jsonPath("$.id").isEqualTo(id.toString()).jsonPath("$.name").isEqualTo("Food")
      .jsonPath("$.flowType").isEqualTo("EXPENSE");
  }

  @Test
  @DisplayName("Should reject when another active category has same name and flow type")
  void shouldRejectWhenAnotherActiveCategoryHasSameNameAndFlowType() {
    createCategory(token, "Comida", "EXPENSE");
    UUID id = createCategory(token, "Groceries", "EXPENSE");

    rename(token, id, Map.of("name", "Comida")).isEqualTo(HttpStatus.CONFLICT);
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

    client.put().uri("/api/v1/categories/{id}", id).contentType(MediaType.APPLICATION_JSON).body(Map.of("name", "Food"))
      .exchange().expectStatus().isUnauthorized();
  }

  private StatusAssertions rename(String accessToken, UUID id, Map<String, String> body) {
    return client.put().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus();
  }

  private UUID createCategory(String accessToken, String name, String flowType) {
    String location = client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(Map.of("name", name, "flowType", flowType)).exchange()
      .expectStatus().isCreated().returnResult().getResponseHeaders().getLocation().getPath();
    return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
  }

  private void deleteCategory(UUID id) {
    client.delete().uri("/api/v1/categories/{id}", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()
      .expectStatus().isNoContent();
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
