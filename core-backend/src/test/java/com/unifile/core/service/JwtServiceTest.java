package com.unifile.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unifile.core.domain.entity.User;
import com.unifile.core.exception.UnifileException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private final JwtService jwtService = new JwtService(
        new ObjectMapper(),
        "test-jwt-secret-key-at-least-32-characters-long",
        3600
    );

    @Test
    void generatesAndVerifiesAccessToken() {
        User user = User.builder().id(42L).email("alice@example.com").role("USER").build();
        String token = jwtService.generateAccessToken(user);

        Map<String, Object> claims = jwtService.parseAndVerify(token, "access");
        assertEquals("42", claims.get("sub"));
        assertEquals("alice@example.com", claims.get("email"));
        assertEquals("USER", claims.get("role"));
    }

    @Test
    void rejectsTamperedTokenAndWrongType() {
        User user = User.builder().id(1L).email("a@b.com").role("USER").build();
        String token = jwtService.generateAccessToken(user);

        assertThrows(UnifileException.class, () -> jwtService.parseAndVerify(token + "x", "access"));
        assertThrows(UnifileException.class, () -> jwtService.parseAndVerify(token, "oauth_state"));
    }

    @Test
    void generatesAndVerifiesOAuthState() {
        String state = jwtService.generateOAuthState("CONNECT_DRIVE", 7L);
        Map<String, Object> claims = jwtService.parseAndVerify(state, "oauth_state");

        assertEquals("CONNECT_DRIVE", claims.get("flow"));
        assertEquals(7, ((Number) claims.get("uid")).intValue());
    }
}
