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
    "management.endpoints.access.default, none", "spring.application.version, '@project.version@'"})
  void shouldDeclarePropertyWhenLoadingMainConfiguration(String name, String expected) throws IOException {
    PropertySource<?> main = new YamlPropertySourceLoader()
      .load("main", new FileSystemResource("src/main/resources/application.yaml")).getFirst();

    assertThat(main.getProperty(name)).hasToString(expected);
  }
}
