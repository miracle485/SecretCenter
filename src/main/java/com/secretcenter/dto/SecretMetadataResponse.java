package com.secretcenter.dto;

import java.time.Instant;

public record SecretMetadataResponse(
        String name,
        String description,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
}
