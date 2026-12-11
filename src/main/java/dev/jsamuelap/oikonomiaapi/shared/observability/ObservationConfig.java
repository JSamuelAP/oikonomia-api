package dev.jsamuelap.oikonomiaapi.shared.observability;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;

import io.micrometer.observation.ObservationPredicate;

@Configuration
public class ObservationConfig {

  // Las probes inundarían las trazas y http.server.requests
  @Bean
  ObservationPredicate skipActuatorRequests() {
    return (name, context) -> !(context instanceof ServerRequestObservationContext request
      && request.getCarrier().getRequestURI().startsWith("/actuator"));
  }
}
