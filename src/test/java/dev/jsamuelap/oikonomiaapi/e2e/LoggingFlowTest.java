package dev.jsamuelap.oikonomiaapi.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.jsamuelap.oikonomiaapi.shared.security.jwt.JwtCookies;
import dev.jsamuelap.oikonomiaapi.shared.security.jwt.JwtService;
import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;
import dev.jsamuelap.oikonomiaapi.user.domain.exception.UserAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.user.domain.model.User;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.UserRepositoryPort;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.encoder.Encoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = {"app.rate-limit.enabled=true", "app.rate-limit.login.capacity=100",
  "app.rate-limit.login.refill-tokens=1", "app.rate-limit.login.refill-period=1h", "app.rate-limit.signup.capacity=100",
  "app.rate-limit.signup.refill-tokens=1", "app.rate-limit.signup.refill-period=1h",
  "app.rate-limit.refresh.capacity=100", "app.rate-limit.refresh.refill-tokens=1",
  "app.rate-limit.refresh.refill-period=1h", "app.rate-limit.api.capacity=20", "app.rate-limit.api.refill-tokens=1",
  "app.rate-limit.api.refill-period=1h"})
@DisplayName("Logging flow E2E tests")
public class LoggingFlowTest extends ApiFlowTestSupport {
  private static final String EMAIL = "sam@example.com";

  private final ObjectMapper json = new ObjectMapper();

  private ConsoleAppender<ILoggingEvent> console;
  private Encoder<ILoggingEvent> textEncoder;

  @Autowired
  private JwtService jwtService;

  @Autowired
  private UserRepositoryPort userRepository;

  // Logback se configura una sola vez por JVM: una propiedad del contexto no
  // basta para pasar a ECS
  @BeforeEach
  void useEcsFormat() {
    Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    StructuredLogEncoder ecs = new StructuredLogEncoder();
    ecs.setContext(root.getLoggerContext());
    ecs.setFormat("ecs");
    ecs.setCharset(StandardCharsets.UTF_8);
    ecs.start();
    console = (ConsoleAppender<ILoggingEvent>) root.getAppender("CONSOLE");
    textEncoder = console.getEncoder();
    console.setEncoder(ecs);
  }

  @AfterEach
  void restoreTextFormat() {
    console.setEncoder(textEncoder);
  }

