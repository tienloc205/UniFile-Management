package com.unifile.core.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unifile.core.domain.entity.User;
import com.unifile.core.exception.UnifileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Tạo và xác thực HS256 JWT + signed OAuth state token.
 */
@Service
@Slf4j
public class JwtService {

    private static final String HMAC_ALG = "HmacSHA256";
    private static final Base64.Encoder B64_URL_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_URL_DEC = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long expirationSeconds;

    public JwtService(
        ObjectMapper objectMapper,
        @Value("${app.security.jwt-secret:unifile-dev-jwt-secret-change-in-production-min-32-chars}") String jwtSecret,
        @Value("${app.security.jwt-expiration-seconds:86400}") long expirationSeconds
    ) {
        this.objectMapper = objectMapper;
        this.secretBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    public String generateAccessToken(User user) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", String.valueOf(user.getId()));
        claims.put("email", user.getEmail());
        claims.put("role", user.getRole() != null ? user.getRole() : "USER");
        claims.put("type", "access");
        claims.put("iat", now);
        claims.put("exp", now + expirationSeconds);
        return sign(claims);
    }

    public String generateOAuthState(String flow, Long userId) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> claims = new HashMap<>();
        claims.put("type", "oauth_state");
        claims.put("flow", flow);
        if (userId != null) {
            claims.put("uid", userId);
        }
        claims.put("iat", now);
        claims.put("exp", now + 600); // 10 phút
        return sign(claims);
    }

    public Map<String, Object> parseAndVerify(String token, String expectedType) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw UnifileException.unauthorized("Token không hợp lệ");
            }
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] actualSig = B64_URL_DEC.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                throw UnifileException.unauthorized("Chữ ký token không hợp lệ");
            }

            byte[] payloadBytes = B64_URL_DEC.decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});

            long exp = ((Number) claims.getOrDefault("exp", 0L)).longValue();
            if (Instant.now().getEpochSecond() >= exp) {
                throw UnifileException.unauthorized("Token đã hết hạn");
            }

            if (expectedType != null && !expectedType.equals(claims.get("type"))) {
                throw UnifileException.unauthorized("Loại token không hợp lệ");
            }

            return claims;
        } catch (UnifileException e) {
            throw e;
        } catch (Exception e) {
            log.debug("Lỗi xác thực JWT: {}", e.getMessage());
            throw UnifileException.unauthorized("Token không hợp lệ");
        }
    }

    private String sign(Map<String, Object> claims) {
        try {
            String headerJson = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
            String payloadJson = objectMapper.writeValueAsString(claims);
            String headerB64 = B64_URL_ENC.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8));
            String payloadB64 = B64_URL_ENC.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signingInput = headerB64 + "." + payloadB64;
            String sigB64 = B64_URL_ENC.encodeToString(hmacSha256(signingInput));
            return signingInput + "." + sigB64;
        } catch (Exception e) {
            throw UnifileException.internalError("Không thể ký JWT: " + e.getMessage());
        }
    }

    private byte[] hmacSha256(String data) throws Exception {
        Mac mac = Mac.getInstance(HMAC_ALG);
        mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }
}
