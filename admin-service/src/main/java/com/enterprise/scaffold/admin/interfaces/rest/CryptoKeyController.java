package com.enterprise.scaffold.admin.interfaces.rest;

import com.enterprise.scaffold.common.api.ApiResponse;
import com.enterprise.scaffold.common.crypto.CryptoProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/crypto")
public class CryptoKeyController {
    private final CryptoProperties cryptoProperties;

    public CryptoKeyController(CryptoProperties cryptoProperties) {
        this.cryptoProperties = cryptoProperties;
    }

    @GetMapping("/public-key")
    public ApiResponse<Map<String, String>> publicKey() {
        return ApiResponse.ok(Collections.singletonMap("publicKey", cryptoProperties.getRsaPublicKeyPem()));
    }
}
