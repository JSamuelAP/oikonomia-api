package dev.jsamuelap.oikonomiaapi.shared.logging;

import java.util.UUID;

import org.slf4j.MDC;

/**
 * El {@code user.id} de los logs va siempre por el MDC, nunca con
 * {@code addKeyValue}: el formato ECS falla si ambos traen la misma clave y la
 * línea se pierde.
 */
public final class UserIdMdc {
  public static final String KEY = "user.id";

  private UserIdMdc() {}

  /**
   * Ejecuta {@code log} con {@code userId} (o sin ninguno si es nulo) y restaura
   * el anterior.
   */
  public static void with(UUID userId, Runnable log) {
    String previous = MDC.get(KEY);
    set(userId == null ? null : userId.toString());
    try {
      log.run();
    } finally {
      set(previous);
    }
  }

  private static void set(String userId) {
    if (userId == null) {
      MDC.remove(KEY);
    } else {
      MDC.put(KEY, userId);
    }
  }
}
