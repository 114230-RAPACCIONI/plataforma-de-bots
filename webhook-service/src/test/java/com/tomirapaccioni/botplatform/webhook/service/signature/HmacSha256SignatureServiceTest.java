package com.tomirapaccioni.botplatform.webhook.service.signature;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("HmacSha256SignatureService")
class HmacSha256SignatureServiceTest {

    private HmacSha256SignatureService service;

    @BeforeEach
    void setUp() {
        service = new HmacSha256SignatureService();
    }

    @Test
    @DisplayName("sign - payload and secret returns sha256= prefix")
    void sign_validInput_returnsSha256Prefix() {
        String result = service.sign("{\"event\":\"test\"}", "my-secret");
        assertThat(result).startsWith("sha256=");
        assertThat(result).hasSize(71); // sha256= + 64 hex chars
    }

    @Test
    @DisplayName("sign - secret null returns empty")
    void sign_secretNull_returnsEmpty() {
        assertThat(service.sign("payload", null)).isEmpty();
    }

    @Test
    @DisplayName("sign - secret blank returns empty")
    void sign_secretBlank_returnsEmpty() {
        assertThat(service.sign("payload", "   ")).isEmpty();
    }

    @Test
    @DisplayName("sign - same input produces same output")
    void sign_deterministic() {
        String r1 = service.sign("data", "key");
        String r2 = service.sign("data", "key");
        assertThat(r1).isEqualTo(r2);
    }
}
