package dev.jsamuelap.oikonomiaapi.shared.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.jsamuelap.oikonomiaapi.shared.logging.UserIdMdc;

@DisplayName("JWT authentication filter")
class JwtAuthenticationFilterTest {
  private final JwtService jwtService = new JwtService(new JwtProperties(
    "test-secret-key-only-for-test-32-bytes-min-0123456789", Duration.ofMinutes(15), Duration.ofDays(30)));
  private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

  @AfterEach
  void clearContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @DisplayName("Should remove user.id from the MDC when the chain throws")
  void shouldRemoveUserIdWhenChainThrows() {
    UUID userId = UUID.randomUUID();
    String token = jwtService.generate(userId.toString(), Map.of("type", "access"), Duration.ofMinutes(1));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

    assertThatThrownBy(() -> filter.doFilter(request, new MockHttpServletResponse(), (req, res) -> {
      assertThat(MDC.get(UserIdMdc.KEY)).isEqualTo(userId.toString());
      throw new IllegalStateException("boom");
    })).hasMessage("boom");

    assertThat(MDC.get(UserIdMdc.KEY)).isNull();
  }
}
