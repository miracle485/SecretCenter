package com.secretcenter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateSecretRequest(
        @NotBlank
        @Size(max = 128)
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "name can only contain letters, digits, dot, underscore, and hyphen")
        String name,
        @NotBlank
        @Size(max = 512)
        String accessKey,
        @NotBlank
        @Size(max = 1024)
        String secretKey,
        @Size(max = 512)
        String description
) {
}
