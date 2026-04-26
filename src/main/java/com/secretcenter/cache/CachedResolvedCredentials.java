package com.secretcenter.cache;

import com.secretcenter.dto.ResolveCredentialResponse;

public record CachedResolvedCredentials(
        String accessKey,
        String secretKey
) {

    public ResolveCredentialResponse toResponse() {
        return new ResolveCredentialResponse(accessKey, secretKey);
    }
}
