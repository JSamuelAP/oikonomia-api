package dev.jsamuelap.oikonomiaapi.user.domain.port.out;

public interface PasswordEncoderPort {
  String encode(String rawPassword);

  boolean matches(String rawPassword, String encodedPassword);

  /**
   * Hash válido de una contraseña aleatoria. Se usa para igualar el tiempo de
   * respuesta cuando el usuario no existe.
   */
  String dummyHash();
}
