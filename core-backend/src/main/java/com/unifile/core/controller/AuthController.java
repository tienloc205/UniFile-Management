package com.unifile.core.controller;

import com.unifile.core.domain.entity.User;
import com.unifile.core.dto.AuthDtos;
import com.unifile.core.service.GoogleOAuthService;
import com.unifile.core.service.JwtService;
import com.unifile.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Đăng ký, đăng nhập Email/Mật khẩu, Google OAuth2 và quản lý API Token (PAT)")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;
    private final GoogleOAuthService googleOAuthService;

    @PostMapping("/register")
    @Operation(summary = "Đăng ký tài khoản mới bằng Email và mật khẩu")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        User user = userService.registerWithEmail(request.getEmail(), request.getPassword(), request.getDisplayName());
        return ResponseEntity.status(HttpStatus.CREATED).body(buildAuthResponse(user));
    }

    @PostMapping("/login")
    @Operation(summary = "Đăng nhập bằng Email và mật khẩu")
    public ResponseEntity<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        User user = userService.authenticateWithEmail(request.getEmail(), request.getPassword());
        return ResponseEntity.ok(buildAuthResponse(user));
    }

    @GetMapping("/google/start")
    @Operation(summary = "Lấy URL đăng nhập bằng tài khoản Google")
    public ResponseEntity<?> startGoogleLogin() {
        if (!googleOAuthService.isConfigured()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "configured", false,
                "message", "Chưa cấu hình GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET."
            ));
        }
        String state = jwtService.generateOAuthState("LOGIN", null);
        String authUrl = googleOAuthService.buildAuthorizationUrl(state);
        return ResponseEntity.ok(Map.of(
            "configured", true,
            "authUrl", authUrl
        ));
    }

    @GetMapping("/me")
    @Operation(summary = "Lấy thông tin người dùng hiện tại")
    public ResponseEntity<AuthDtos.UserResponse> me() {
        User user = userService.getCurrentUser();
        return ResponseEntity.ok(userService.toUserResponse(user));
    }

    @GetMapping("/tokens")
    @Operation(summary = "Liệt kê các Personal Access Token (PAT) đang hoạt động")
    public ResponseEntity<List<AuthDtos.ApiTokenResponse>> listTokens() {
        return ResponseEntity.ok(userService.listApiTokens(userService.getCurrentUserId()));
    }

    @PostMapping("/tokens")
    @Operation(summary = "Tạo Personal Access Token (PAT) mới cho MCP Server hoặc CLI")
    public ResponseEntity<AuthDtos.ApiTokenResponse> createToken(
        @Valid @RequestBody AuthDtos.CreateApiTokenRequest request
    ) {
        AuthDtos.ApiTokenResponse created = userService.createApiToken(
            userService.getCurrentUserId(),
            request.getName(),
            request.getExpiresInDays()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @DeleteMapping("/tokens/{tokenId}")
    @Operation(summary = "Thu hồi Personal Access Token")
    public ResponseEntity<Void> revokeToken(@PathVariable Long tokenId) {
        userService.revokeApiToken(userService.getCurrentUserId(), tokenId);
        return ResponseEntity.noContent().build();
    }

    private AuthDtos.AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateAccessToken(user);
        return AuthDtos.AuthResponse.builder()
            .accessToken(token)
            .tokenType("Bearer")
            .expiresInSeconds(jwtService.getExpirationSeconds())
            .user(userService.toUserResponse(user))
            .build();
    }
}
