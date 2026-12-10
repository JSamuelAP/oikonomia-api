package dev.jsamuelap.oikonomiaapi.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import dev.jsamuelap.oikonomiaapi.support.ApiFlowTestSupport;

@DisplayName("Error handling E2E tests")
public class ErrorHandlingFlowTest extends ApiFlowTestSupport {
  private String authorization;

  @BeforeEach
  void login() {
    authorization = "Bearer " + signupAndLogin("sam@example.com");
  }

  @Nested
  @DisplayName("Framework errors")
  class FrameworkErrors {
    @Test
    @DisplayName("Should return not found when route does not exist")
    void shouldReturnNotFoundWhenRouteDoesNotExist() {
      client.get().uri("/api/v1/no-existe").header(HttpHeaders.AUTHORIZATION, authorization)
        .header(HttpHeaders.ACCEPT_LANGUAGE, "en").exchange().expectStatus().isNotFound().expectBody()
        .jsonPath("$.title").isEqualTo("Recurso no encontrado").jsonPath("$.detail")
        .isEqualTo("No existe el recurso solicitado");
    }

    @Test
    @DisplayName("Should return method not allowed with Allow header when method is not supported")
    void shouldReturnMethodNotAllowedWhenMethodIsNotSupported() {
      client.patch().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization).exchange()
        .expectStatus().isEqualTo(405).expectHeader()
        .value(HttpHeaders.ALLOW, allow -> assertThat(allow).contains("GET", "POST")).expectBody().jsonPath("$.title")
        .isEqualTo("Método no permitido").jsonPath("$.detail")
        .value(String.class, detail -> assertThat(detail).startsWith("El método PATCH no está permitido"));
    }

    @Test
    @DisplayName("Should return not acceptable when response format is not supported")
    void shouldReturnNotAcceptableWhenResponseFormatIsNotSupported() {
      client.get().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization)
        .accept(MediaType.IMAGE_PNG).exchange().expectStatus().isEqualTo(406).expectBody().jsonPath("$.title")
        .isEqualTo("Formato no disponible").jsonPath("$.detail")
        .value(String.class, detail -> assertThat(detail).startsWith("No se puede responder en el formato solicitado"));
    }

    @Test
    @DisplayName("Should return unsupported media type when content type is not JSON")
    void shouldReturnUnsupportedMediaTypeWhenContentTypeIsNotJson() {
      client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization)
        .contentType(MediaType.TEXT_PLAIN).body("Groceries").exchange().expectStatus().isEqualTo(415).expectBody()
        .jsonPath("$.title").isEqualTo("Tipo de contenido no soportado").jsonPath("$.detail")
        .value(String.class, detail -> assertThat(detail).startsWith("El tipo text/plain"));
    }

    @Test
    @DisplayName("Should return unsupported media type when content type is malformed")
    void shouldReturnUnsupportedMediaTypeWhenContentTypeIsMalformed() {
      client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization)
        .header(HttpHeaders.CONTENT_TYPE, "invalido").exchange().expectStatus().isEqualTo(415).expectBody()
        .jsonPath("$.detail").isEqualTo("No se pudo interpretar el header Content-Type");
    }
  }

  @Nested
  @DisplayName("Bad requests")
  class BadRequests {
    @Test
    @DisplayName("Should return custom detail when body is unreadable")
    void shouldReturnCustomDetailWhenBodyIsUnreadable() {
      client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization)
        .contentType(MediaType.APPLICATION_JSON).body("{").exchange().expectStatus().isBadRequest().expectBody()
        .jsonPath("$.title").isEqualTo("Solicitud invalida").jsonPath("$.detail")
        .isEqualTo("No se pudo leer el cuerpo de la solicitud");
    }

    @Test
    @DisplayName("Should return field errors when body is invalid")
    void shouldReturnFieldErrorsWhenBodyIsInvalid() {
      client.post().uri("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, authorization)
        .contentType(MediaType.APPLICATION_JSON).body(Map.of("name", "Groceries")).exchange().expectStatus()
        .isBadRequest().expectBody().jsonPath("$.title").isEqualTo("Solicitud invalida").jsonPath("$.detail")
        .isEqualTo("El cuerpo de la solicitud no es valido").jsonPath("$.errors[0].field").isEqualTo("flowType");
    }

    @Test
    @DisplayName("Should return custom detail when request parameter is missing")
    void shouldReturnCustomDetailWhenRequestParameterIsMissing() {
      client.get().uri("/api/v1/transactions").header(HttpHeaders.AUTHORIZATION, authorization).exchange()
        .expectStatus().isBadRequest().expectBody().jsonPath("$.title").isEqualTo("Solicitud invalida")
        .jsonPath("$.detail").isEqualTo("El parámetro 'month' es obligatorio");
    }
  }
}
