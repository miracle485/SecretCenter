package com.secretcenter.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.secretcenter.cache.CachedResolvedCredentials;
import com.secretcenter.cache.ResolveCredentialsCacheKey;
import com.secretcenter.config.CryptoProperties;
import com.secretcenter.crypto.AesGcmTextEncryptor;
import com.secretcenter.crypto.TokenGenerator;
import com.secretcenter.dto.CreateSecretRequest;
import com.secretcenter.dto.CreateSecretResponse;
import com.secretcenter.dto.ResolveCredentialRequest;
import com.secretcenter.dto.ResolveCredentialResponse;
import com.secretcenter.dto.SecretListPageResponse;
import com.secretcenter.entity.SecretCredential;
import com.secretcenter.exception.DuplicateSecretException;
import com.secretcenter.exception.SecretResolutionException;
import com.secretcenter.repository.SecretCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SecretServiceTest {

    @Mock
    private SecretCredentialRepository secretCredentialRepository;

    @Mock
    private TokenGenerator tokenGenerator;

    private SecretService secretService;
    private PasswordEncoder passwordEncoder;
    private AesGcmTextEncryptor textEncryptor;
    private Cache<ResolveCredentialsCacheKey, CachedResolvedCredentials> resolvedCredentialsCache;

    @BeforeEach
    void setUp() {
        CryptoProperties properties = new CryptoProperties();
        properties.setMasterKey(Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
        passwordEncoder = new BCryptPasswordEncoder();
        textEncryptor = new AesGcmTextEncryptor(properties);
        resolvedCredentialsCache = Caffeine.newBuilder().build();
        secretService = new SecretService(
                secretCredentialRepository,
                tokenGenerator,
                textEncryptor,
                passwordEncoder,
                resolvedCredentialsCache
        );
    }

    @Test
    void shouldCreateSecretAndEncryptStoredCredentials() {
        CreateSecretRequest request = new CreateSecretRequest("demo-app", "ak-demo", "sk-demo", "demo");
        when(secretCredentialRepository.existsByName("demo-app")).thenReturn(false);
        when(tokenGenerator.generate()).thenReturn("sc_test_token");
        when(secretCredentialRepository.save(any(SecretCredential.class))).thenAnswer(invocation -> {
            SecretCredential secretCredential = invocation.getArgument(0);
            secretCredential.setId(1L);
            secretCredential.setCreatedAt(Instant.parse("2026-04-04T05:00:00Z"));
            secretCredential.setUpdatedAt(Instant.parse("2026-04-04T05:00:00Z"));
            return secretCredential;
        });

        CreateSecretResponse response = secretService.createSecret(request);

        ArgumentCaptor<SecretCredential> captor = ArgumentCaptor.forClass(SecretCredential.class);
        verify(secretCredentialRepository).save(captor.capture());
        SecretCredential saved = captor.getValue();

        assertThat(response.token()).isEqualTo("sc_test_token");
        assertThat(saved.getName()).isEqualTo("demo-app");
        assertThat(saved.getTokenHash()).isNotEqualTo("sc_test_token");
        assertThat(passwordEncoder.matches("sc_test_token", saved.getTokenHash())).isTrue();
        assertThat(saved.getAccessKeyCiphertext()).isNotEqualTo("ak-demo");
        assertThat(saved.getSecretKeyCiphertext()).isNotEqualTo("sk-demo");
    }

    @Test
    void shouldRejectDuplicateSecretName() {
        when(secretCredentialRepository.existsByName("demo-app")).thenReturn(true);

        assertThatThrownBy(() -> secretService.createSecret(new CreateSecretRequest("demo-app", "ak", "sk", null)))
                .isInstanceOf(DuplicateSecretException.class);
    }

    @Test
    void shouldRejectResolutionWhenTokenDoesNotMatch() {
        SecretCredential secretCredential = new SecretCredential();
        secretCredential.setName("demo-app");
        secretCredential.setEnabled(true);
        secretCredential.setTokenHash(passwordEncoder.encode("sc_right_token"));
        secretCredential.setAccessKeyCiphertext("unused");
        secretCredential.setSecretKeyCiphertext("unused");

        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        assertThatThrownBy(() -> secretService.resolveCredentials(new ResolveCredentialRequest("demo-app", "sc_wrong_token")))
                .isInstanceOf(SecretResolutionException.class);
    }

    @Test
    void shouldResolveCredentialsWhenTokenMatches() {
        SecretCredential secretCredential = new SecretCredential();
        secretCredential.setName("demo-app");
        secretCredential.setEnabled(true);
        secretCredential.setTokenHash(passwordEncoder.encode("sc_right_token"));
        secretCredential.setAccessKeyCiphertext(textEncryptor.encrypt("ak-demo"));
        secretCredential.setSecretKeyCiphertext(textEncryptor.encrypt("sk-demo"));

        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        ResolveCredentialResponse response = secretService.resolveCredentials(new ResolveCredentialRequest("demo-app", "sc_right_token"));

        assertThat(response.accessKey()).isEqualTo("ak-demo");
        assertThat(response.secretKey()).isEqualTo("sk-demo");
    }

    @Test
    void shouldCacheResolvedCredentialsForSameNameAndToken() {
        SecretCredential secretCredential = encryptedSecret("demo-app", "sc_right_token", "ak-demo", "sk-demo", true);
        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        ResolveCredentialRequest request = new ResolveCredentialRequest("demo-app", "sc_right_token");

        ResolveCredentialResponse firstResponse = secretService.resolveCredentials(request);
        ResolveCredentialResponse secondResponse = secretService.resolveCredentials(request);

        assertThat(firstResponse.accessKey()).isEqualTo("ak-demo");
        assertThat(firstResponse.secretKey()).isEqualTo("sk-demo");
        assertThat(secondResponse).isEqualTo(firstResponse);
        verify(secretCredentialRepository, times(1)).findByName("demo-app");
    }

    @Test
    void shouldNotReuseCacheForDifferentTokenOfSameName() {
        SecretCredential secretCredential = encryptedSecret("demo-app", "sc_right_token", "ak-demo", "sk-demo", true);
        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        ResolveCredentialResponse response = secretService.resolveCredentials(
                new ResolveCredentialRequest("demo-app", "sc_right_token")
        );

        assertThat(response.accessKey()).isEqualTo("ak-demo");
        assertThatThrownBy(() -> secretService.resolveCredentials(new ResolveCredentialRequest("demo-app", "sc_other_token")))
                .isInstanceOf(SecretResolutionException.class);
        verify(secretCredentialRepository, times(2)).findByName("demo-app");
    }

    @Test
    void shouldNotCacheFailedResolutionForWrongToken() {
        SecretCredential secretCredential = encryptedSecret("demo-app", "sc_right_token", "ak-demo", "sk-demo", true);
        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        ResolveCredentialRequest request = new ResolveCredentialRequest("demo-app", "sc_wrong_token");

        assertThatThrownBy(() -> secretService.resolveCredentials(request))
                .isInstanceOf(SecretResolutionException.class);
        assertThatThrownBy(() -> secretService.resolveCredentials(request))
                .isInstanceOf(SecretResolutionException.class);
        verify(secretCredentialRepository, times(2)).findByName("demo-app");
    }

    @Test
    void shouldNotCacheFailedResolutionForMissingName() {
        when(secretCredentialRepository.findByName("missing-app")).thenReturn(Optional.empty());

        ResolveCredentialRequest request = new ResolveCredentialRequest("missing-app", "sc_missing_token");

        assertThatThrownBy(() -> secretService.resolveCredentials(request))
                .isInstanceOf(SecretResolutionException.class);
        assertThatThrownBy(() -> secretService.resolveCredentials(request))
                .isInstanceOf(SecretResolutionException.class);
        verify(secretCredentialRepository, times(2)).findByName("missing-app");
    }

    @Test
    void shouldReloadResolvedCredentialsAfterCacheEntryExpires() {
        AtomicLong tickerNanos = new AtomicLong();
        Cache<ResolveCredentialsCacheKey, CachedResolvedCredentials> expiringCache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMillis(50))
                .ticker(tickerNanos::get)
                .build();
        SecretService service = new SecretService(
                secretCredentialRepository,
                tokenGenerator,
                textEncryptor,
                passwordEncoder,
                expiringCache
        );

        SecretCredential secretCredential = encryptedSecret("demo-app", "sc_right_token", "ak-demo", "sk-demo", true);
        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        ResolveCredentialRequest request = new ResolveCredentialRequest("demo-app", "sc_right_token");
        ResolveCredentialResponse firstResponse = service.resolveCredentials(request);
        tickerNanos.addAndGet(Duration.ofMillis(60).toNanos());
        ResolveCredentialResponse secondResponse = service.resolveCredentials(request);

        assertThat(firstResponse).isEqualTo(secondResponse);
        verify(secretCredentialRepository, times(2)).findByName("demo-app");
    }

    @Test
    void shouldListSecretsWithPaginationAndDescendingCreatedAtSort() {
        SecretCredential newest = new SecretCredential();
        newest.setId(2L);
        newest.setName("beta-app");
        newest.setCreatedAt(Instant.parse("2026-04-04T06:00:00Z"));

        SecretCredential oldest = new SecretCredential();
        oldest.setId(1L);
        oldest.setName("alpha-app");
        oldest.setCreatedAt(Instant.parse("2026-04-04T05:00:00Z"));

        when(secretCredentialRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(newest, oldest)));

        SecretListPageResponse response = secretService.listSecrets(0, 20);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(secretCredentialRepository).findAll(pageableCaptor.capture());

        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("createdAt")).isNotNull();
        assertThat(pageableCaptor.getValue().getSort().getOrderFor("createdAt").getDirection().isDescending()).isTrue();
        assertThat(response.items()).hasSize(2);
        assertThat(response.totalPages()).isEqualTo(1);
        assertThat(response.items().get(0).tokenName()).isEqualTo("beta-app");
        assertThat(response.items().get(0).createdAt()).isEqualTo(Instant.parse("2026-04-04T06:00:00Z"));
        assertThat(response.items().get(1).tokenName()).isEqualTo("alpha-app");
    }

    @Test
    void shouldReturnEmptySecretListWhenNothingConfigured() {
        when(secretCredentialRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        SecretListPageResponse response = secretService.listSecrets(0, 20);

        assertThat(response.items()).isEmpty();
        assertThat(response.page()).isEqualTo(0);
        assertThat(response.size()).isEqualTo(20);
        assertThat(response.totalElements()).isZero();
        assertThat(response.totalPages()).isZero();
    }

    @Test
    void shouldNotCacheListOrMetadataQueries() {
        SecretCredential secretCredential = new SecretCredential();
        secretCredential.setName("demo-app");
        secretCredential.setDescription("demo credential");
        secretCredential.setEnabled(true);
        secretCredential.setCreatedAt(Instant.parse("2026-04-04T05:00:00Z"));
        secretCredential.setUpdatedAt(Instant.parse("2026-04-04T05:00:00Z"));

        when(secretCredentialRepository.findAll(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        when(secretCredentialRepository.findByName("demo-app")).thenReturn(Optional.of(secretCredential));

        secretService.listSecrets(0, 20);
        secretService.listSecrets(0, 20);
        secretService.getSecretMetadata("demo-app");
        secretService.getSecretMetadata("demo-app");

        verify(secretCredentialRepository, times(2)).findAll(any(Pageable.class));
        verify(secretCredentialRepository, times(2)).findByName("demo-app");
    }

    private SecretCredential encryptedSecret(String name,
                                            String token,
                                            String accessKey,
                                            String secretKey,
                                            boolean enabled) {
        SecretCredential secretCredential = new SecretCredential();
        secretCredential.setName(name);
        secretCredential.setEnabled(enabled);
        secretCredential.setTokenHash(passwordEncoder.encode(token));
        secretCredential.setAccessKeyCiphertext(textEncryptor.encrypt(accessKey));
        secretCredential.setSecretKeyCiphertext(textEncryptor.encrypt(secretKey));
        return secretCredential;
    }
}
