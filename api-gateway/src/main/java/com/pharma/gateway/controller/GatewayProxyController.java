package com.pharma.gateway.controller;

import com.pharma.gateway.config.GatewayRoutesProperties;
import com.pharma.gateway.security.GatewayRbacGuard;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StreamUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@RestController
@EnableConfigurationProperties(GatewayRoutesProperties.class)
public class GatewayProxyController {

    private static final String CORRELATION_HEADER = "X-Correlation-Id";

    private final GatewayRoutesProperties routes;
    private final GatewayRbacGuard rbacGuard;
    private final RestClient restClient;
    private final int serverPort;

    public GatewayProxyController(
            GatewayRoutesProperties routes,
            RestClient.Builder restClientBuilder,
            @Value("${server.port:8085}") int serverPort) {
        this(routes, new GatewayRbacGuard(), restClientBuilder, serverPort);
    }

    @Autowired
    public GatewayProxyController(
            GatewayRoutesProperties routes,
            GatewayRbacGuard rbacGuard,
            RestClient.Builder restClientBuilder,
            @Value("${server.port:8085}") int serverPort) {
        this.routes = routes;
        this.rbacGuard = rbacGuard;
        this.restClient = restClientBuilder.build();
        this.serverPort = serverPort;
    }

    @GetMapping("/gateway/health")
    public Map<String, Object> health() {
        return Map.of(
                "gateway", "UP",
                "port", serverPort,
                "routes", Map.of(
                        "catalog", routes.catalogUrl(),
                        "inventory", routes.inventoryUrl(),
                        "order", routes.orderUrl(),
                        "shipmentAudit", routes.shipmentUrl()
                )
        );
    }

    @RequestMapping("/api/**")
    public ResponseEntity<byte[]> proxy(HttpServletRequest request) throws IOException {
        String path = request.getRequestURI();
        String targetBaseUrl = resolveTargetBaseUrl(path);
        if (targetBaseUrl == null) {
            String msg = "{\"error\":\"No route configured for path: " + path + "\"}";
            return ResponseEntity.status(404)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(msg.getBytes());
        }

        String correlationId = request.getHeader(CORRELATION_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        String role;
        try {
            role = rbacGuard.normalizeRole(request.getHeader(GatewayRbacGuard.ROLE_HEADER));
        } catch (IllegalArgumentException ex) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set(CORRELATION_HEADER, correlationId);
            String err = "{\"error\":\"" + ex.getMessage().replace("\"", "'") + "\"}";
            return ResponseEntity.status(400).headers(headers).body(err.getBytes());
        }

        if (!rbacGuard.isAllowed(role, method, path)) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set(CORRELATION_HEADER, correlationId);
            String forbidden = "{\"error\":\"Forbidden: role " + role + " cannot perform " + method + " on " + path + "\"}";
            return ResponseEntity.status(403).headers(headers).body(forbidden.getBytes());
        }

        String query = request.getQueryString();
        URI targetUri = URI.create(targetBaseUrl + path + (query != null && !query.isBlank() ? "?" + query : ""));
        byte[] body = StreamUtils.copyToByteArray(request.getInputStream());

        RestClient.RequestBodySpec spec = restClient.method(method)
                .uri(targetUri)
                .header(CORRELATION_HEADER, correlationId)
                .header(GatewayRbacGuard.ROLE_HEADER, role);

        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames != null && headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            String lower = name.toLowerCase(Locale.ROOT);
            if (!lower.equals("host")
                    && !lower.equals("content-length")
                    && !lower.equals("x-correlation-id")
                    && !lower.equals("x-user-role")) {
                spec.header(name, request.getHeader(name));
            }
        }

        if (body.length > 0) {
            spec.body(body);
        }

        try {
            ResponseEntity<byte[]> upstream = spec.retrieve().toEntity(byte[].class);
            HttpHeaders responseHeaders = new HttpHeaders();
            if (upstream.getHeaders().getContentType() != null) {
                responseHeaders.setContentType(upstream.getHeaders().getContentType());
            }
            responseHeaders.set(CORRELATION_HEADER, correlationId);
            return ResponseEntity.status(upstream.getStatusCode())
                    .headers(responseHeaders)
                    .body(upstream.getBody());
        } catch (RestClientResponseException ex) {
            HttpHeaders responseHeaders = new HttpHeaders();
            if (ex.getResponseHeaders() != null && ex.getResponseHeaders().getContentType() != null) {
                responseHeaders.setContentType(ex.getResponseHeaders().getContentType());
            }
            responseHeaders.set(CORRELATION_HEADER, correlationId);
            return ResponseEntity.status(ex.getStatusCode())
                    .headers(responseHeaders)
                    .body(ex.getResponseBodyAsByteArray());
        }
    }

    private String resolveTargetBaseUrl(String path) {
        if (path.startsWith("/api/medicines")) {
            return routes.catalogUrl();
        }
        if (path.startsWith("/api/batches")
                || path.startsWith("/api/reservations")
                || path.startsWith("/api/inventory")) {
            return routes.inventoryUrl();
        }
        if (path.startsWith("/api/orders")
                || path.startsWith("/api/pharmacies")) {
            return routes.orderUrl();
        }
        if (path.startsWith("/api/shipments")
                || path.startsWith("/api/audits")) {
            return routes.shipmentUrl();
        }
        return null;
    }
}