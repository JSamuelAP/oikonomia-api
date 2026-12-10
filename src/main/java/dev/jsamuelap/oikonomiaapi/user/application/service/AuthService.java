package dev.jsamuelap.oikonomiaapi.user.application.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.jsamuelap.oikonomiaapi.shared.domain.exception.AuthenticationException;
import dev.jsamuelap.oikonomiaapi.shared.logging.UserIdMdc;
import dev.jsamuelap.oikonomiaapi.user.domain.exception.UserAlreadyExistsException;
import dev.jsamuelap.oikonomiaapi.user.domain.model.RefreshToken;
import dev.jsamuelap.oikonomiaapi.user.domain.model.User;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.AuthenticateUserCommand;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.AuthenticateUserUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.AuthenticationResult;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.LogoutUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.RefreshTokenUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.RegisterUserCommand;
import dev.jsamuelap.oikonomiaapi.user.domain.port.in.RegisterUserUseCase;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.PasswordEncoderPort;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.RefreshTokenRepositoryPort;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.TokenGeneratorPort;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.TokenHasherPort;
import dev.jsamuelap.oikonomiaapi.user.domain.port.out.UserRepositoryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService implements RegisterUserUseCase, AuthenticateUserUseCase, RefreshTokenUseCase, LogoutUseCase {
  private static final String EVENT_ACTION = "event.action";

  private final UserRepositoryPort userRepository;
  private final PasswordEncoderPort passwordEncoder;
  private final TokenGeneratorPort tokenGenerator;
  private final TokenHasherPort tokenHasher;
  private final RefreshTokenRepositoryPort refreshTokenRepository;

  public static final String INVALID_REFRESH_TOKEN_MESSAGE = "Refresh token inválido";
  public static final String INVALID_CREDENTIALS_MESSAGE = "Email o contraseña incorrectos";

  @Override
  @Transactional
  public UUID registerUser(RegisterUserCommand command) {
    if (userRepository.existsByEmail(command.email())) {
      throw new UserAlreadyExistsException();
    }

    String hashedPassword = passwordEncoder.encode(command.rawPassword());
    User user = User.register(command.firstName(), command.lastName(), command.email(), hashedPassword);
    User saved = userRepository.save(user);

    return saved.getId();
  }

  @Override
  @Transactional()
  public AuthenticationResult authenticate(AuthenticateUserCommand command) {
    Optional<User> foundUser = userRepository.findByEmail(command.email());

    // Siempre se ejecuta BCrypt, aunque el email no exista, para que el tiempo de
    // respuesta no revele si está registrado
    String hashToCheck = foundUser.map(User::getPasswordHash).orElseGet(passwordEncoder::dummyHash);
    boolean passwordMatches = passwordEncoder.matches(command.rawPassword(), hashToCheck);

    if (foundUser.isEmpty() || !passwordMatches) {
      UserIdMdc.with(foundUser.map(User::getId).orElse(null),
        () -> log.atWarn().addKeyValue(EVENT_ACTION, "user.login.failed").log("Login fallido"));
      throw new AuthenticationException(INVALID_CREDENTIALS_MESSAGE);
    }

    User user = foundUser.get();

    String accessToken = tokenGenerator.generateAccessToken(user.getId(), user.getEmail());
    String rawRefreshToken = tokenGenerator.generateRefreshToken(user.getId());
    persistRefreshToken(user.getId(), rawRefreshToken);

    return new AuthenticationResult(user.getId(), accessToken, rawRefreshToken);
  }

  @Override
  @Transactional(noRollbackFor = AuthenticationException.class)
  public AuthenticationResult refresh(String rawRefreshToken) {
    String presentedHash = tokenHasher.hash(rawRefreshToken);

    RefreshToken storedToken = refreshTokenRepository.findByTokenHash(presentedHash).orElseThrow(() -> {
      logRejectedRefreshToken("unknown");
      return new AuthenticationException(INVALID_REFRESH_TOKEN_MESSAGE);
    });

    if (storedToken.isRevoked()) {
      // Alguien está reusando un token que ya fue rotado o expirado, significa que
      // fue robado
      // Antes de revocar: si la revocación falla, el reuso queda registrado
      // igualmente
      UserIdMdc.with(storedToken.getUserId(),
        () -> log.atWarn().addKeyValue(EVENT_ACTION, "refresh_token.reuse_detected").log("Reuso de refresh token"));
      refreshTokenRepository.revokeAllByUserId(storedToken.getUserId());
      throw new AuthenticationException(INVALID_REFRESH_TOKEN_MESSAGE);
    }

    if (storedToken.isExpired()) {
      logRejectedRefreshToken("expired");
      throw new AuthenticationException(INVALID_REFRESH_TOKEN_MESSAGE);
    }

    User user = userRepository.findById(storedToken.getUserId())
      .orElseThrow(() -> new AuthenticationException(INVALID_REFRESH_TOKEN_MESSAGE));

    // Guardar nuevo refresh token
    String newRawRefreshToken = tokenGenerator.generateRefreshToken(user.getId());
    String newTokenHash = tokenHasher.hash(newRawRefreshToken);
    Instant newExpiresAt = Instant.now().plus(tokenGenerator.refreshTokenTtl());
    RefreshToken newToken = RefreshToken.issue(user.getId(), newTokenHash, newExpiresAt);
    RefreshToken savedNewToken = refreshTokenRepository.save(newToken);

    // Rotar refresh token anterior
    storedToken.markReplacedBy(savedNewToken.getId());
    refreshTokenRepository.save(storedToken);

    String newAccessToken = tokenGenerator.generateAccessToken(user.getId(), user.getEmail());

    return new AuthenticationResult(user.getId(), newAccessToken, newRawRefreshToken);
  }

  @Override
  @Transactional
  public void logout(UUID userId) {
    refreshTokenRepository.revokeAllByUserId(userId);
  }

  private static void logRejectedRefreshToken(String reason) {
    log.atWarn().addKeyValue(EVENT_ACTION, "refresh_token.rejected").addKeyValue("event.reason", reason)
      .log("Refresh token rechazado");
  }

  private void persistRefreshToken(UUID userId, String rawRefreshToken) {
    String tokenHash = tokenHasher.hash(rawRefreshToken);
    Instant expiresAt = Instant.now().plus(tokenGenerator.refreshTokenTtl());

    RefreshToken refreshToken = RefreshToken.issue(userId, tokenHash, expiresAt);
    refreshTokenRepository.save(refreshToken);
  }
}
