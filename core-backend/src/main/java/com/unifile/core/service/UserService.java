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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    public static final String PAT_PREFIX = "uf_pat_";

    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;
    private final ApiTokenRepository apiTokenRepository;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Lấy userId của người dùng đang đăng nhập từ SecurityContextHolder.
     */
    public Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw UnifileException.unauthorized("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.userId();
        }
        throw UnifileException.unauthorized("Phiên đăng nhập không hợp lệ");
    }

    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Long userId = getCurrentUserId();
        return userRepository.findById(userId)
            .orElseThrow(() -> UnifileException.unauthorized("Không tìm thấy tài khoản người dùng"));
    }

    @Transactional
    public User registerWithEmail(String email, String rawPassword, String displayName) {
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw UnifileException.conflict("Email đã được đăng ký: " + normalizedEmail);
        }

        String effectiveName = StringUtils.hasText(displayName)
            ? displayName.trim()
            : normalizedEmail.substring(0, normalizedEmail.indexOf('@'));

        User user = User.builder()
            .email(normalizedEmail)
            .displayName(effectiveName)
            .passwordHash(passwordEncoder.encode(rawPassword))
            .role("USER")
            .build();

        User saved = userRepository.save(user);
        log.info("Đã đăng ký user mới id={}, email={}", saved.getId(), saved.getEmail());
        return saved;
    }

    @Transactional(readOnly = true)
    public User authenticateWithEmail(String email, String rawPassword) {
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> UnifileException.unauthorized("Email hoặc mật khẩu không đúng"));

        if (!StringUtils.hasText(user.getPasswordHash())
            || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw UnifileException.unauthorized("Email hoặc mật khẩu không đúng");
        }
        return user;
    }

    @Transactional
    public User findOrCreateOAuthUser(
        String provider,
        String providerUserId,
        String email,
        String displayName,
        String avatarUrl
    ) {
        String normalizedProvider = provider.trim().toUpperCase();
        if (StringUtils.hasText(providerUserId)) {
            Optional<UserIdentity> existingIdentity = userIdentityRepository
                .findByProviderAndProviderUserId(normalizedProvider, providerUserId);
            if (existingIdentity.isPresent()) {
                User user = existingIdentity.get().getUser();
                updateProfileIfNeeded(user, displayName, avatarUrl);
                return user;
            }
        }

        if (!StringUtils.hasText(email)) {
            throw UnifileException.validationError("Nhà cung cấp đăng nhập không trả về email");
        }

        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
            .map(existing -> {
                updateProfileIfNeeded(existing, displayName, avatarUrl);
                return existing;
            })
            .orElseGet(() -> userRepository.save(User.builder()
                .email(normalizedEmail)
                .displayName(StringUtils.hasText(displayName) ? displayName.trim() : normalizedEmail)
                .avatarUrl(avatarUrl)
                .role("USER")
                .build()));

        if (StringUtils.hasText(providerUserId)) {
            UserIdentity identity = UserIdentity.builder()
                .user(user)
                .provider(normalizedProvider)
                .providerUserId(providerUserId)
                .email(normalizedEmail)
                .build();
            userIdentityRepository.save(identity);
        }

        return user;
    }

    @Transactional
    public AuthDtos.ApiTokenResponse createApiToken(Long userId, String name, Integer expiresInDays) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> UnifileException.unauthorized("Không tìm thấy tài khoản"));

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);
        String rawToken = PAT_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        String tokenHash = sha256Hex(rawToken);

        int days = (expiresInDays != null && expiresInDays > 0) ? expiresInDays : 90;
        OffsetDateTime expiresAt = OffsetDateTime.now().plusDays(days);

        ApiToken entity = ApiToken.builder()
            .user(user)
            .name(name.trim())
            .tokenHash(tokenHash)
            .expiresAt(expiresAt)
            .revoked(false)
            .build();

        ApiToken saved = apiTokenRepository.save(entity);
        return AuthDtos.ApiTokenResponse.builder()
            .id(saved.getId())
            .name(saved.getName())
            .rawToken(rawToken)
            .expiresAt(saved.getExpiresAt())
            .lastUsedAt(saved.getLastUsedAt())
            .createdAt(saved.getCreatedAt())
            .build();
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.ApiTokenResponse> listApiTokens(Long userId) {
        return apiTokenRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .filter(t -> !Boolean.TRUE.equals(t.getRevoked()))
            .map(t -> AuthDtos.ApiTokenResponse.builder()
                .id(t.getId())
                .name(t.getName())
                .expiresAt(t.getExpiresAt())
                .lastUsedAt(t.getLastUsedAt())
                .createdAt(t.getCreatedAt())
                .build())
            .toList();
    }

    @Transactional
    public void revokeApiToken(Long userId, Long tokenId) {
        ApiToken token = apiTokenRepository.findByIdAndUserId(tokenId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy API token: " + tokenId));
        token.setRevoked(true);
        apiTokenRepository.save(token);
    }

    @Transactional
    public User authenticateApiToken(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            throw UnifileException.unauthorized("API token không hợp lệ");
        }
        String hash = sha256Hex(rawToken.trim());
        ApiToken token = apiTokenRepository.findByTokenHashAndRevokedFalse(hash)
            .orElseThrow(() -> UnifileException.unauthorized("API token không tồn tại hoặc đã bị thu hồi"));

        if (token.getExpiresAt() != null && OffsetDateTime.now().isAfter(token.getExpiresAt())) {
            throw UnifileException.unauthorized("API token đã hết hạn");
        }

        token.setLastUsedAt(OffsetDateTime.now());
        apiTokenRepository.save(token);
        return token.getUser();
    }

    public AuthDtos.UserResponse toUserResponse(User user) {
        return AuthDtos.UserResponse.builder()
            .id(user.getId())
            .email(user.getEmail())
            .displayName(user.getDisplayName())
            .avatarUrl(user.getAvatarUrl())
            .role(user.getRole())
            .build();
    }

    private void updateProfileIfNeeded(User user, String displayName, String avatarUrl) {
        boolean dirty = false;
        if (StringUtils.hasText(displayName) && !displayName.equals(user.getDisplayName())) {
            user.setDisplayName(displayName.trim());
            dirty = true;
        }
        if (StringUtils.hasText(avatarUrl) && !avatarUrl.equals(user.getAvatarUrl())) {
            user.setAvatarUrl(avatarUrl);
            dirty = true;
        }
        if (dirty) {
            userRepository.save(user);
        }
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw UnifileException.internalError("Không thể băm API token");
        }
    }
}
