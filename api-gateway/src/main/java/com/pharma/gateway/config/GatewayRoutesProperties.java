package com.pharma.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "services")
public record GatewayRoutesProperties(
        String catalogUrl,
        String inventoryUrl,
        String orderUrl,
        String shipmentUrl
) {
}