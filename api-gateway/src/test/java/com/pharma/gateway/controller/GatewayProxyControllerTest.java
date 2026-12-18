package com.pharma.gateway.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.pharma.gateway.config.GatewayRoutesProperties;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class GatewayProxyControllerTest {

    @Test
    void reportsConfiguredServerPortInHealth() {
        GatewayRoutesProperties props = new GatewayRoutesProperties(
                "http://localhost:8081",
                "http://localhost:8082",
                "http://localhost:8083",
                "http://localhost:8084"
        );
        GatewayProxyController controller = new GatewayProxyController(props, RestClient.builder(), 8085);

        Map<String, Object> health = controller.health();
        assertEquals("UP", health.get("gateway"));
        assertEquals(8085, health.get("port"));
    }
}