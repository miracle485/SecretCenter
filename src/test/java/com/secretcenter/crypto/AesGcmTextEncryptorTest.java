package com.secretcenter.crypto;

import com.secretcenter.config.CryptoProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmTextEncryptorTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(CryptoTestConfiguration.class);

    @Test
    void shouldEncryptAndDecryptText() {
        AesGcmTextEncryptor encryptor = new AesGcmTextEncryptor(cryptoProperties());

        String encrypted = encryptor.encrypt("plain-value");

        assertThat(encrypted).isNotEqualTo("plain-value");
        assertThat(encryptor.decrypt(encrypted)).isEqualTo("plain-value");
    }

    @Test
    void shouldFailWhenMasterKeyIsWrongLength() {
        CryptoProperties properties = new CryptoProperties();
        properties.setMasterKey(Base64.getEncoder().encodeToString("too-short".getBytes()));

        assertThatThrownBy(() -> new AesGcmTextEncryptor(properties))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldCreateEncryptorWithApplicationDefaultMasterKey() {
        contextRunner.run(context -> assertThat(context)
                .hasNotFailed()
                .hasSingleBean(AesGcmTextEncryptor.class));
    }

    private CryptoProperties cryptoProperties() {
        CryptoProperties properties = new CryptoProperties();
        properties.setMasterKey(Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes()));
        return properties;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(CryptoProperties.class)
    @Import(AesGcmTextEncryptor.class)
    static class CryptoTestConfiguration {
    }
}
