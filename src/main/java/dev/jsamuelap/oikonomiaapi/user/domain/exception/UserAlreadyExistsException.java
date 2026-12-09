package dev.jsamuelap.oikonomiaapi.user.domain.exception;

import dev.jsamuelap.oikonomiaapi.shared.domain.exception.ConflictException;

public class UserAlreadyExistsException extends ConflictException {
  private static final long serialVersionUID = 1L;
  private static final String MESSAGE = "Ya existe un usuario con este email";

  public UserAlreadyExistsException() {
    super(MESSAGE);
  }

  public UserAlreadyExistsException(Throwable cause) {
    super(MESSAGE, cause);
  }
}
