package com.secretcenter.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResolveCredentialRequest(
        @NotBlank
        @Size(max = 128)
        @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "name can only contain letters, digits, dot, underscore, and hyphen")
        String name,
        @NotBlank
        @Size(max = 256)
        String token
) {
}
