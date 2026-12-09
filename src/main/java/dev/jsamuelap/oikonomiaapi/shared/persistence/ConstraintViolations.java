package dev.jsamuelap.oikonomiaapi.shared.persistence;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataIntegrityViolationException;

public final class ConstraintViolations {
  private ConstraintViolations() {}

  // Reads the protocol field: Hibernate's getConstraintName() parses the English
  // message and returns null when lc_messages is another language.
  public static boolean isViolationOf(DataIntegrityViolationException ex, String constraintName) {
    return ex.getMostSpecificCause() instanceof PSQLException cause && cause.getServerErrorMessage() != null
      && constraintName.equals(cause.getServerErrorMessage().getConstraint());
  }
}
