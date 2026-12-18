package com.pharma.appgateway.controller;

import com.pharma.appgateway.auth.SessionTokenService;
import com.pharma.appgateway.auth.SessionTokenService.VerifiedSession;
import com.pharma.appgateway.feature.ControlTowerFeatureClient;
import com.pharma.appgateway.registry.OrgRegistryService;
import com.pharma.appgateway.registry.OrgRegistryService.AuthAccount;
import com.pharma.appgateway.registry.OrgRegistryService.PharmacyRecord;
import com.pharma.appgateway.registry.OrgRegistryService.RegisterPharmacyRequest;
import com.pharma.appgateway.registry.OrgRegistryService.RegisterWarehouseRequest;
import com.pharma.appgateway.registry.OrgRegistryService.WarehouseRecord;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

@RestController
public class AuthAndProxyController {

    public record LoginRequest(String username, String email, String password) { public String effectiveUsername() { return (username != null && !username.isBlank()) ? username.trim() : (email != null ? email.trim() : null); } }

    private final SessionTokenService tokenService;
    private final OrgRegistryService registryService;
    private final ControlTowerFeatureClient featureClient;
    private final RestClient restClient;
    private final String catalogUrl;
    private final String inventoryUrl;
    private final String orderUrl;
    private final String shipmentUrl;

    public AuthAndProxyController(
            SessionTokenService tokenService,
            OrgRegistryService registryService,
            ControlTowerFeatureClient featureClient,
            @Value("${app.services.catalog-url:http://localhost:8081}") String catalogUrl,
            @Value("${app.services.inventory-url:http://localhost:8082}") String inventoryUrl,
            @Value("${app.services.order-url:http://localhost:8083}") String orderUrl,
            @Value("${app.services.shipment-url:http://localhost:8084}") String shipmentUrl
    ) {
        this.tokenService = tokenService;
        this.registryService = registryService;
        this.featureClient = featureClient;
        this.restClient = RestClient.create();
        this.catalogUrl = catalogUrl;
        this.inventoryUrl = inventoryUrl;
        this.orderUrl = orderUrl;
        this.shipmentUrl = shipmentUrl;
    }

