package dev.jsamuelap.oikonomiaapi.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

import io.micrometer.registry.otlp.OtlpMeterRegistry;
import io.opentelemetry.sdk.logs.export.LogRecordExporter;
import io.opentelemetry.sdk.trace.export.SpanExporter;

@DisplayName("Actuator and default telemetry E2E tests")
public class ActuatorFlowTest extends ApiFlowTestSupport {

  @Autowired
  private ApplicationContext context;

  @ParameterizedTest
  @DisplayName("Should answer without details when an anonymous client calls a health probe")
  @ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
  void shouldAnswerWithoutDetailsWhenAnonymousClientCallsHealthProbe(String path) {
    client.get().uri(path).exchange().expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("UP")
      .jsonPath("$.components").doesNotExist().jsonPath("$.details").doesNotExist();
  }

  @ParameterizedTest
  @DisplayName("Should not expose the endpoint when it is not health")
  @ValueSource(strings = {"/actuator/env", "/actuator/metrics", "/actuator/modulith"})
  void shouldNotExposeEndpointWhenItIsNotHealth(String path) {
    String accessToken = signupAndLogin("sam@example.com");

    client.get().uri(path).exchange().expectStatus().isUnauthorized();
    client.get().uri(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken).exchange().expectStatus()
      .isNotFound();
  }

  @Test
  @DisplayName("Should not create OTLP exporters when the otel profile is inactive")
  void shouldNotCreateOtlpExportersWhenOtelProfileIsInactive() {
    assertThat(context.getBeanNamesForType(SpanExporter.class)).isEmpty();
    assertThat(context.getBeanNamesForType(LogRecordExporter.class)).isEmpty();
    assertThat(context.getBeanNamesForType(OtlpMeterRegistry.class)).isEmpty();
  }
}
