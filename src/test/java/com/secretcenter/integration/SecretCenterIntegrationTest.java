package com.secretcenter.integration;

import com.secretcenter.dto.CreateSecretRequest;
import com.secretcenter.dto.CreateSecretResponse;
import com.secretcenter.dto.ErrorResponse;
import com.secretcenter.dto.ResolveCredentialRequest;
import com.secretcenter.dto.ResolveCredentialResponse;
import com.secretcenter.dto.SecretListPageResponse;
import com.secretcenter.dto.SecretMetadataResponse;
import com.secretcenter.entity.SecretCredential;
import com.secretcenter.repository.SecretCredentialRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class SecretCenterIntegrationTest {

    private static final String MASTER_KEY = Base64.getEncoder()
            .encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("secret_center")
            .withUsername("secret")
            .withPassword("secret");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("app.crypto.master-key", () -> MASTER_KEY);
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private SecretCredentialRepository secretCredentialRepository;

    @BeforeEach
    void setUp() {
        secretCredentialRepository.deleteAll();
    }

    @Test
    void shouldCreateResolveAndFetchMetadata() {
        ResponseEntity<CreateSecretResponse> createResponse = restTemplate.postForEntity(
                "/api/v1/secrets",
                new CreateSecretRequest("demo-app", "ak-demo", "sk-demo", "demo credential"),
                CreateSecretResponse.class
        );

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(createResponse.getBody()).isNotNull();
        assertThat(createResponse.getBody().token()).startsWith("sc_");

        SecretCredential stored = secretCredentialRepository.findByName("demo-app").orElseThrow();
        assertThat(stored.getTokenHash()).doesNotContain(createResponse.getBody().token());
        assertThat(stored.getAccessKeyCiphertext()).isNotEqualTo("ak-demo");
        assertThat(stored.getSecretKeyCiphertext()).isNotEqualTo("sk-demo");

        ResponseEntity<SecretMetadataResponse> metadataResponse = restTemplate.getForEntity(
                "/api/v1/secrets/demo-app",
                SecretMetadataResponse.class
        );

        assertThat(metadataResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metadataResponse.getBody()).isNotNull();
        assertThat(metadataResponse.getBody().name()).isEqualTo("demo-app");
        assertThat(metadataResponse.getBody().description()).isEqualTo("demo credential");

        ResponseEntity<ResolveCredentialResponse> resolveResponse = restTemplate.postForEntity(
                "/api/v1/credentials/resolve",
                new ResolveCredentialRequest("demo-app", createResponse.getBody().token()),
                ResolveCredentialResponse.class
        );

        assertThat(resolveResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resolveResponse.getBody()).isNotNull();
        assertThat(resolveResponse.getBody().accessKey()).isEqualTo("ak-demo");
        assertThat(resolveResponse.getBody().secretKey()).isEqualTo("sk-demo");
    }

    @Test
    void shouldRejectDuplicateNames() {
        CreateSecretRequest request = new CreateSecretRequest("demo-app", "ak-demo", "sk-demo", null);
        restTemplate.postForEntity("/api/v1/secrets", request, CreateSecretResponse.class);

        ResponseEntity<ErrorResponse> duplicateResponse = restTemplate.postForEntity(
                "/api/v1/secrets",
                request,
                ErrorResponse.class
        );

        assertThat(duplicateResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicateResponse.getBody()).isNotNull();
        assertThat(duplicateResponse.getBody().code()).isEqualTo("SECRET_ALREADY_EXISTS");
    }

    @Test
    void shouldReturnGenericFailureForWrongToken() {
        ResponseEntity<CreateSecretResponse> createResponse = restTemplate.postForEntity(
                "/api/v1/secrets",
                new CreateSecretRequest("demo-app", "ak-demo", "sk-demo", null),
                CreateSecretResponse.class
        );

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<ErrorResponse> resolveResponse = restTemplate.postForEntity(
                "/api/v1/credentials/resolve",
                new ResolveCredentialRequest("demo-app", "sc_invalid_token"),
                ErrorResponse.class
        );

        assertThat(resolveResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(resolveResponse.getBody()).isNotNull();
        assertThat(resolveResponse.getBody().code()).isEqualTo("CREDENTIAL_RESOLUTION_FAILED");
        assertThat(resolveResponse.getBody().message()).isEqualTo("Invalid secret name or token");
    }

    @Test
    void shouldListSecretsWithPagination() throws Exception {
        restTemplate.postForEntity(
                "/api/v1/secrets",
                new CreateSecretRequest("alpha-app", "ak-alpha", "sk-alpha", null),
                CreateSecretResponse.class
        );
        Thread.sleep(5L);
        restTemplate.postForEntity(
                "/api/v1/secrets",
                new CreateSecretRequest("beta-app", "ak-beta", "sk-beta", null),
                CreateSecretResponse.class
        );

        ResponseEntity<SecretListPageResponse> response = restTemplate.getForEntity(
                "/api/v1/secrets?page=0&size=20",
                SecretListPageResponse.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().page()).isEqualTo(0);
        assertThat(response.getBody().size()).isEqualTo(20);
        assertThat(response.getBody().totalElements()).isEqualTo(2);
        assertThat(response.getBody().totalPages()).isEqualTo(1);
        assertThat(response.getBody().items()).hasSize(2);
        assertThat(response.getBody().items().get(0).tokenName()).isEqualTo("beta-app");
        assertThat(response.getBody().items().get(1).tokenName()).isEqualTo("alpha-app");
    }

    @Test
    void shouldRejectInvalidPaginationParameters() {
        ResponseEntity<ErrorResponse> response = restTemplate.getForEntity(
                "/api/v1/secrets?page=-1&size=0",
                ErrorResponse.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_ERROR");
    }
}
