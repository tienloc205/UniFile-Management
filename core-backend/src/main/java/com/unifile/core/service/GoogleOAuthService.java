package com.unifile.core.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unifile.core.constant.GoogleDriveConstants;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ProviderConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class GoogleOAuthService {

    private final ProviderConnectionRepository connectionRepository;
    private final ObjectMapper objectMapper;
    private final CredentialCipher credentialCipher;

    @Value("${google.drive.client-id:placeholder}")
    private String clientId;

    @Value("${google.drive.client-secret:placeholder}")
    private String clientSecret;

    @Value("${google.drive.redirect-uri:http://localhost:8080/api/v1/providers/google/oauth/callback}")
    private String redirectUri;

    public boolean isConfigured() {
        return StringUtils.hasText(clientId) 
            && !clientId.equalsIgnoreCase("placeholder")
            && !clientId.contains("your-google-client-id")
            && StringUtils.hasText(clientSecret)
            && !clientSecret.equalsIgnoreCase("placeholder");
    }

    public String buildAuthorizationUrl() {
        return buildAuthorizationUrl(null);
    }

    public String buildAuthorizationUrl(String state) {
        if (!isConfigured()) {
            throw UnifileException.validationError(
                "Chưa cấu hình Google OAuth. Vui lòng thêm GOOGLE_CLIENT_ID và GOOGLE_CLIENT_SECRET vào file .env hoặc biến môi trường."
            );
        }

        String url = GoogleDriveConstants.GOOGLE_AUTH_URL + "?"
            + "client_id=" + URLEncoder.encode(clientId, StandardCharsets.UTF_8)
            + "&redirect_uri=" + URLEncoder.encode(redirectUri, StandardCharsets.UTF_8)
            + "&response_type=code"
            + "&scope=" + URLEncoder.encode(GoogleDriveConstants.GOOGLE_DRIVE_SCOPE, StandardCharsets.UTF_8)
            + "&access_type=offline"
            + "&prompt=consent";
        if (StringUtils.hasText(state)) {
            url += "&state=" + URLEncoder.encode(state, StandardCharsets.UTF_8);
        }
        return url;
    }

    public Map<String, Object> exchangeCodeForTokens(String code) {
        RestClient restClient = RestClient.create();

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("code", code);
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        form.add("redirect_uri", redirectUri);
        form.add("grant_type", "authorization_code");

        try {
            String response = restClient.post()
                .uri(GoogleDriveConstants.GOOGLE_TOKEN_URL)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            Map<String, Object> tokenData = new HashMap<>();
            tokenData.put("accessToken", root.path("access_token").asText());
            if (root.has("refresh_token")) {
                tokenData.put("refreshToken", root.path("refresh_token").asText());
            }
            long expiresIn = root.path("expires_in").asLong(3600);
            tokenData.put("expiresAt", System.currentTimeMillis() + (expiresIn * 1000));
            return tokenData;
        } catch (Exception e) {
            log.error("Lỗi khi trao đổi Google authorization code lấy tokens", e);
            throw UnifileException.internalError("Xác thực Google OAuth thất bại: " + e.getMessage());
        }
    }

    public Map<String, String> getUserInfo(String accessToken) {
        RestClient restClient = RestClient.create();
        try {
            String response = restClient.get()
                .uri(GoogleDriveConstants.GOOGLE_USERINFO_URL)
                .header("Authorization", "Bearer " + accessToken)
                .retrieve()
                .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            Map<String, String> info = new HashMap<>();
            info.put("sub", root.path("sub").asText(""));
            info.put("email", root.path("email").asText(""));
            info.put("name", root.path("name").asText(""));
            info.put("picture", root.path("picture").asText(""));
            return info;
        } catch (Exception e) {
            log.warn("Không thể lấy Google UserInfo, dùng giá trị mặc định: {}", e.getMessage());
            return Map.of("email", "unknown@gmail.com", "name", "Google Drive");
        }
    }

    public String getValidAccessToken(ProviderConnection connection) {
        String credsJson = connection.getCredentialsRef();
        if (!StringUtils.hasText(credsJson)) {
            throw UnifileException.validationError("Kết nối Google Drive không tìm thấy thông tin xác thực");
        }

        try {
            Map<String, Object> creds = objectMapper.readValue(credentialCipher.decrypt(credsJson), new TypeReference<>() {});
            String accessToken = (String) creds.get("accessToken");
            String refreshToken = (String) creds.get("refreshToken");
            Number expiresAtNum = (Number) creds.get("expiresAt");
            long expiresAt = expiresAtNum != null ? expiresAtNum.longValue() : 0L;

            // Nếu token còn hạn trên 60 giây thì dùng tiếp
            if (accessToken != null && expiresAt > System.currentTimeMillis() + 60_000) {
                return accessToken;
            }

            // Nếu đã hết hạn và có refresh token thì làm mới token
            if (StringUtils.hasText(refreshToken) && isConfigured()) {
                log.info("Google Access Token hết hạn, đang làm mới bằng Refresh Token...");
                RestClient restClient = RestClient.create();

                MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
                form.add("client_id", clientId);
                form.add("client_secret", clientSecret);
                form.add("refresh_token", refreshToken);
                form.add("grant_type", "refresh_token");

                String response = restClient.post()
                    .uri(GoogleDriveConstants.GOOGLE_TOKEN_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(String.class);

                JsonNode root = objectMapper.readTree(response);
                String newAccessToken = root.path("access_token").asText();
                long expiresIn = root.path("expires_in").asLong(3600);
                creds.put("accessToken", newAccessToken);
                creds.put("expiresAt", System.currentTimeMillis() + (expiresIn * 1000));

                connection.setCredentialsRef(credentialCipher.encrypt(objectMapper.writeValueAsString(creds)));
                connectionRepository.save(connection);
                log.info("Làm mới Google Access Token thành công cho connection id={}", connection.getId());
                return newAccessToken;
            }

            return accessToken;
        } catch (Exception e) {
            log.error("Lỗi khi giải mã hoặc làm mới Google Access Token", e);
            throw UnifileException.internalError("Không thể lấy token truy cập Google Drive: " + e.getMessage());
        }
    }
}
