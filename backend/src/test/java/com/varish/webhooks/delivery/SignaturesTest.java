package com.varish.webhooks.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SignaturesTest {

    @Test
    void matchesAnIndependentlyComputedHmac() {
        // echo -n 'evt_1.1700000000.{"a":1}' | openssl dgst -sha256 -hmac 'whsec_test'
        String signature = Signatures.sign("whsec_test", "evt_1", 1700000000L, "{\"a\":1}");
        assertThat(signature).isEqualTo("v1=8b7abda022d1032b001d413b787d1d9c6dfbadba36ee2a7a91333569f777b61c");
    }

    @Test
    void rejectsATamperedBody() {
        String signature = Signatures.sign("whsec_test", "evt_1", 1700000000L, "{\"a\":1}");
        assertThat(Signatures.verify("whsec_test", "evt_1", 1700000000L, "{\"a\":1}", signature)).isTrue();
        assertThat(Signatures.verify("whsec_test", "evt_1", 1700000000L, "{\"a\":2}", signature)).isFalse();
        assertThat(Signatures.verify("other", "evt_1", 1700000000L, "{\"a\":1}", signature)).isFalse();
    }
}
