# SecretCenter

SecretCenter is a Spring Boot backend for registering secrets, generating one-time tokens, and resolving real `accessKey/secretKey` credentials by `name + token`.

## Requirements

- Java 17+
- Maven 3.8+
- MySQL 8+
- A Base64 encoded 256-bit master key

## Configuration

Set these environment variables before starting the service:

```bash
export DB_URL=jdbc:mysql://localhost:3306/secret_center?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
export DB_USERNAME=root
export DB_PASSWORD=secret
export APP_CRYPTO_MASTER_KEY=$(openssl rand -base64 32)
export APP_CACHE_RESOLVE_CREDENTIALS_TTL=5m
export APP_CACHE_RESOLVE_CREDENTIALS_MAXIMUM_SIZE=1000
```

## Run

```bash
mvn spring-boot:run
```

## API Documentation

- OpenAPI spec: `docs/openapi.yaml`
- Recommended for GPT-5.4 frontend generation: provide `docs/openapi.yaml` together with your UI requirements.

## API Examples

Create a secret:

```bash
curl -X POST http://localhost:8080/api/v1/secrets \
  -H 'Content-Type: application/json' \
  -d '{
    "name":"demo-app",
    "accessKey":"ak-demo",
    "secretKey":"sk-demo",
    "description":"Demo credential"
  }'
```

Resolve credentials:

```bash
curl -X POST http://localhost:8080/api/v1/credentials/resolve \
  -H 'Content-Type: application/json' \
  -d '{
    "name":"demo-app",
    "token":"sc_xxx"
  }'
```
