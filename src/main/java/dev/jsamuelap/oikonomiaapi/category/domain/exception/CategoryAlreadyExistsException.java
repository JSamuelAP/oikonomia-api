package dev.jsamuelap.oikonomiaapi.category.domain.exception;

import dev.jsamuelap.oikonomiaapi.category.domain.model.FlowType;
import dev.jsamuelap.oikonomiaapi.shared.domain.exception.ConflictException;

public class CategoryAlreadyExistsException extends ConflictException {
  private static final long serialVersionUID = 1L;
  private static final String MESSAGE = "Ya existe una categoría con ese nombre";

  private final String clientDetail;

  public CategoryAlreadyExistsException(String name, FlowType flowType) {
    super(MESSAGE);
    this.clientDetail = detail(name, flowType);
  }

  public CategoryAlreadyExistsException(String name, FlowType flowType, Throwable cause) {
    super(MESSAGE, cause);
    this.clientDetail = detail(name, flowType);
  }

  @Override
  public String detail() {
    return clientDetail;
  }

  private static String detail(String name, FlowType flowType) {
    return "Ya existe una categoría de %s con el nombre '%s'"
      .formatted(flowType == FlowType.EXPENSE ? "gasto" : "ingreso", name);
  }
}
