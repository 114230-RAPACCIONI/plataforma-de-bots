package com.tomirapaccioni.botplatform.webhook.service.signature;

public interface SignatureService {
    String sign(String payload, String secret);
}

