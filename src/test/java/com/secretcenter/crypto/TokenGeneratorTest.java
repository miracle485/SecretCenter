package com.secretcenter.crypto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenGeneratorTest {

    private final TokenGenerator tokenGenerator = new TokenGenerator();

    @Test
    void shouldGeneratePrefixedUniqueTokens() {
        String firstToken = tokenGenerator.generate();
        String secondToken = tokenGenerator.generate();

        assertThat(firstToken).startsWith("sc_");
        assertThat(secondToken).startsWith("sc_");
        assertThat(firstToken).isNotEqualTo(secondToken);
    }
}
