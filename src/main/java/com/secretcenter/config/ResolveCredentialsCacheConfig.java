package com.secretcenter.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.secretcenter.cache.CachedResolvedCredentials;
import com.secretcenter.cache.ResolveCredentialsCacheKey;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ResolveCredentialsCacheConfig {

    @Bean("resolvedCredentialsCache")
    public Cache<ResolveCredentialsCacheKey, CachedResolvedCredentials> resolvedCredentialsCache(
            ResolveCredentialsCacheProperties properties) {
        return Caffeine.newBuilder()
                .expireAfterWrite(properties.getTtl())
                .maximumSize(properties.getMaximumSize())
                .build();
    }
}
