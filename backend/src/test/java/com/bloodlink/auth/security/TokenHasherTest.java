package com.bloodlink.auth.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenHasherTest {

    @Test
    void sha256IsDeterministicAndHex() {
        String a = TokenHasher.sha256("hello");
        String b = TokenHasher.sha256("hello");
        assertThat(a).isEqualTo(b).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void differentInputsDiffer() {
        assertThat(TokenHasher.sha256("a")).isNotEqualTo(TokenHasher.sha256("b"));
    }

    @Test
    void newTokensAreUniqueAndHighEntropy() {
        String t1 = TokenHasher.newToken();
        String t2 = TokenHasher.newToken();
        assertThat(t1).isNotEqualTo(t2);
        assertThat(t1.length()).isGreaterThanOrEqualTo(40);   // 32 bytes base64url
        // raw token is never stored — only its hash is persisted
        assertThat(TokenHasher.sha256(t1)).isNotEqualTo(t1);
    }
}
