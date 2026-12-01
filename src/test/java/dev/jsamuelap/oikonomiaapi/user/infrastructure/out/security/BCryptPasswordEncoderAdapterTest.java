package dev.jsamuelap.oikonomiaapi.user.infrastructure.out.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@DisplayName("BCrypt password encoder adapter")
class BCryptPasswordEncoderAdapterTest {
  private static final int FAST_STRENGTH = 4;

  private BCryptPasswordEncoderAdapter adapter;

  @BeforeEach
  void setUp() {
    adapter = new BCryptPasswordEncoderAdapter(new BCryptPasswordEncoder(FAST_STRENGTH));
  }

  @Test
  @DisplayName("Should provide a valid BCrypt dummy hash")
  void shouldProvideValidBcryptDummyHash() {
    assertThat(adapter.dummyHash()).isNotBlank().startsWith("$2");
  }

  @Test
  @DisplayName("Should return the same dummy hash on every call")
  void shouldReturnSameDummyHash() {
    assertThat(adapter.dummyHash()).isEqualTo(adapter.dummyHash());
  }

  @Test
  @DisplayName("Should not match any password against the dummy hash")
  void shouldNotMatchPasswordAgainstDummyHash() {
    assertThat(adapter.matches("Password123!", adapter.dummyHash())).isFalse();
  }

  @Test
  @DisplayName("Should match the encoded password")
  void shouldMatchEncodedPassword() {
    String encoded = adapter.encode("Password123!");
    assertThat(adapter.matches("Password123!", encoded)).isTrue();
  }
}