    @GetMapping("/app-gateway/health")
    public Map<String, Object> health() {
        return Map.of(
                "gateway", "app-gateway",
                "port", 8087,
                "status", "UP",
                "adminConsoleExposed", false,
                "activeFlags", featureClient.getActiveFlags(),
                "supportedRoles", List.of("PHARMACY_BUYER", "WAREHOUSE_OPS")
        );
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        AuthAccount user = tokenService.authenticate(req.effectiveUsername(), req.password());
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid username or password"));
        }
        if (!"ACTIVE".equalsIgnoreCase(user.status())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Account is " + user.status() + ". Contact Control Tower (:8085) to activate."));
        }
        String token = tokenService.issueToken(user);
        return ResponseEntity.ok(Map.of(
                "token", token,
                "features", featureClient.getActiveFlags(),
                "user", Map.of(
                        "username", user.username(),
                        "displayName", user.displayName(),
                        "role", user.role(),
                        "scopeId", user.scopeId(),
                        "scopeLabel", user.scopeLabel()
                )
        ));
    }

    @PostMapping("/auth/register/pharmacy")
    public ResponseEntity<?> registerPharmacy(@RequestBody RegisterPharmacyRequest req) {
        try {
            PharmacyRecord rec = registryService.registerPharmacy(req);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "id", rec.id,
                    "legalName", rec.legalName,
                    "branchCode", rec.branchCode,
                    "status", rec.status,
                    "message", "Pharmacy registered as PENDING_APPROVAL. Control Tower admin can activate it in :8085."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/auth/register/warehouse")
    public ResponseEntity<?> registerWarehouse(@RequestBody RegisterWarehouseRequest req) {
        try {
            WarehouseRecord rec = registryService.registerWarehouse(req);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "id", rec.id,
                    "hubName", rec.hubName,
                    "warehouseCode", rec.warehouseCode,
                    "status", rec.status,
                    "message", "Warehouse registered as PENDING_APPROVAL. Control Tower admin can activate it in :8085."
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", ex.getMessage()));
        }
    }

    @GetMapping("/auth/me")
    public ResponseEntity<?> me(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Session expired, invalid token, or entity disabled"));
        }
        return ResponseEntity.ok(Map.of(
                "username", session.username(),
                "displayName", session.displayName(),
                "role", session.role(),
                "scopeId", session.scopeId(),
                "scopeLabel", session.scopeLabel(),
                "expiresAt", session.expiresAt().toString(),
                "features", featureClient.getActiveFlags()
        ));
    }

    @GetMapping("/api/features/active")
    public ResponseEntity<?> activeFeatures(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth
    ) {
        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        return ResponseEntity.ok(featureClient.getActiveFlags());
    }

    private ResponseEntity<?> checkRolloutEnabled() {
        if (!featureClient.isEnabled("app_gateway_rollout", true)) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("error", "Operational App rollout is currently paused in Control Tower (:8085)"));
        }
        return null;
    }

    @RequestMapping("/api/pharmacies/**")
    public ResponseEntity<?> blockAdminPharmacies(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpMethod method
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        if ("PHARMACY_BUYER".equals(session.role()) && HttpMethod.GET.equals(method)) {
            return forward(session, orderUrl + "/api/pharmacies", HttpMethod.GET, null);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of("error", "Administrative pharmacy/KYC/credit operations are only available on Control Tower (:8085)"));
    }

    @RequestMapping("/api/medicines/**")
    public ResponseEntity<?> medicines(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpServletRequest request,
            @RequestBody(required = false) String body
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        if (!HttpMethod.GET.equals(method)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Catalog SKU creation and pricing updates are restricted to ADMIN on Control Tower (:8085)"));
        }
        String suffix = request.getRequestURI().substring("/api/medicines".length());
        String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
        return forward(session, catalogUrl + "/api/medicines" + suffix + query, method, body);
    }

    @RequestMapping("/api/orders/**")
    public ResponseEntity<?> orders(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpServletRequest request,
            @RequestBody(required = false) String body
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        if (!"PHARMACY_BUYER".equals(session.role())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Only PHARMACY_BUYER users can view or place purchase orders"));
        }
        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        String suffix = request.getRequestURI().substring("/api/orders".length());
        String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
        return forward(session, orderUrl + "/api/orders" + suffix + query, method, body);
    }

    @RequestMapping("/api/batches/**")
    public ResponseEntity<?> batches(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpServletRequest request,
            @RequestBody(required = false) String body
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        if (!"WAREHOUSE_OPS".equals(session.role())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "Only WAREHOUSE_OPS users can manage batch inventory or recall lots"));
        }
        String uri = request.getRequestURI();
        HttpMethod method = HttpMethod.valueOf(request.getMethod());
        if (uri.endsWith("/recall") && HttpMethod.POST.equals(method)
                && !featureClient.isEnabled("batch_recall_quarantine", true)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Batch Recall & FEFO Quarantine is disabled in Control Tower (:8085)"));
        }
        String suffix = uri.substring("/api/batches".length());
        String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
        return forward(session, inventoryUrl + "/api/batches" + suffix + query, method, body);
    }

    @GetMapping("/api/batches/{batchId}/recall")
    public ResponseEntity<?> blockGetRecall(@PathVariable String batchId) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    @GetMapping("/api/shipments/**")
    public ResponseEntity<?> shipments(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpServletRequest request
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        String suffix = request.getRequestURI().substring("/api/shipments".length());
        String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
        return forward(session, shipmentUrl + "/api/shipments" + suffix + query, HttpMethod.GET, null);
    }

    @GetMapping("/api/audits/**")
    public ResponseEntity<?> audits(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
            HttpServletRequest request
    ) {
        ResponseEntity<?> paused = checkRolloutEnabled();
        if (paused != null) return paused;

        VerifiedSession session = tokenService.verify(auth);
        if (session == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Authentication required"));
        }
        String suffix = request.getRequestURI().substring("/api/audits".length());
        String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
        return forward(session, shipmentUrl + "/api/audits" + suffix + query, HttpMethod.GET, null);
    }

    private ResponseEntity<String> forward(VerifiedSession session, String targetUrl, HttpMethod method, String body) {
        String corrId = UUID.randomUUID().toString();
        try {
            var spec = restClient.method(method)
                    .uri(targetUrl)
                    .header("X-User-Role", session.role())
                    .header("X-Actor-Id", session.username())
                    .header("X-Correlation-Id", corrId);

            if (body != null && !body.isBlank() && !HttpMethod.GET.equals(method)) {
                spec = spec.contentType(MediaType.APPLICATION_JSON).body(body);
            }

            ResponseEntity<String> upstream = spec.retrieve().toEntity(String.class);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Correlation-Id", corrId);
            return new ResponseEntity<>(upstream.getBody(), headers, upstream.getStatusCode());
        } catch (HttpStatusCodeException ex) {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("X-Correlation-Id", corrId);
            return new ResponseEntity<>(ex.getResponseBodyAsString(), headers, ex.getStatusCode());
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .header("X-Correlation-Id", corrId)
                    .body("{\"error\": \"Upstream service unreachable: " + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}