  @Test
  @DisplayName("Should log lifecycle events without personal data when a user authenticates")
  void shouldLogLifecycleEventsWithoutPersonalDataWhenUserAuthenticates(CapturedOutput output) {
    String accessToken = signupAndLogin(EMAIL);
    String userId = userId(EMAIL);

    signupRequest(EMAIL).expectStatus().isEqualTo(409);
    loginRequest(EMAIL, "Wrong-password1").expectStatus().isUnauthorized();
    loginRequest("nobody@example.com", PASSWORD).expectStatus().isUnauthorized();
    client.post().uri("/api/v1/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).exchange()
      .expectStatus().isNoContent();

    assertThat(event(output, "user.registered").path("user").path("id").asString("")).isEqualTo(userId);
    assertThat(event(output, "user.login").path("user").path("id").asString("")).isEqualTo(userId);
    assertThat(event(output, "user.logout").path("user").path("id").asString("")).isEqualTo(userId);
    JsonNode rejected = event(output, "user.register.rejected");
    assertThat(rejected.path("log").path("level").asString("")).isEqualTo("WARN");
    assertThat(rejected.path("event").path("reason").asString("")).isEqualTo("duplicate");

    List<JsonNode> failed = events(output, "user.login.failed");
    assertThat(failed).hasSize(2);
    assertThat(failed.get(0).path("user").path("id").asString("")).isEqualTo(userId);
    assertThat(failed.get(1).has("user")).isFalse();
    assertThat(output.getOut()).doesNotContain(EMAIL, "nobody@", PASSWORD, "Wrong-password1", accessToken);
  }

  @Nested
  @DisplayName("Refresh token")
  class RefreshTokenEvents {
    @Test
    @DisplayName("Should log the reuse with the owner id when another user is authenticated")
    void shouldLogReuseWithOwnerIdWhenAnotherUserIsAuthenticated(CapturedOutput output) {
      signup(EMAIL);
      String refreshToken = loginRequest(EMAIL, PASSWORD).returnResult(String.class).getResponseCookies()
        .getFirst(JwtCookies.REFRESH_TOKEN_COOKIE).getValue();
      String otherAccessToken = signupAndLogin("other@example.com");

      refreshRequest(refreshToken, null).expectStatus().isOk();
      refreshRequest(refreshToken, otherAccessToken).expectStatus().isUnauthorized();

      JsonNode reuse = event(output, "refresh_token.reuse_detected");
      assertThat(reuse.path("log").path("level").asString("")).isEqualTo("WARN");
      assertThat(reuse.path("user").path("id").asString("")).isEqualTo(userId(EMAIL));
      assertThat(output.getOut()).doesNotContain(refreshToken, otherAccessToken);
    }

    @Test
    @DisplayName("Should log the reuse when revoking the sessions fails")
    void shouldLogReuseWhenRevokingSessionsFails(CapturedOutput output) {
      signup(EMAIL);
      String refreshToken = loginRequest(EMAIL, PASSWORD).returnResult(String.class).getResponseCookies()
        .getFirst(JwtCookies.REFRESH_TOKEN_COOKIE).getValue();
      refreshRequest(refreshToken, null).expectStatus().isOk();
      jdbc.execute("""
        CREATE FUNCTION fail_revoke() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''boom''; END';
        CREATE TRIGGER fail_revoke BEFORE UPDATE ON refresh_tokens FOR EACH ROW EXECUTE FUNCTION fail_revoke();
        """);
      try {
        refreshRequest(refreshToken, null).expectStatus().is5xxServerError();
      } finally {
        jdbc.execute("DROP FUNCTION fail_revoke() CASCADE");
      }

      assertThat(event(output, "refresh_token.reuse_detected").path("user").path("id").asString(""))
        .isEqualTo(userId(EMAIL));
    }

    @Test
    @DisplayName("Should log the reason when a refresh token is expired or unknown")
    void shouldLogReasonWhenRefreshTokenIsExpiredOrUnknown(CapturedOutput output) {
      signup(EMAIL);
      String refreshToken = loginRequest(EMAIL, PASSWORD).returnResult(String.class).getResponseCookies()
        .getFirst(JwtCookies.REFRESH_TOKEN_COOKIE).getValue();
      jdbc.update("UPDATE refresh_tokens SET expires_at = now() - interval '1 day'");

      refreshRequest(refreshToken, null).expectStatus().isUnauthorized();
      refreshRequest("unknown-token", null).expectStatus().isUnauthorized();

      assertThat(events(output, "refresh_token.rejected"))
        .extracting(line -> line.path("event").path("reason").asString("")).containsExactly("expired", "unknown");
    }
  }

  @Test
  @DisplayName("Should warn when an access token is invalid but not when it expired")
  void shouldWarnOnlyWhenAccessTokenIsInvalidAndNotExpired(CapturedOutput output) {
    String expired = jwtService.generate(UUID.randomUUID().toString(), Map.of("type", "access"),
      Duration.ofMinutes(-1));
    String refreshType = jwtService.generate(UUID.randomUUID().toString(), Map.of("type", "refresh"),
      Duration.ofMinutes(1));

    for (String token : List.of(expired, refreshType, refreshType + "tampered")) {
      me(token).expectStatus().isUnauthorized();
    }

    assertThat(events(output, "access_token.invalid"))
      .extracting(line -> line.path("event").path("reason").asString("")).containsExactly("wrong_type", "invalid");
    assertThat(output.getOut()).doesNotContain(refreshType);
  }

  @Test
  @DisplayName("Should log the policy and the user when a request is rate limited")
  void shouldLogPolicyAndUserWhenRequestIsRateLimited(CapturedOutput output) {
    String accessToken = signupAndLogin(EMAIL);

    for (int i = 0; i < 20; i++) {
      me(accessToken).expectStatus().isOk();
    }
    me(accessToken).expectStatus().isEqualTo(429);

    JsonNode exceeded = event(output, "rate_limit.exceeded");
    assertThat(exceeded.path("rate_limit").path("policy").asString("")).isEqualTo("api");
    assertThat(exceeded.path("user").path("id").asString("")).isEqualTo(userId(EMAIL));
  }

  @Test
  @DisplayName("Should log resource, user and trace ids when a resource changes")
  void shouldLogResourceUserAndTraceIdsWhenResourceChanges(CapturedOutput output) {
    String accessToken = signupAndLogin(EMAIL);
    UUID categoryId = createCategory(accessToken, "Secret category", "EXPENSE");
    send(accessToken, HttpMethod.PUT, "/api/v1/categories/" + categoryId, Map.of("name", "Renamed category"));
    UUID transactionId = create(accessToken, "/api/v1/transactions",
      Map.of("categoryId", categoryId, "amount", 987654.32, "date", "2026-01-15", "notes", "Secret notes"));
    send(accessToken, HttpMethod.PUT, "/api/v1/transactions/" + transactionId,
      Map.of("categoryId", categoryId, "amount", 987654.32, "date", "2026-01-16"));
    UUID budgetId = create(accessToken, "/api/v1/monthly-budgets",
      Map.of("categoryId", categoryId, "month", 1, "year", 2026, "expectedAmount", 876543.21));
    send(accessToken, HttpMethod.PUT, "/api/v1/monthly-budgets/" + budgetId,
      Map.of("categoryId", categoryId, "month", 2, "year", 2026, "expectedAmount", 876543.21));
    send(accessToken, HttpMethod.DELETE, "/api/v1/transactions/" + transactionId, null);
    send(accessToken, HttpMethod.DELETE, "/api/v1/monthly-budgets/" + budgetId, null);
    send(accessToken, HttpMethod.DELETE, "/api/v1/categories/" + categoryId, null);

    String userId = userId(EMAIL);
    Map.of("category", categoryId, "transaction", transactionId, "budget", budgetId).forEach((resource, id) -> {
      for (String verb : List.of("created", "updated", "deleted")) {
        JsonNode line = event(output, resource + "." + verb);
        assertThat(line.path(resource).path("id").asString("")).isEqualTo(id.toString());
        assertThat(line.path("user").path("id").asString("")).isEqualTo(userId);
        assertThat(line.path("trace").path("id").asString("")).isNotEmpty();
        assertThat(line.path("span").path("id").asString("")).isNotEmpty();
        assertThat(line.path("service").path("name").asString("")).isEqualTo("oikonomia-api");
      }
    });
    assertThat(output.getOut()).doesNotContain("Secret", "Renamed", "987654", "876543", EMAIL);
  }

  @Test
  @DisplayName("Should not leak the email when the database rejects a concurrent duplicate")
  void shouldNotLeakEmailWhenDatabaseRejectsConcurrentDuplicate(CapturedOutput output) {
    signup(EMAIL);

    assertThatThrownBy(() -> userRepository.save(User.register("Sam", "Aldana", EMAIL, "hash")))
      .isInstanceOf(UserAlreadyExistsException.class);

    assertThat(output.getOut()).contains("users_email_key").doesNotContain(EMAIL);
  }

  @ParameterizedTest
  @DisplayName("Should ignore the trace context when the client sends it")
  @CsvSource({"traceparent, 00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",
    "b3, 4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-1"})
  void shouldIgnoreTraceContextWhenClientSendsIt(String header, String value, CapturedOutput output) {
    client.post().uri("/api/v1/auth/login").header(header, value).contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("email", EMAIL, "password", PASSWORD)).exchange().expectStatus().isUnauthorized();

    assertThat(event(output, "user.login.failed").path("trace").path("id").asString("")).isNotEmpty()
      .isNotEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
  }

