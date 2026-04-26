package com.secretcenter.cache;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public record ResolveCredentialsCacheKey(
        String name,
        String tokenFingerprint
) {

    public static ResolveCredentialsCacheKey from(String name, String token) {
        return new ResolveCredentialsCacheKey(name, fingerprint(token));
    }

    private static String fingerprint(String token) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            byte[] digest = messageDigest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
