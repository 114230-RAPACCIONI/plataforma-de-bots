package com.tomirapaccioni.botplatform.payment.infrastructure.mercadopago;

import com.tomirapaccioni.botplatform.payment.PaymentServiceApplication;
import com.tomirapaccioni.botplatform.payment.application.dto.TransactionDTO;
import com.tomirapaccioni.botplatform.payment.config.MercadoPagoProperties;
import com.tomirapaccioni.botplatform.payment.domain.SubscriptionPlan;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest(classes = PaymentServiceApplication.class)
@ActiveProfiles("test")
@TestPropertySource(properties = "mercadopago.access-token=TEST_MP_TOKEN")
class MercadoPagoClientTest {

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private MercadoPagoClient client;

    @Autowired
    private MercadoPagoProperties properties;

    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        server = MockRestServiceServer.bindTo(restTemplate).build();
    }

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(properties, "accessToken", "TEST_MP_TOKEN");
    }

    @Test
    void isConfigured_tokenSet_returnsTrue() {
        assertThat(client.isConfigured()).isTrue();
    }

    @Test
    void isConfigured_tokenNull_returnsFalse() {
        ReflectionTestUtils.setField(properties, "accessToken", null);
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    void isConfigured_placeholderToken_returnsFalse() {
        ReflectionTestUtils.setField(properties, "accessToken", "YOUR_ACCESS_TOKEN_HERE");
        assertThat(client.isConfigured()).isFalse();
    }

    @Test
    void getPreapprovalExternalReference_configuredAndServerOk_returnsRef() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/preapproval/pre123")))
                .andRespond(withSuccess("{\"external_reference\":\"user_1_plan_STARTER\"}", MediaType.APPLICATION_JSON));

        String result = client.getPreapprovalExternalReference("pre123");

        assertThat(result).isEqualTo("user_1_plan_STARTER");
        server.verify();
    }

    @Test
    void getPreapprovalExternalReference_notConfigured_returnsNull() {
        ReflectionTestUtils.setField(properties, "accessToken", null);
        assertThat(client.getPreapprovalExternalReference("pre123")).isNull();
    }

    @Test
    void getPreapprovalExternalReference_nullId_returnsNull() {
        assertThat(client.getPreapprovalExternalReference(null)).isNull();
    }

    @Test
    void getPaymentStatus_configuredAndServerOk_returnsTransaction() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/payments/pay1")))
                .andRespond(withSuccess(
                        "{\"id\":\"pay1\",\"status\":\"approved\",\"transaction_amount\":29.0,\"currency_id\":\"ARS\",\"description\":\"Test\"}",
                        MediaType.APPLICATION_JSON));

        TransactionDTO result = client.getPaymentStatus("pay1");

        assertThat(result).isNotNull();
        assertThat(result.getTransactionId()).isEqualTo("pay1");
        assertThat(result.getStatus()).isEqualTo("COMPLETED");
        assertThat(result.getAmount()).isEqualTo(29.0);
        assertThat(result.getCurrency()).isEqualTo("ARS");
        server.verify();
    }

    @Test
    void getPaymentStatus_notConfigured_returnsNull() {
        ReflectionTestUtils.setField(properties, "accessToken", null);
        assertThat(client.getPaymentStatus("pay1")).isNull();
    }

    @Test
    void getPaymentStatus_nullId_returnsNull() {
        assertThat(client.getPaymentStatus(null)).isNull();
    }

    @Test
    void getPaymentMetadata_configuredAndServerOk_returnsMetadata() {
        server.expect(requestTo(org.hamcrest.Matchers.containsString("/v1/payments/pay1")))
                .andRespond(withSuccess(
                        "{\"id\":\"pay1\",\"metadata\":{\"user_id\":1,\"plan\":\"STARTER\"}}",
                        MediaType.APPLICATION_JSON));

        var result = client.getPaymentMetadata("pay1");

        assertThat(result).isNotNull();
        assertThat(result.get("user_id")).isEqualTo(1);
        assertThat(result.get("plan")).isEqualTo("STARTER");
        server.verify();
    }

    @Test
    void getPaymentMetadata_notConfigured_returnsNull() {
        ReflectionTestUtils.setField(properties, "accessToken", null);
        assertThat(client.getPaymentMetadata("pay1")).isNull();
    }

    @Test
    void createPreapproval_configuredAndServerOk_returnsInitPoint() {
        server.expect(requestTo("https://api.mercadopago.com/preapproval"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer TEST_MP_TOKEN"))
                .andRespond(withSuccess("{\"init_point\":\"https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=123\"}", MediaType.APPLICATION_JSON));

        String result = client.createPreapproval(1L, SubscriptionPlan.STARTER, "user@test.com", null);

        assertThat(result).isEqualTo("https://www.mercadopago.com.ar/checkout/v1/redirect?pref_id=123");
        server.verify();
    }

    @Test
    void createPreapproval_withBackUrl_usesCustomBackUrl() {
        server.expect(requestTo("https://api.mercadopago.com/preapproval"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"init_point\":\"https://mp.init/point\"}", MediaType.APPLICATION_JSON));

        String result = client.createPreapproval(2L, SubscriptionPlan.PROFESSIONAL, "a@b.com", "https://app.com/callback");

        assertThat(result).isEqualTo("https://mp.init/point");
        server.verify();
    }

    @Test
    void createPreapproval_planFree_throws() {
        assertThatThrownBy(() -> client.createPreapproval(1L, SubscriptionPlan.FREE, "a@b.com", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El plan FREE no requiere pago");
    }

    @Test
    void createPreapproval_notConfigured_throws() {
        ReflectionTestUtils.setField(properties, "accessToken", null);
        assertThatThrownBy(() -> client.createPreapproval(1L, SubscriptionPlan.STARTER, "a@b.com", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Mercado Pago no configurado");
    }
}
