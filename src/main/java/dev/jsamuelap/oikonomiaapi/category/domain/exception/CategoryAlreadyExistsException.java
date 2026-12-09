package dev.jsamuelap.oikonomiaapi.category.domain.exception;

import dev.jsamuelap.oikonomiaapi.category.domain.model.FlowType;
import dev.jsamuelap.oikonomiaapi.shared.domain.exception.ConflictException;

public class CategoryAlreadyExistsException extends ConflictException {
  private static final long serialVersionUID = 1L;

  public CategoryAlreadyExistsException(String name, FlowType flowType) {
    super(message(name, flowType));
  }

  public CategoryAlreadyExistsException(String name, FlowType flowType, Throwable cause) {
    super(message(name, flowType), cause);
  }

  private static String message(String name, FlowType flowType) {
    return "Ya existe una categoría de %s con el nombre '%s'"
      .formatted(flowType == FlowType.EXPENSE ? "gasto" : "ingreso", name);
  }
}
