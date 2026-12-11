package dev.jsamuelap.oikonomiaapi.shared.domain.exception;

public class ConflictException extends DomainException {
  private static final long serialVersionUID = 1L;

  public ConflictException(String message) {
    super(message);
  }

  public ConflictException(String message, Throwable cause) {
    super(message, cause);
  }

  /**
   * Texto para el cliente. {@code getMessage()} acaba en las trazas: lo que deba
   * ver solo el cliente, como un nombre de categoría, va aquí.
   */
  public String detail() {
    return getMessage();
  }
}
