package dev.jsamuelap.oikonomiaapi.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import com.sun.net.httpserver.HttpServer;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

// El appender queda en el logger raíz hasta que se cierra el contexto
@DirtiesContext
@ActiveProfiles({"dev", "otel"})
@DisplayName("OpenTelemetry export E2E tests")
public class OtelExportFlowTest extends ApiFlowTestSupport {
  private static final String EMAIL = "sam@example.com";
  private static final String INTERCEPTOR = "org.springframework.modulith.observability.support.ModuleEntryInterceptor";

  // El protobuf de OTLP lleva los textos en claro: basta buscarlos en los bytes
  private static final Map<String, ByteArrayOutputStream> RECEIVED = new ConcurrentHashMap<>();
  private static HttpServer collector;

  // El collector no se para: el contexto envía lo pendiente al cerrarse, después
  // de @AfterAll
  @BeforeAll
  static void startCollector() throws IOException, ClassNotFoundException {
    // Modulith cachea sus interceptores en un campo estático, ligados al registry
    // del primer contexto de la JVM
    ((Map<?, ?>) ReflectionTestUtils.getField(Class.forName(INTERCEPTOR), "CACHE")).clear();

    collector = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
    collector.createContext("/", exchange -> {
      byte[] body = exchange.getRequestBody().readAllBytes();
      RECEIVED.computeIfAbsent(exchange.getRequestURI().getPath(), path -> new ByteArrayOutputStream())
        .writeBytes(body);
      exchange.sendResponseHeaders(200, -1);
      exchange.close();
    });
    collector.start();
  }

  @DynamicPropertySource
  static void otelProperties(DynamicPropertyRegistry registry) {
    registry.add("OTLP_ENDPOINT", () -> "http://127.0.0.1:" + collector.getAddress().getPort());
    registry.add("DEPLOYMENT_ENVIRONMENT", () -> "e2e-environment");
    registry.add("spring.application.version", () -> "9.9.9-e2e");
    registry.add("management.tracing.sampling.probability", () -> "1.0");
    registry.add("management.opentelemetry.tracing.export.schedule-delay", () -> "100ms");
    registry.add("management.opentelemetry.logging.export.schedule-delay", () -> "100ms");
    registry.add("management.otlp.metrics.export.step", () -> "1s");
  }

  @Test
  @DisplayName("Should export traces, metrics and logs without sensitive data when the otel profile is active")
  void shouldExportSignalsWithoutSensitiveDataWhenOtelProfileIsActive() {
    String accessToken = signupAndLogin(EMAIL);
    String userId = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, EMAIL).toString();
    client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    UUID categoryId = createCategory(accessToken, "Secret category", "EXPENSE");
    post(accessToken, "/api/v1/categories", Map.of("name", "Secret category", "flowType", "EXPENSE"), 409);
    Map<String, ?> budget = Map.of("categoryId", categoryId, "month", 1, "year", 2026, "expectedAmount", 876543.21);
    post(accessToken, "/api/v1/monthly-budgets", budget, 201);
    post(accessToken, "/api/v1/monthly-budgets", budget, 409);
    post(accessToken, "/api/v1/transactions",
      Map.of("categoryId", categoryId, "amount", 987654.32, "date", "2026-01-15"), 201);

    await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> {
      assertThat(received("/v1/traces")).contains("insert into transactions", "?", "Ya existe una categoría con ese",
        "service.name", "oikonomia-api", "service.version", "9.9.9-e2e", "deployment.environment.name",
        "e2e-environment");
      assertThat(received("/v1/logs")).contains("event.action", "user.login", "transaction.created", "transaction.id",
        "user.id", userId, "9.9.9-e2e", "e2e-environment");
      assertThat(received("/v1/metrics")).contains("http.server.requests", "hikaricp.connections",
        "spring.data.repository.invocations", "module.", "9.9.9-e2e", "e2e-environment");
    });

    for (String signal : new String[]{"/v1/traces", "/v1/logs", "/v1/metrics"}) {
      assertThat(received(signal)).as(signal).doesNotContain(EMAIL, PASSWORD, accessToken, "Secret", "987654",
        "876543");
    }
    assertThat(received("/v1/traces")).doesNotContain("/actuator");
    assertThat(received("/v1/metrics")).doesNotContain("/actuator");
  }

  private void post(String accessToken, String uri, Map<String, ?> body, int expectedStatus) {
    client.post().uri(uri).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
      .contentType(MediaType.APPLICATION_JSON).body(body).exchange().expectStatus().isEqualTo(expectedStatus);
  }

  private static String received(String path) {
    ByteArrayOutputStream body = RECEIVED.get(path);
    return body == null ? "" : body.toString(StandardCharsets.UTF_8);
  }
}
