package com.secretcenter.dto;

import java.time.Instant;

public record SecretListItemResponse(
        String tokenName,
        Instant createdAt
) {
}
