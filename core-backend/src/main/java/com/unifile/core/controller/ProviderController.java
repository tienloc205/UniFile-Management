package com.unifile.core.controller;

import com.unifile.core.domain.entity.User;
import com.unifile.core.dto.ProviderDtos;
import com.unifile.core.service.GoogleOAuthService;
import com.unifile.core.service.JwtService;
import com.unifile.core.service.ProviderService;
import com.unifile.core.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Providers", description = "Quản lý kết nối nguồn lưu trữ (Local Folder, Google Drive)")
public class ProviderController {

    private final ProviderService providerService;
    private final GoogleOAuthService googleOAuthService;
    private final UserService userService;
    private final JwtService jwtService;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    private Long getCurrentUserId() {
        return userService.getCurrentUserId();
    }

    @GetMapping
    @Operation(summary = "Liệt kê danh sách các nguồn lưu trữ đã kết nối")
    public ResponseEntity<List<ProviderDtos.ProviderResponse>> listProviders() {
        return ResponseEntity.ok(providerService.listProviders(getCurrentUserId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy thông tin chi tiết một nguồn lưu trữ")
    public ResponseEntity<ProviderDtos.ProviderResponse> getProvider(
        @Parameter(description = "ID nội bộ của kết nối (Long)") @PathVariable Long id
    ) {
        return ResponseEntity.ok(providerService.getProvider(getCurrentUserId(), id));
    }

    @PostMapping("/local")
    @Operation(summary = "Đăng ký thư mục lưu trữ cục bộ (Local Storage)")
    public ResponseEntity<ProviderDtos.ProviderResponse> registerLocal(
        @Valid @RequestBody ProviderDtos.RegisterLocalProviderRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(providerService.registerLocalProvider(getCurrentUserId(), request));
    }

    @GetMapping("/google/oauth/start")
    @Operation(summary = "Lấy URL hoặc bắt đầu luồng xác thực Google OAuth2")
    public ResponseEntity<?> startGoogleOAuth(
        @RequestParam(required = false, defaultValue = "false") boolean redirect,
        HttpServletResponse response
    ) throws IOException {
        boolean configured = googleOAuthService.isConfigured();
        if (!configured) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                "configured", false,
                "message", "Chưa cấu hình GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET. Bạn có thể sử dụng chế độ Thử nghiệm Demo (POST /api/v1/providers/google/demo)."
            ));
        }

        String state = jwtService.generateOAuthState("CONNECT_DRIVE", getCurrentUserId());
        String authUrl = googleOAuthService.buildAuthorizationUrl(state);
        if (redirect) {
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(authUrl)).build();
        }

        return ResponseEntity.ok(Map.of(
            "configured", true,
            "authUrl", authUrl
        ));
    }

    @GetMapping("/google/oauth/callback")
    @Operation(summary = "Callback xử lý mã ủy quyền OAuth2 từ Google")
    public void googleOAuthCallback(
        @RequestParam String code,
        @RequestParam(required = false) String state,
        HttpServletResponse response
    ) throws IOException {
        log.info("Nhận callback Google OAuth2 authorization code...");
        Map<String, Object> stateClaims = jwtService.parseAndVerify(state != null ? state : "", "oauth_state");
        String flow = String.valueOf(stateClaims.getOrDefault("flow", ""));

        Map<String, Object> tokens = googleOAuthService.exchangeCodeForTokens(code);
        String accessToken = (String) tokens.get("accessToken");
        Map<String, String> userInfo = googleOAuthService.getUserInfo(accessToken);

        String baseFrontend = frontendUrl.replaceAll("/+$", "");
        if ("LOGIN".equals(flow)) {
            User user = userService.findOrCreateOAuthUser(
                "GOOGLE",
                userInfo.get("sub"),
                userInfo.get("email"),
                userInfo.get("name"),
                userInfo.get("picture")
            );
            String jwt = jwtService.generateAccessToken(user);
            response.sendRedirect(baseFrontend + "/?auth_token=" + jwt);
            return;
        }

        Object uidObj = stateClaims.get("uid");
        if (uidObj == null) {
            throw com.unifile.core.exception.UnifileException.unauthorized("Thiếu thông tin người dùng trong OAuth state");
        }
        Long userId = ((Number) uidObj).longValue();
        providerService.registerGoogleDriveProvider(userId, tokens, userInfo);

        response.sendRedirect(baseFrontend + "/?connected=google_drive");
    }

    @PostMapping("/google/demo")
    @Operation(summary = "Tạo kết nối Google Drive thử nghiệm (Mock mode, không cần GCP Key)")
    public ResponseEntity<ProviderDtos.ProviderResponse> createDemoGoogleDrive() {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(providerService.createDemoGoogleDriveProvider(getCurrentUserId()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ngắt kết nối một nguồn lưu trữ")
    public ResponseEntity<Void> disconnect(
        @Parameter(description = "ID nội bộ của kết nối (Long)") @PathVariable Long id
    ) {
        providerService.disconnectProvider(getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/members")
    @Operation(summary = "Liệt kê thành viên được chia sẻ trên một nguồn lưu trữ (chỉ OWNER)")
    public ResponseEntity<List<ProviderDtos.ConnectionMemberResponse>> listMembers(@PathVariable Long id) {
        return ResponseEntity.ok(providerService.listMembers(getCurrentUserId(), id));
    }

    @PostMapping("/{id}/members")
    @Operation(summary = "Chia sẻ nguồn lưu trữ cho người dùng khác qua email (chỉ OWNER)")
    public ResponseEntity<ProviderDtos.ConnectionMemberResponse> addMember(
        @PathVariable Long id,
        @Valid @RequestBody ProviderDtos.AddMemberRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(providerService.addMember(getCurrentUserId(), id, request.getEmail(), request.getRole()));
    }

    @PatchMapping("/{id}/members/{memberId}")
    @Operation(summary = "Cập nhật vai trò của thành viên (chỉ OWNER)")
    public ResponseEntity<ProviderDtos.ConnectionMemberResponse> updateMemberRole(
        @PathVariable Long id,
        @PathVariable Long memberId,
        @Valid @RequestBody ProviderDtos.UpdateMemberRoleRequest request
    ) {
        return ResponseEntity.ok(
            providerService.updateMemberRole(getCurrentUserId(), id, memberId, request.getRole())
        );
    }

    @DeleteMapping("/{id}/members/{memberId}")
    @Operation(summary = "Thu hồi quyền truy cập của thành viên (chỉ OWNER)")
    public ResponseEntity<Void> removeMember(
        @PathVariable Long id,
        @PathVariable Long memberId
    ) {
        providerService.removeMember(getCurrentUserId(), id, memberId);
        return ResponseEntity.noContent().build();
    }
}
