package dev.jsamuelap.oikonomiaapi.user.domain.port.in;

import java.util.UUID;

public record AuthenticationResult(UUID userId, String accessToken, String refreshToken) {
}
