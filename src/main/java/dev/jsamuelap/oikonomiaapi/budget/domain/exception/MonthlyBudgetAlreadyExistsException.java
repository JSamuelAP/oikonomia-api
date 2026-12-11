package dev.jsamuelap.oikonomiaapi.budget.domain.exception;

import dev.jsamuelap.oikonomiaapi.shared.domain.exception.ConflictException;

public class MonthlyBudgetAlreadyExistsException extends ConflictException {
  private static final long serialVersionUID = 1L;
  private static final String MESSAGE = "Ya existe un presupuesto para esa categoría en el %d-%d";

  private final String clientDetail;

  public MonthlyBudgetAlreadyExistsException(String categoryName, Short month, Short year) {
    super(MESSAGE.formatted(month, year));
    this.clientDetail = "Ya existe un presupuesto de %s para el %d-%d".formatted(categoryName, month, year);
  }

  // Used by the persistence adapter, which cannot know the category name.
  public MonthlyBudgetAlreadyExistsException(Short month, Short year, Throwable cause) {
    super(MESSAGE.formatted(month, year), cause);
    this.clientDetail = MESSAGE.formatted(month, year);
  }

  @Override
  public String detail() {
    return clientDetail;
  }
}
