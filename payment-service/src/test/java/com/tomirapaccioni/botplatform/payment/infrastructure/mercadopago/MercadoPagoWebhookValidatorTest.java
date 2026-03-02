package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.tomirapaccioni.botplatform.payment.config.MercadoPagoProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MercadoPagoWebhookValidatorTest {

    @Mock
    private MercadoPagoProperties properties;

    @InjectMocks
    private MercadoPagoWebhookValidator validator;

    private static final String SECRET = "my-webhook-secret";
    private static final String DATA_ID = "12345";
    private static final String REQUEST_ID = "req-abc";

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(validator, "requireWebhookSecretInProduction", false);
    }

    @Test
    void validate_secretNotConfigured_returnsTrue() {
        when(properties.getWebhookSecret()).thenReturn(null);
        assertThat(validator.validate("any", "any", "any")).isTrue();
    }

    @Test
    void validate_secretPlaceholder_returnsTrue() {
        when(properties.getWebhookSecret()).thenReturn("YOUR_WEBHOOK_SECRET_HERE");
        assertThat(validator.validate("any", "any", "any")).isTrue();
    }

    @Test
    void validate_xSignatureNull_returnsFalse() {
        when(properties.getWebhookSecret()).thenReturn(SECRET);
        assertThat(validator.validate(null, REQUEST_ID, DATA_ID)).isFalse();
    }

    @Test
    void validate_validSignature_returnsTrue() throws Exception {
        when(properties.getWebhookSecret()).thenReturn(SECRET);
        String ts = "1709300000";
        String manifest = "id:" + DATA_ID.toLowerCase() + ";request-id:" + REQUEST_ID + ";ts:" + ts + ";";
        String hash = hmacSha256Hex(SECRET, manifest);
        String xSignature = "ts=" + ts + ",v1=" + hash;

        assertThat(validator.validate(xSignature, REQUEST_ID, DATA_ID)).isTrue();
    }

    @Test
    void validate_invalidHash_returnsFalse() {
        when(properties.getWebhookSecret()).thenReturn(SECRET);
        String xSignature = "ts=1709300000,v1=invalidhash";
        assertThat(validator.validate(xSignature, REQUEST_ID, DATA_ID)).isFalse();
    }

    @Test
    void validate_signatureWithoutTs_returnsFalse() {
        when(properties.getWebhookSecret()).thenReturn(SECRET);
        String xSignature = "v1=somehash";
        assertThat(validator.validate(xSignature, REQUEST_ID, DATA_ID)).isFalse();
    }

    private static String hmacSha256Hex(String secret, String message) throws NoSuchAlgorithmException, InvalidKeyException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
    }
}
