package com.unifile.core.service;

import com.unifile.core.connector.StorageConnector;
import com.unifile.core.connector.StorageConnectorFactory;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.User;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.ProviderDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ProviderConnectionRepository;
import com.unifile.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProviderService {

    private final ProviderConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final StorageConnectorFactory connectorFactory;
    private final CredentialCipher credentialCipher;

    @Value("${storage.local.enabled:true}")
    private boolean localStorageEnabled = true;

    public boolean isLocalStorageEnabled() {
        return localStorageEnabled;
    }

    @Transactional
    public ProviderDtos.ProviderResponse registerLocalProvider(Long userId, ProviderDtos.RegisterLocalProviderRequest request) {
        if (!localStorageEnabled) {
            throw UnifileException.unsupportedOperation("Local Storage đã bị tắt trên máy chủ này (chế độ Cloud-only).");
        }
        User user = getOrCreateDemoUser(userId);

        StorageConnector connector = connectorFactory.getConnector(ProviderType.LOCAL);

        ProviderConnection connection = ProviderConnection.builder()
            .user(user)
            .providerType(ProviderType.LOCAL)
            .displayName(request.getDisplayName())
            .rootPath(request.getRootPath())
            .status(ProviderStatus.ACTIVE)
            .capabilities(connector.getCapabilities())
            .build();

        // Kiểm tra hợp lệ đường dẫn
        connector.validateConnection(connection);

        ProviderConnection saved = connectionRepository.save(connection);
        log.info("Đã tạo kết nối Local Provider id={} cho user={}", saved.getId(), user.getEmail());
        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ProviderDtos.ProviderResponse> listProviders(Long userId) {
        return connectionRepository.findByUserIdAndStatus(userId, ProviderStatus.ACTIVE)
            .stream()
            .map(this::mapToDto)
            .toList();
    }

    @Transactional
    public ProviderDtos.ProviderResponse registerGoogleDriveProvider(Long userId, java.util.Map<String, Object> tokenData, java.util.Map<String, String> userInfo) {
        User user = getOrCreateDemoUser(userId);
        StorageConnector connector = connectorFactory.getConnector(ProviderType.GOOGLE_DRIVE);

        String email = userInfo != null ? userInfo.getOrDefault("email", "cloud") : "cloud";
        String name = userInfo != null ? userInfo.getOrDefault("name", "Google Drive") : "Google Drive";
        String displayName = "Google Drive (" + (org.springframework.util.StringUtils.hasText(email) ? email : name) + ")";

        String credentialsJson;
        try {
            credentialsJson = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(tokenData);
        } catch (Exception e) {
            credentialsJson = "{}";
        }

        ProviderConnection connection = connectionRepository.findByUserId(user.getId())
            .stream()
            .filter(c -> c.getProviderType() == ProviderType.GOOGLE_DRIVE)
            .findFirst()
            .orElseGet(() -> ProviderConnection.builder()
                .user(user)
                .providerType(ProviderType.GOOGLE_DRIVE)
                .build());

        connection.setDisplayName(displayName);
        connection.setStatus(ProviderStatus.ACTIVE);
        connection.setCredentialsRef(credentialCipher.encrypt(credentialsJson));
        connection.setCapabilities(connector.getCapabilities());

        ProviderConnection saved = connectionRepository.save(connection);
        log.info("Đã kết nối thành công Google Drive cho user={}: connectionId={}", user.getEmail(), saved.getId());
        return mapToDto(saved);
    }

    @Transactional
    public ProviderDtos.ProviderResponse createDemoGoogleDriveProvider(Long userId) {
        User user = getOrCreateDemoUser(userId);
        StorageConnector connector = connectorFactory.getConnector(ProviderType.GOOGLE_DRIVE);

        ProviderConnection connection = connectionRepository.findByUserId(user.getId())
            .stream()
            .filter(c -> c.getProviderType() == ProviderType.GOOGLE_DRIVE)
            .findFirst()
            .orElseGet(() -> ProviderConnection.builder()
                .user(user)
                .providerType(ProviderType.GOOGLE_DRIVE)
                .build());

        connection.setDisplayName("Google Drive (Demo Account)");
        connection.setStatus(ProviderStatus.ACTIVE);
        connection.setCredentialsRef("{\"isMock\":true}");
        connection.setCapabilities(connector.getCapabilities());

        ProviderConnection saved = connectionRepository.save(connection);
        connector.validateConnection(saved);
        log.info("Đã tạo kết nối Google Drive Demo cho user={}: connectionId={}", user.getEmail(), saved.getId());
        return mapToDto(saved);
    }

    @Transactional(readOnly = true)
    public ProviderDtos.ProviderResponse getProvider(Long userId, Long connectionId) {
        ProviderConnection conn = connectionRepository.findByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));
        return mapToDto(conn);
    }

    @Transactional
    public void disconnectProvider(Long userId, Long connectionId) {
        ProviderConnection conn = connectionRepository.findByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));

        conn.setStatus(ProviderStatus.DISCONNECTED);
        conn.setCredentialsRef(null);
        connectionRepository.save(conn);
        log.info("Đã ngắt kết nối và thu hồi credential provider id={}", connectionId);
    }

    public User getOrCreateDemoUser(Long userId) {
        return userRepository.findById(userId != null ? userId : 1L)
            .orElseGet(() -> userRepository.save(User.builder()
                .email("demo@unifile.local")
                .displayName("Demo User")
                .build()));
    }

    private ProviderDtos.ProviderResponse mapToDto(ProviderConnection entity) {
        return ProviderDtos.ProviderResponse.builder()
            .id(entity.getId())
            .providerType(entity.getProviderType())
            .displayName(entity.getDisplayName())
            .status(entity.getStatus())
            .rootPath(entity.getRootPath())
            .capabilities(entity.getCapabilities())
            .createdAt(entity.getCreatedAt())
            .updatedAt(entity.getUpdatedAt())
            .build();
    }
}
