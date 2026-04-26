CREATE TABLE secret_credential (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512) NULL,
    token_hash VARCHAR(100) NOT NULL,
    ak_ciphertext VARCHAR(2048) NOT NULL,
    sk_ciphertext VARCHAR(2048) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT pk_secret_credential PRIMARY KEY (id),
    CONSTRAINT uk_secret_credential_name UNIQUE (name)
);

CREATE INDEX idx_secret_credential_enabled ON secret_credential (enabled);