  @Test
  @DisplayName("Should not log the login when its transaction fails to commit")
  void shouldNotLogLoginWhenTransactionFailsToCommit(CapturedOutput output) {
    signup(EMAIL);
    // Trigger diferido: el INSERT pasa y el fallo llega en el commit
    jdbc.execute("""
      CREATE FUNCTION fail_commit() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''boom''; END';
      CREATE CONSTRAINT TRIGGER fail_commit AFTER INSERT ON refresh_tokens DEFERRABLE INITIALLY DEFERRED
        FOR EACH ROW EXECUTE FUNCTION fail_commit();
      """);
    try {
      loginRequest(EMAIL, PASSWORD).expectStatus().is5xxServerError();
    } finally {
      jdbc.execute("DROP FUNCTION fail_commit() CASCADE");
    }

    assertThat(events(output, "user.login")).isEmpty();
  }

  private List<JsonNode> events(CapturedOutput output, String action) {
    return output.getOut().lines().filter(line -> line.startsWith("{")).map(json::readTree)
      .filter(line -> action.equals(line.path("event").path("action").asString(""))).toList();
  }

  private JsonNode event(CapturedOutput output, String action) {
    List<JsonNode> found = events(output, action);
    assertThat(found).as(action).hasSize(1);
    return found.getFirst();
  }

  private String userId(String email) {
    return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email).toString();
  }

  private RestTestClient.ResponseSpec signupRequest(String email) {
    return client.post().uri("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("firstName", "Sam", "lastName", "Aldana", "email", email, "password", PASSWORD)).exchange();
  }

  private RestTestClient.ResponseSpec loginRequest(String email, String password) {
    return client.post().uri("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
      .body(Map.of("email", email, "password", password)).exchange();
  }

  private RestTestClient.ResponseSpec refreshRequest(String refreshToken, String accessToken) {
    var request = client.post().uri("/api/v1/auth/refresh").header(HttpHeaders.COOKIE,
      JwtCookies.REFRESH_TOKEN_COOKIE + "=" + refreshToken);
    if (accessToken != null) {
      request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    }
    return request.exchange();
  }

  private RestTestClient.ResponseSpec me(String accessToken) {
    return client.get().uri("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).exchange();
  }

  private UUID create(String accessToken, String uri, Map<String, ?> body) {
    String location = client.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isCreated().returnResult()
      .getResponseHeaders().getLocation().getPath();
    return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
  }

  private void send(String accessToken, HttpMethod method, String uri, Map<String, ?> body) {
    var request = client.method(method).uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
    if (body == null) {
      request.exchange().expectStatus().isNoContent();
    } else {
      request.contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isNoContent();
    }
  }
}
