package com.secretcenter.dto;

public record ResolveCredentialResponse(
        String accessKey,
        String secretKey
) {
}
