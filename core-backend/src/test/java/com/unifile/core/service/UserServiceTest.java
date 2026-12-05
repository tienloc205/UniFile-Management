package com.unifile.core.service;

import com.unifile.core.domain.entity.ApiToken;
import com.unifile.core.domain.entity.User;
import com.unifile.core.domain.entity.UserIdentity;
import com.unifile.core.dto.AuthDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ApiTokenRepository;
import com.unifile.core.repository.UserIdentityRepository;
import com.unifile.core.repository.UserRepository;
import com.unifile.core.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserIdentityRepository userIdentityRepository;
    @Mock
    private ApiTokenRepository apiTokenRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, userIdentityRepository, apiTokenRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getCurrentUserIdReadsFromSecurityContextOrThrows401() {
        assertThrows(UnifileException.class, () -> userService.getCurrentUserId());

        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(new UserPrincipal(99L, "u@test.com", "USER"), null, List.of())
        );
        assertEquals(99L, userService.getCurrentUserId());
    }

    @Test
    void registerAndAuthenticateWithEmail() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        User registered = userService.registerWithEmail("Alice@Example.com", "secret123", "Alice");
        assertEquals("alice@example.com", registered.getEmail());
        assertNotEquals("secret123", registered.getPasswordHash());

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(registered));
        User authed = userService.authenticateWithEmail("alice@example.com", "secret123");
        assertEquals(10L, authed.getId());

        assertThrows(UnifileException.class,
            () -> userService.authenticateWithEmail("alice@example.com", "wrong-pass"));
    }

    @Test
    void findOrCreateOAuthUserLinksIdentity() {
        when(userIdentityRepository.findByProviderAndProviderUserId("GOOGLE", "sub-123"))
            .thenReturn(Optional.empty());
        when(userRepository.findByEmail("bob@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(5L);
            return u;
        });

        User user = userService.findOrCreateOAuthUser("GOOGLE", "sub-123", "bob@gmail.com", "Bob", null);
        assertEquals(5L, user.getId());
        verify(userIdentityRepository).save(any(UserIdentity.class));
    }

    @Test
    void createAndAuthenticateApiToken() {
        User user = User.builder().id(3L).email("mcp@test.com").role("USER").build();
        when(userRepository.findById(3L)).thenReturn(Optional.of(user));
        when(apiTokenRepository.save(any(ApiToken.class))).thenAnswer(inv -> {
            ApiToken t = inv.getArgument(0);
            t.setId(1L);
            return t;
        });

        AuthDtos.ApiTokenResponse resp = userService.createApiToken(3L, "Claude MCP", 30);
        assertNotNull(resp.getRawToken());
        assertTrue(resp.getRawToken().startsWith(UserService.PAT_PREFIX));

        ApiToken stored = ApiToken.builder().id(1L).user(user).revoked(false).build();
        when(apiTokenRepository.findByTokenHashAndRevokedFalse(any())).thenReturn(Optional.of(stored));

        User authed = userService.authenticateApiToken(resp.getRawToken());
        assertEquals(3L, authed.getId());
    }
}
