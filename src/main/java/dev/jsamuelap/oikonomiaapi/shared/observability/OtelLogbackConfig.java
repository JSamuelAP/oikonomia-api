package dev.jsamuelap.oikonomiaapi.shared.observability;

import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import dev.jsamuelap.oikonomiaapi.shared.logging.UserIdMdc;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;

/**
 * Añade el appender de OTLP al logger raíz desde Java: con un
 * {@code logback-spring.xml} habría que repetir la elección entre ECS y texto
 * que Boot ya hace.
 */
@Configuration
@Profile("otel")
public class OtelLogbackConfig {

  @Bean(destroyMethod = "close")
  AutoCloseable openTelemetryLogAppender(OpenTelemetry openTelemetry) {
    Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    OpenTelemetryAppender appender = new OpenTelemetryAppender();
    appender.setContext((LoggerContext) LoggerFactory.getILoggerFactory());
    appender.setName("OTEL");
    appender.setKeyValuePairAttributesIncluded("*");
    appender.setMdcAttributesIncluded(UserIdMdc.KEY);
    appender.setOpenTelemetry(openTelemetry);
    appender.start();
    root.addAppender(appender);
    return () -> {
      root.detachAppender(appender);
      appender.stop();
    };
  }
}
