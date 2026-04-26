package com.secretcenter.dto;

import java.time.Instant;

public record CreateSecretResponse(
        String name,
        String token,
        boolean enabled,
        Instant createdAt
) {
}
