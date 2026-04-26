package com.secretcenter.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.secretcenter.cache.CachedResolvedCredentials;
import com.secretcenter.cache.ResolveCredentialsCacheKey;
import com.secretcenter.crypto.AesGcmTextEncryptor;
import com.secretcenter.crypto.TokenGenerator;
import com.secretcenter.dto.CreateSecretRequest;
import com.secretcenter.dto.CreateSecretResponse;
import com.secretcenter.dto.ResolveCredentialRequest;
import com.secretcenter.dto.ResolveCredentialResponse;
import com.secretcenter.dto.SecretListItemResponse;
import com.secretcenter.dto.SecretListPageResponse;
import com.secretcenter.dto.SecretMetadataResponse;
import com.secretcenter.entity.SecretCredential;
import com.secretcenter.exception.DuplicateSecretException;
import com.secretcenter.exception.SecretNotFoundException;
import com.secretcenter.exception.SecretResolutionException;
import com.secretcenter.repository.SecretCredentialRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecretService {

    private final SecretCredentialRepository secretCredentialRepository;
    private final TokenGenerator tokenGenerator;
    private final AesGcmTextEncryptor textEncryptor;
    private final PasswordEncoder passwordEncoder;
    private final Cache<ResolveCredentialsCacheKey, CachedResolvedCredentials> resolvedCredentialsCache;

    public SecretService(SecretCredentialRepository secretCredentialRepository,
                         TokenGenerator tokenGenerator,
                         AesGcmTextEncryptor textEncryptor,
                         PasswordEncoder passwordEncoder,
                         @Qualifier("resolvedCredentialsCache")
                         Cache<ResolveCredentialsCacheKey, CachedResolvedCredentials> resolvedCredentialsCache) {
        this.secretCredentialRepository = secretCredentialRepository;
        this.tokenGenerator = tokenGenerator;
        this.textEncryptor = textEncryptor;
        this.passwordEncoder = passwordEncoder;
        this.resolvedCredentialsCache = resolvedCredentialsCache;
    }

    @Transactional
    public CreateSecretResponse createSecret(CreateSecretRequest request) {
        if (secretCredentialRepository.existsByName(request.name())) {
            throw new DuplicateSecretException(request.name());
        }

        String token = tokenGenerator.generate();
        SecretCredential secretCredential = new SecretCredential();
        secretCredential.setName(request.name());
        secretCredential.setDescription(normalizeDescription(request.description()));
        secretCredential.setTokenHash(passwordEncoder.encode(token));
        secretCredential.setAccessKeyCiphertext(textEncryptor.encrypt(request.accessKey()));
        secretCredential.setSecretKeyCiphertext(textEncryptor.encrypt(request.secretKey()));
        secretCredential.setEnabled(true);

        try {
            SecretCredential saved = secretCredentialRepository.save(secretCredential);
            return new CreateSecretResponse(saved.getName(), token, saved.isEnabled(), saved.getCreatedAt());
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateSecretException(request.name());
        }
    }

    @Transactional(readOnly = true)
    public SecretMetadataResponse getSecretMetadata(String name) {
        SecretCredential secretCredential = secretCredentialRepository.findByName(name)
                .orElseThrow(() -> new SecretNotFoundException(name));
        return new SecretMetadataResponse(
                secretCredential.getName(),
                secretCredential.getDescription(),
                secretCredential.isEnabled(),
                secretCredential.getCreatedAt(),
                secretCredential.getUpdatedAt()
        );
    }

    @Transactional(readOnly = true)
    public SecretListPageResponse listSecrets(int page, int size) {
        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );
        Page<SecretCredential> secretPage = secretCredentialRepository.findAll(pageable);
        return new SecretListPageResponse(
                secretPage.getContent().stream()
                        .map(secretCredential -> new SecretListItemResponse(
                                secretCredential.getName(),
                                secretCredential.getCreatedAt()
                        ))
                        .toList(),
                secretPage.getNumber(),
                secretPage.getSize(),
                secretPage.getTotalElements(),
                secretPage.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public ResolveCredentialResponse resolveCredentials(ResolveCredentialRequest request) {
        ResolveCredentialsCacheKey cacheKey = ResolveCredentialsCacheKey.from(request.name(), request.token());
        CachedResolvedCredentials cachedCredentials = resolvedCredentialsCache.getIfPresent(cacheKey);
        if (cachedCredentials != null) {
            return cachedCredentials.toResponse();
        }

        SecretCredential secretCredential = secretCredentialRepository.findByName(request.name())
                .filter(SecretCredential::isEnabled)
                .orElseThrow(SecretResolutionException::new);

        if (!passwordEncoder.matches(request.token(), secretCredential.getTokenHash())) {
            throw new SecretResolutionException();
        }

        CachedResolvedCredentials resolvedCredentials = new CachedResolvedCredentials(
                textEncryptor.decrypt(secretCredential.getAccessKeyCiphertext()),
                textEncryptor.decrypt(secretCredential.getSecretKeyCiphertext())
        );
        resolvedCredentialsCache.put(cacheKey, resolvedCredentials);
        return resolvedCredentials.toResponse();
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}
