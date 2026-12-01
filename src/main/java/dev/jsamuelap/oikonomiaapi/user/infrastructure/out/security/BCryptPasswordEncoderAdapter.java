package dev.jsamuelap.oikonomiaapi.user.infrastructure.out.security;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import dev.jsamuelap.oikonomiaapi.user.domain.port.out.PasswordEncoderPort;

@Component
public class BCryptPasswordEncoderAdapter implements PasswordEncoderPort {
  private final PasswordEncoder passwordEncoder;
  private final String dummyPasswordHash;

  public BCryptPasswordEncoderAdapter(PasswordEncoder passwordEncoder) {
    this.passwordEncoder = passwordEncoder;
    // Se genera con el mismo encoder para que su coste coincida con el de los
    // hashes reales
    this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
  }

  @Override
  public String encode(String rawPassword) {
    return passwordEncoder.encode(rawPassword);
  }

  @Override
  public boolean matches(String rawPassword, String encodedPassword) {
    return passwordEncoder.matches(rawPassword, encodedPassword);
  }

  @Override
  public String dummyHash() {
    return dummyPasswordHash;
  }
}
