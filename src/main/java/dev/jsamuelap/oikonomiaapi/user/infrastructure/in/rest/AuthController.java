package dev.jsamuelap.oikonomiaapi.user.infrastructure.in.rest;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.jsamuelap.oikonomiaapi.shared.domain.exception.AuthenticationException;
import dev.jsamuelap.oikonomiaapi.shared.logging.UserIdMdc;
import dev.jsamuelap.oikonomiaapi.shared.security.config.SecurityProperties;
import dev.jsamuelap.oikonomiaapi.shared.security.jwt.AuthenticatedPrincipal;
import dev.jsamuelap.oikonomiaapi.shared.security.jwt.JwtCookies;
import dev.jsamuelap.oikonomiaapi.user.domain.exception.UserAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.AuthenticateUserUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.AuthenticationResult;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.LogoutUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.RefreshTokenUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.RegisterUserUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.TokenGeneratorPort;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/api/v1/auth")
@Slf4j
@RequiredArgsConstructor
@Validated
@Tag(name = "Authentication", description = "User authentication endpoints")
public class AuthController {
  private static final String EVENT_ACTION = "event.action";

  private final RegisterUserUseCase registerUserUseCase;
  private final AuthenticateUserUseCase authenticateUserUseCase;
  private final RefreshTokenUseCase refreshTokenUseCase;
  private final LogoutUseCase logoutUseCase;
  private final UserRestMapper mapper;
  private final TokenGeneratorPort tokenGenerator;
  private final SecurityProperties securityProperties;

  @PostMapping("/signup")
  @Operation(summary = "Register a new user account", description = "Creates a new user account")
  @ApiResponse(responseCode = "201", description = "User account registered successfully")
  @ApiResponse(responseCode = "409", description = "User with this email already exists")
  @ApiResponse(responseCode = "429",
    description = "Demasiados intentos desde esta IP. Consulta «Límites de tasa» en la descripción de la API.")
  @SecurityRequirements
  public ResponseEntity<RegisterUserResponse> signup(@Parameter(description = "User account registration request",
    required = true) @Valid @RequestBody final RegisterUserRequest request) {
    UUID userId;
    try {
      userId = registerUserUseCase.registerUser(mapper.toCommand(request));
    } catch (UserAlreadyExistsException ex) {
      log.atWarn().addKeyValue(EVENT_ACTION, "user.register.rejected").addKeyValue("event.reason", "duplicate")
        .log("Registro rechazado");
      throw ex;
    }
    UserIdMdc.with(userId, () -> log.atInfo().addKeyValue(EVENT_ACTION, "user.registered").log("Usuario registrado"));
    return ResponseEntity.status(HttpStatus.CREATED).body(new RegisterUserResponse(userId));
  }

  @PostMapping("/login")
  @Operation(summary = "User login",
    description = "Authenticates a user and returns an access token with a refresh token cookie")
  @ApiResponse(responseCode = "200", description = "Login successful")
  @ApiResponse(responseCode = "401", description = "Invalid credentials")
  @ApiResponse(responseCode = "429",
    description = "Demasiados intentos desde esta IP. Consulta «Límites de tasa» en la descripción de la API.")
  @SecurityRequirements
  public ResponseEntity<LoginResponse> login(@Parameter(description = "User login credentials",
    required = true) @Valid @RequestBody final AuthenticateUserRequest request) {
    AuthenticationResult result = authenticateUserUseCase.authenticate(mapper.toCommand(request));
    UserIdMdc.with(result.userId(), () -> log.atInfo().addKeyValue(EVENT_ACTION, "user.login").log("Login correcto"));

    ResponseCookie cookie = buildRefreshCookie(result.refreshToken(), tokenGenerator.refreshTokenTtl().toSeconds());

    return ResponseEntity.ok().header("Set-Cookie", cookie.toString()).body(new LoginResponse(result.accessToken()));
  }

  @PostMapping("/refresh")
  @Operation(summary = "Refresh access token",
    description = "Refreshes the access token using the refresh token cookie")
  @ApiResponse(responseCode = "200", description = "Token refreshed successfully")
  @ApiResponse(responseCode = "401", description = "Invalid or expired token")
  @ApiResponse(responseCode = "429",
    description = "Demasiados intentos desde esta IP. Consulta «Límites de tasa» en la descripción de la API.")
  @SecurityRequirements
  public ResponseEntity<LoginResponse> refresh(@Parameter(hidden = true) @CookieValue(
    name = JwtCookies.REFRESH_TOKEN_COOKIE, required = false) String refreshTokenCookie) {
    if (refreshTokenCookie == null) {
      throw new AuthenticationException("No se encontró el refresh token");
    }

    AuthenticationResult result = refreshTokenUseCase.refresh(refreshTokenCookie);
    ResponseCookie cookie = buildRefreshCookie(result.refreshToken(), tokenGenerator.refreshTokenTtl().toSeconds());

    return ResponseEntity.ok().header("Set-Cookie", cookie.toString()).body(new LoginResponse(result.accessToken()));
  }

  @PostMapping("/logout")
  @Operation(summary = "User logout",
    description = "Logs out the authenticated user and clears the refresh token cookie")
  @ApiResponse(responseCode = "204", description = "Logout successful")
  public ResponseEntity<Void> logout(
    @Parameter(hidden = true) @AuthenticationPrincipal final AuthenticatedPrincipal principal) {
    logoutUseCase.logout(principal.userId());
    log.atInfo().addKeyValue(EVENT_ACTION, "user.logout").log("Sesión cerrada");

    ResponseCookie expiredCookie = buildRefreshCookie("", 0);

    return ResponseEntity.noContent().header("Set-Cookie", expiredCookie.toString()).build();
  }

  private ResponseCookie buildRefreshCookie(String value, long maxAgeSeconds) {
    return ResponseCookie.from(JwtCookies.REFRESH_TOKEN_COOKIE, value).httpOnly(true)
      .secure(securityProperties.cookieSecure()).sameSite("Strict").path("/api/v1/auth").maxAge(maxAgeSeconds).build();
  }
}
