package com.pharma.appgateway.auth;

import com.pharma.appgateway.registry.OrgRegistryService;
import com.pharma.appgateway.registry.OrgRegistryService.AuthAccount;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class SessionTokenService {

    public record VerifiedSession(
            String username,
            String displayName,
            String role,
            String scopeId,
            String scopeLabel,
            Instant expiresAt
    ) {}

    private final OrgRegistryService registryService;
    private final byte[] secretKey;

    public SessionTokenService(
            OrgRegistryService registryService,
            @Value("${app.gateway.token-secret:medvault-operational-gateway-secret-change-in-prod}") String secret
    ) {
        this.registryService = registryService;
        this.secretKey = secret.getBytes(StandardCharsets.UTF_8);
    }

    public AuthAccount authenticate(String username, String password) {
        if (username == null || password == null) {
            return null;
        }
        AuthAccount account = registryService.findAccount(username);
        if (account == null || !account.password().equals(password)) {
            return null;
        }
        return account;
    }

    public String issueToken(AuthAccount user) {
        long expEpochSec = Instant.now().plusSeconds(8 * 3600).getEpochSecond();
        String rawPayload = String.join("|",
                user.username(),
                b64(user.displayName()),
                user.role(),
                user.scopeId(),
                b64(user.scopeLabel()),
                String.valueOf(expEpochSec));
        String payloadB64 = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(rawPayload.getBytes(StandardCharsets.UTF_8));
        String sig = sign(payloadB64);
        return payloadB64 + "." + sig;
    }

    public VerifiedSession verify(String bearerOrToken) {
        if (bearerOrToken == null || bearerOrToken.isBlank()) {
            return null;
        }
        String token = bearerOrToken.startsWith("Bearer ")
                ? bearerOrToken.substring("Bearer ".length()).trim()
                : bearerOrToken.trim();
        String[] parts = token.split("\\.");
        if (parts.length != 2) {
            return null;
        }
        String expectedSig = sign(parts[0]);
        if (!MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
            String[] fields = decoded.split("\\|", -1);
            if (fields.length != 6) {
                return null;
            }
            String username = fields[0];
            String displayName = unb64(fields[1]);
            String role = fields[2];
            String scopeId = fields[3];
            String scopeLabel = unb64(fields[4]);
            long expEpochSec = Long.parseLong(fields[5]);
            Instant expiresAt = Instant.ofEpochSecond(expEpochSec);
            if (Instant.now().isAfter(expiresAt)) {
                return null;
            }
            if (!"PHARMACY_BUYER".equals(role) && !"WAREHOUSE_OPS".equals(role)) {
                return null;
            }
            if (!registryService.isEntityActive(role, scopeId)) {
                return null;
            }
            return new VerifiedSession(username, displayName, role, scopeId, scopeLabel, expiresAt);
        } catch (Exception ex) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey, "HmacSHA256"));
            byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign token", ex);
        }
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64(String s) {
        return new String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8);
    }
}