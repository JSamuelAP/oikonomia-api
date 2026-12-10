package dev.jsamuelap.oikonomiaapi.shared.security.jwt;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import org.slf4j.MDC;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import dev.jsamuelap.oikonomiaapi.shared.logging.UserIdMdc;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
  private static final String BEARER_PREFIX = "Bearer ";
  private final JwtService jwtService;

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
    throws ServletException, IOException {
    String header = request.getHeader("Authorization");

    if (header == null || !header.startsWith(BEARER_PREFIX)) {
      filterChain.doFilter(request, response);
      return;
    }

    loadPrincipal(header.substring(BEARER_PREFIX.length()));

    try {
      filterChain.doFilter(request, response);
    } finally {
      MDC.remove(UserIdMdc.KEY);
    }
  }

  private void loadPrincipal(String token) {
    try {
      Claims claims = jwtService.parse(token);

      if (!"access".equals(claims.get("type", String.class))) {
        logInvalidToken(log.atWarn(), "wrong_type");
        return;
      }

      UUID userId = UUID.fromString(claims.getSubject());
      String email = claims.get("email", String.class);
      AuthenticatedPrincipal principal = new AuthenticatedPrincipal(userId, email);

      var authentication = new UsernamePasswordAuthenticationToken(principal, null, List.of());

      SecurityContextHolder.getContext().setAuthentication(authentication);
      MDC.put(UserIdMdc.KEY, userId.toString());
    } catch (ExpiredJwtException e) {
      // Lo normal en una sesión inactiva: DEBUG para no inundar los WARN
      SecurityContextHolder.clearContext();
      logInvalidToken(log.atDebug(), "expired");
    } catch (JwtException | IllegalArgumentException e) {
      SecurityContextHolder.clearContext();
      logInvalidToken(log.atWarn(), "invalid");
    }
  }

  private static void logInvalidToken(LoggingEventBuilder event, String reason) {
    event.addKeyValue("event.action", "access_token.invalid").addKeyValue("event.reason", reason)
      .log("Access token rechazado");
  }

}
