package dev.jsamuelap.oikonomiaapi.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.ConversionNotSupportedException;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.method.MethodValidationException;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.web.bind.MissingPathVariableException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Global exception handler")
class GlobalExceptionHandlerTest {
  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Nested
  @DisplayName("Spring MVC errors")
  class SpringMvcErrors {
    @Test
    @DisplayName("Should log the exception when status is 5xx")
    void shouldLogExceptionWhenStatusIsServerError(CapturedOutput output) {
      handle(HttpStatus.INTERNAL_SERVER_ERROR);

      assertThat(output).contains("Error inesperado", "IllegalStateException: boom");
    }

    @Test
    @DisplayName("Should not log the exception when status is 4xx")
    void shouldNotLogExceptionWhenStatusIsClientError(CapturedOutput output) {
      handle(HttpStatus.NOT_FOUND);

      assertThat(output).doesNotContain("Error inesperado");
    }

    private void handle(HttpStatus status) {
      handler.handleExceptionInternal(new IllegalStateException("boom"), null, new HttpHeaders(), status,
        new ServletWebRequest(new MockHttpServletRequest()));
    }
  }

  @Nested
  @DisplayName("Unexpected errors")
  class UnexpectedErrors {
    @Test
    @DisplayName("Should log the exception when error is unexpected")
    void shouldLogExceptionWhenErrorIsUnexpected(CapturedOutput output) {
      handler.handleUnknownException(new IllegalStateException("boom"));

      assertThat(output).contains("Error inesperado", "IllegalStateException: boom");
    }
  }

  @Nested
  @DisplayName("Spring server error messages")
  class SpringServerErrorMessages {
    static Stream<Exception> serverErrors() throws NoSuchMethodException {
      return Stream.of(new HttpMessageNotWritableException("boom"),
        new MissingPathVariableException("id", new MethodParameter(Object.class.getMethod("equals", Object.class), 0)),
        new ConversionNotSupportedException("boom", Integer.class, null),
        new MethodValidationException(mock(MethodValidationResult.class)), new AsyncRequestTimeoutException());
    }

    @ParameterizedTest
    @DisplayName("Should respond in Spanish when Spring fails with 5xx")
    @MethodSource("serverErrors")
    void shouldRespondInSpanishWhenSpringFailsWithServerError(Exception error) throws Exception {
      var messages = new ResourceBundleMessageSource();
      messages.setBasename("messages");
      messages.setDefaultEncoding("UTF-8");
      handler.setMessageSource(messages);

      var response = handler.handleException(error, new ServletWebRequest(new MockHttpServletRequest()));

      var problem = (ProblemDetail) response.getBody();
      assertThat(problem.getTitle()).isEqualTo("Error del servidor");
      assertThat(problem.getDetail()).isEqualTo("Ocurrió un error inesperado");
    }
  }
}
