package dev.jsamuelap.oikonomiaapi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.FileSystemResource;

// Los tests usan su propio application.yaml, que reemplaza al principal: sin esto, alterarlo no rompe nada
@DisplayName("Main configuration")
class MainConfigurationTest {

  @ParameterizedTest
  @DisplayName("Should declare property when loading the main application.yaml")
  @CsvSource({"spring.datasource.hikari.data-source-properties.logServerErrorDetail, false",
    "logging.structured.format.console, ecs", "management.tracing.mdc.trace-id-key, trace.id",
    "management.tracing.mdc.span-id-key, span.id", "management.tracing.propagation.consume, ''",
    "management.endpoints.access.default, none", "spring.application.version, '@project.version@'",
    "management.otlp.metrics.export.enabled, false", "management.tracing.export.otlp.enabled, false",
    "management.logging.export.otlp.enabled, false",
    "management.tracing.sampling.probability, '${TRACING_SAMPLING_PROBABILITY:1.0}'", "jdbc.includes, query",
    "management.metrics.distribution.percentiles-histogram[http.server.requests], true",
    "management.metrics.distribution.percentiles-histogram[spring.data.repository.invocations], true",
    "management.metrics.distribution.percentiles-histogram[hikaricp.connections.acquire], true",
    "management.metrics.distribution.percentiles-histogram[jdbc.query], true",
    "jdbc.datasource-proxy.include-parameter-values, false", "management.endpoint.health.show-details, never",
    "management.endpoint.health.cache.time-to-live, 5s", "management.endpoint.health.show-components, never",
    "management.observations.enable.spring.security, false",
    "management.opentelemetry.resource-attributes[service.version], '${spring.application.version:unknown}'",
    "management.opentelemetry.resource-attributes[deployment.environment.name], '${DEPLOYMENT_ENVIRONMENT:local}'",
    "management.endpoint.health.access, read-only", "management.endpoints.web.exposure.include, health",
    "management.endpoint.health.probes.enabled, true", "app.rate-limit.enabled, true",
    "app.security.cookie-secure, true", "springdoc.api-docs.enabled, false", "springdoc.swagger-ui.enabled, false"})
  void shouldDeclarePropertyWhenLoadingMainConfiguration(String name, String expected) throws IOException {
    assertThat(property("application.yaml", name)).hasToString(expected);
  }

  @ParameterizedTest
  @DisplayName("Should declare property when loading a profile file")
  @CsvSource({
    "application-otel.yaml, management.opentelemetry.otlp.endpoint, '${OTLP_ENDPOINT:http://localhost:4318}'"})
  void shouldDeclarePropertyWhenLoadingProfileFile(String file, String name, String expected) throws IOException {
    assertThat(property(file, name)).hasToString(expected);
  }

  private static Object property(String file, String name) throws IOException {
    PropertySource<?> source = new YamlPropertySourceLoader()
      .load(file, new FileSystemResource("src/main/resources/" + file)).getFirst();
    return source.getProperty(name);
  }
}
