package dev.jsamuelap.oikonomiaapi.shared.security.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.jsamuelap.oikonomiaapi.shared.security.jwt.JwtService;
import dev.jsamuelap.oikonomiaapi.support.IntegrationTestSupport;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.encoder.Encoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@TestPropertySource(properties = {"app.rate-limit.enabled=true", "app.rate-limit.login.capacity=2",
  "app.rate-limit.login.refill-tokens=1", "app.rate-limit.login.refill-period=1h", "app.rate-limit.signup.capacity=2",
  "app.rate-limit.signup.refill-tokens=1", "app.rate-limit.signup.refill-period=1h",
  "app.rate-limit.refresh.capacity=2", "app.rate-limit.refresh.refill-tokens=1",
  "app.rate-limit.refresh.refill-period=1h", "app.rate-limit.api.capacity=2", "app.rate-limit.api.refill-tokens=1",
  "app.rate-limit.api.refill-period=1h"})
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Rate limit flow")
public class RateLimitFlowTest extends IntegrationTestSupport {
  private static final String ORIGIN = "http://localhost:4200";

  @Autowired
  private RestTestClient client;

  @Autowired
  private JwtService jwtService;

  @Test
  @DisplayName("Should reject login after the burst with Retry-After and CORS headers")
  void shouldRejectLoginAfterTheBurstWithRetryAfterAndCorsHeaders() {
    attemptLogin().expectStatus().isUnauthorized().expectHeader().valueEquals("RateLimit-Limit", "2").expectHeader()
      .valueEquals("RateLimit-Remaining", "1").expectHeader().exists("RateLimit-Reset");
    attemptLogin().expectStatus().isUnauthorized().expectHeader().valueEquals("RateLimit-Remaining", "0");

    attemptLogin().expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS).expectHeader().exists(HttpHeaders.RETRY_AFTER)
      .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON).expectHeader()
      .valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN).expectHeader()
      .value(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS,
        exposed -> assertThat(exposed).contains("Retry-After", "RateLimit-Remaining", "RateLimit-Reset"));
  }

  @Test
  @DisplayName("Should document RateLimit-Reset next to RateLimit-Limit")
  void shouldDocumentRateLimitResetNextToRateLimitLimit() {
    client.get().uri("/api-docs").exchange().expectStatus().isOk().expectBody()
      .jsonPath("$.paths['/api/v1/auth/login'].post.responses['429'].headers.RateLimit-Limit").exists()
      .jsonPath("$.paths['/api/v1/auth/login'].post.responses['429'].headers.RateLimit-Reset").exists()
      .jsonPath("$.paths['/api/v1/users/me'].get.responses['200'].headers.RateLimit-Limit").exists()
      .jsonPath("$.paths['/api/v1/users/me'].get.responses['200'].headers.RateLimit-Reset").exists()
      .jsonPath("$.paths['/api/v1/users/me'].get.responses['200'].headers.Retry-After").doesNotExist()
      .jsonPath("$.paths['/api/v1/auth/login'].post.responses['401'].headers.RateLimit-Limit").exists()
      .jsonPath("$.paths['/api/v1/auth/login'].post.responses['401'].headers.RateLimit-Remaining").exists()
      .jsonPath("$.paths['/api/v1/auth/login'].post.responses['401'].headers.RateLimit-Reset").exists()
      .jsonPath("$.paths['/api/v1/users/me'].get.responses['401'].headers.RateLimit-Reset").exists();
  }

  @Test
  @DisplayName("Should not consume tokens with CORS preflight")
  void shouldNotConsumeTokensWithCorsPreflight() {
    for (int i = 0; i < 5; i++) {
      client.options().uri("/api/v1/auth/refresh").header(HttpHeaders.ORIGIN, ORIGIN)
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST").exchange().expectStatus().isOk().expectHeader()
        .doesNotExist("RateLimit-Reset");
    }

    client.post().uri("/api/v1/auth/refresh").exchange().expectStatus().isUnauthorized();
  }

  @Test
  @DisplayName("Should count API requests per user even from the same IP")
  void shouldCountApiRequestsPerUserEvenFromTheSameIp() {
    String userA = accessTokenOf(insertUser());
    String userB = accessTokenOf(insertUser());

    me(userA).expectStatus().isOk();
    me(userA).expectStatus().isOk();
    me(userA).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);

    me(userB).expectStatus().isOk();
  }

  @Test
  @DisplayName("Should log the policy and the user when a request is rate limited")
  void shouldLogPolicyAndUserWhenRequestIsRateLimited(CapturedOutput output) {
    UUID userId = insertUser();
    String accessToken = accessTokenOf(userId);
    me(accessToken).expectStatus().isOk();
    me(accessToken).expectStatus().isOk();

    // ECS solo para esta petición: Logback se configura una sola vez por JVM
    Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    ConsoleAppender<ILoggingEvent> console = (ConsoleAppender<ILoggingEvent>) root.getAppender("CONSOLE");
    Encoder<ILoggingEvent> textEncoder = console.getEncoder();
    StructuredLogEncoder ecs = new StructuredLogEncoder();
    ecs.setContext(root.getLoggerContext());
    ecs.setFormat("ecs");
    ecs.setCharset(StandardCharsets.UTF_8);
    ecs.start();
    console.setEncoder(ecs);
    try {
      me(accessToken).expectStatus().isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    } finally {
      console.setEncoder(textEncoder);
    }

    ObjectMapper json = new ObjectMapper();
    JsonNode exceeded = output.getOut().lines().filter(line -> line.startsWith("{")).map(json::readTree)
      .filter(line -> "rate_limit.exceeded".equals(line.path("event").path("action").asString(""))).findFirst()
      .orElseThrow();
    assertThat(exceeded.path("rate_limit").path("policy").asString("")).isEqualTo("api");
    assertThat(exceeded.path("user").path("id").asString("")).isEqualTo(userId.toString());
  }

  private RestTestClient.ResponseSpec attemptLogin() {
    return client.post().uri("/api/v1/auth/login").header(HttpHeaders.ORIGIN, ORIGIN)
      .contentType(MediaType.APPLICATION_JSON).body(Map.of("email", "nobody@example.com", "password", "Wrong123!"))
      .exchange();
  }

  private RestTestClient.ResponseSpec me(String accessToken) {
    return client.get().uri("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).exchange();
  }

  private String accessTokenOf(UUID userId) {
    return jwtService.generate(userId.toString(), Map.of("email", "user@example.com", "type", "access"),
      Duration.ofMinutes(5));
  }
}
