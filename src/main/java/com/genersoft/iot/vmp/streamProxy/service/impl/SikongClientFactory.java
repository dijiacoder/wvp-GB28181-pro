package com.genersoft.iot.vmp.streamProxy.service.impl;

import com.genersoft.iot.vmp.utils.SikongApiUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
class SikongClientFactory {
    @Value("${fh2-gateway.url:}") private String gatewayUrl;
    @Value("${fh2-gateway.organization-key:}") private String gatewayOrganizationKey;
    @Value("${sikong.base-url:}") private String baseUrl;
    @Value("${sikong.username:}") private String username;
    @Value("${sikong.password:}") private String password;
    @Value("${sikong.organization-key:}") private String organizationKey;

    SikongApiUtils create() throws IOException {
        if (!baseUrl.trim().isEmpty()) {
            return new SikongApiUtils(baseUrl, username, password, organizationKey);
        }
        return new SikongApiUtils(gatewayUrl, gatewayOrganizationKey);
    }
}
