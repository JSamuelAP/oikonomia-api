package dev.jsamuelap.oikonomiaapi.category.domain.port.in;

import java.util.UUID;

public record UpdateCategoryCommand(UUID id, UUID userId, String name) {
}
