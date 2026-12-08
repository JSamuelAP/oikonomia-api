package dev.jsamuelap.oikonomiaapi.category.infrastructure.in.rest;

import static dev.jsamuelap.oikonomiaapi.shared.util.StringSanitizer.trimOrNull;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Category update request")
public record UpdateCategoryRequest(
  // spotless:off
  @NotBlank(message = "El nombre es requerido")
  @Size(min = 2, max = 50, message = "El nombre debe tener entre {min} y {max} caracteres de longitud")
  @Schema(description = "Category name", example = "Groceries")
  String name
  // spotless:on
) {
  public UpdateCategoryRequest {
    name = trimOrNull(name);
  }
}
