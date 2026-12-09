package dev.jsamuelap.oikonomiaapi.shared.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;
import org.springframework.dao.DataIntegrityViolationException;

@DisplayName("Constraint violations")
class ConstraintViolationsTest {
  // Protocol fields: S severity, C SQL state, M translated message, n constraint
  // name.
  private static final String SPANISH_ERROR = "SERROR\0C23505\0"
    + "Mllave duplicada viola restricción de unicidad «idx_unique»\0nidx_unique\0";

  @Nested
  @DisplayName("Is violation of")
  class IsViolationOf {
    @Test
    @DisplayName("Should match when server message is not in English")
    void shouldMatchWhenServerMessageIsNotInEnglish() {
      DataIntegrityViolationException ex = violation(new PSQLException(new ServerErrorMessage(SPANISH_ERROR)));

      assertThat(ConstraintViolations.isViolationOf(ex, "idx_unique")).isTrue();
    }

    @Test
    @DisplayName("Should not match when constraint is another")
    void shouldNotMatchWhenConstraintIsAnother() {
      DataIntegrityViolationException ex = violation(new PSQLException(new ServerErrorMessage(SPANISH_ERROR)));

      assertThat(ConstraintViolations.isViolationOf(ex, "idx_other")).isFalse();
    }

    @Test
    @DisplayName("Should not match when cause is not from PostgreSQL")
    void shouldNotMatchWhenCauseIsNotFromPostgreSql() {
      DataIntegrityViolationException ex = violation(new SQLException("constraint \"idx_unique\""));

      assertThat(ConstraintViolations.isViolationOf(ex, "idx_unique")).isFalse();
    }
  }

  // Hibernate cannot extract the name from a translated message, so it passes
  // null.
  private static DataIntegrityViolationException violation(SQLException cause) {
    return new DataIntegrityViolationException("duplicate", new ConstraintViolationException("duplicate", cause, null));
  }
}
