package com.unifile.core.service;

import com.unifile.core.connector.StorageConnector;
import com.unifile.core.connector.StorageConnectorFactory;
import com.unifile.core.domain.entity.ConnectionMember;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.User;
import com.unifile.core.domain.enums.ConnectionRole;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.ProviderDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ConnectionMemberRepository;
import com.unifile.core.repository.ProviderConnectionRepository;
import com.unifile.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProviderService {

    private final ProviderConnectionRepository connectionRepository;
    private final ConnectionMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final StorageConnectorFactory connectorFactory;
    private final CredentialCipher credentialCipher;

    @Transactional
    public ProviderDtos.ProviderResponse registerLocalProvider(Long userId, ProviderDtos.RegisterLocalProviderRequest request) {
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

        connector.validateConnection(connection);

        ProviderConnection saved = connectionRepository.save(connection);
        ensureOwnerMembership(saved, user);
        log.info("Đã tạo kết nối Local Provider id={} cho user={}", saved.getId(), user.getEmail());
        return mapToDto(saved, ConnectionRole.OWNER);
    }

    @Transactional(readOnly = true)
    public List<ProviderDtos.ProviderResponse> listProviders(Long userId) {
        return connectionRepository.findAccessibleByUserIdAndStatus(userId, ProviderStatus.ACTIVE)
            .stream()
            .map(conn -> mapToDto(conn, resolveRole(conn, userId)))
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
        ensureOwnerMembership(saved, user);
        log.info("Đã kết nối thành công Google Drive cho user={}: connectionId={}", user.getEmail(), saved.getId());
        return mapToDto(saved, ConnectionRole.OWNER);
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
        ensureOwnerMembership(saved, user);
        connector.validateConnection(saved);
        log.info("Đã tạo kết nối Google Drive Demo cho user={}: connectionId={}", user.getEmail(), saved.getId());
        return mapToDto(saved, ConnectionRole.OWNER);
    }

    @Transactional(readOnly = true)
    public ProviderDtos.ProviderResponse getProvider(Long userId, Long connectionId) {
        ProviderConnection conn = connectionRepository.findAccessibleByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));
        return mapToDto(conn, resolveRole(conn, userId));
    }

    @Transactional
    public void disconnectProvider(Long userId, Long connectionId) {
        ProviderConnection conn = requireOwner(userId, connectionId);

        conn.setStatus(ProviderStatus.DISCONNECTED);
        conn.setCredentialsRef(null);
        connectionRepository.save(conn);
        log.info("Đã ngắt kết nối và thu hồi credential provider id={}", connectionId);
    }

    @Transactional(readOnly = true)
    public List<ProviderDtos.ConnectionMemberResponse> listMembers(Long userId, Long connectionId) {
        requireOwner(userId, connectionId);
        return memberRepository.findByConnectionIdOrderByCreatedAtAsc(connectionId)
            .stream()
            .map(this::mapMemberToDto)
            .toList();
    }

    @Transactional
    public ProviderDtos.ConnectionMemberResponse addMember(
        Long ownerUserId,
        Long connectionId,
        String targetEmail,
        ConnectionRole role
    ) {
        ProviderConnection conn = requireOwner(ownerUserId, connectionId);
        if (role == ConnectionRole.OWNER) {
            throw UnifileException.validationError("Không thể gán vai trò OWNER cho thành viên khác");
        }

        String normalizedEmail = targetEmail.trim().toLowerCase();
        User targetUser = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy người dùng với email: " + normalizedEmail));

        if (conn.getUser().getId().equals(targetUser.getId())) {
            throw UnifileException.validationError("Chủ sở hữu đã có toàn quyền trên kết nối này");
        }

        ConnectionMember member = memberRepository.findByConnectionIdAndUserId(connectionId, targetUser.getId())
            .map(existing -> {
                existing.setRole(role);
                return existing;
            })
            .orElseGet(() -> ConnectionMember.builder()
                .connection(conn)
                .user(targetUser)
                .role(role)
                .build());

        ConnectionMember saved = memberRepository.save(member);
        log.info("Đã chia sẻ connectionId={} cho email={} với role={}", connectionId, normalizedEmail, role);
        return mapMemberToDto(saved);
    }

    @Transactional
    public ProviderDtos.ConnectionMemberResponse updateMemberRole(
        Long ownerUserId,
        Long connectionId,
        Long memberId,
        ConnectionRole newRole
    ) {
        requireOwner(ownerUserId, connectionId);
        if (newRole == ConnectionRole.OWNER) {
            throw UnifileException.validationError("Không thể chuyển vai trò OWNER qua endpoint này");
        }

        ConnectionMember member = memberRepository.findByIdAndConnectionId(memberId, connectionId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy thành viên: " + memberId));

        if (member.getRole() == ConnectionRole.OWNER) {
            throw UnifileException.validationError("Không thể thay đổi vai trò của chủ sở hữu");
        }

        member.setRole(newRole);
        return mapMemberToDto(memberRepository.save(member));
    }

    @Transactional
    public void removeMember(Long ownerUserId, Long connectionId, Long memberId) {
        requireOwner(ownerUserId, connectionId);
        ConnectionMember member = memberRepository.findByIdAndConnectionId(memberId, connectionId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy thành viên: " + memberId));

        if (member.getRole() == ConnectionRole.OWNER) {
            throw UnifileException.validationError("Không thể xóa chủ sở hữu khỏi kết nối");
        }

        memberRepository.delete(member);
    }

    public ConnectionRole resolveRole(ProviderConnection conn, Long userId) {
        if (conn.getUser() != null && conn.getUser().getId().equals(userId)) {
            return ConnectionRole.OWNER;
        }
        return memberRepository.findByConnectionIdAndUserId(conn.getId(), userId)
            .map(ConnectionMember::getRole)
            .orElseThrow(() -> UnifileException.accessDenied("Bạn không có quyền truy cập nguồn lưu trữ này"));
    }

    private ProviderConnection requireOwner(Long userId, Long connectionId) {
        ProviderConnection conn = connectionRepository.findAccessibleByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));
        if (!resolveRole(conn, userId).isOwner()) {
            throw UnifileException.accessDenied("Chỉ chủ sở hữu (OWNER) mới được thực hiện thao tác này");
        }
        return conn;
    }

    private void ensureOwnerMembership(ProviderConnection conn, User owner) {
        if (memberRepository.findByConnectionIdAndUserId(conn.getId(), owner.getId()).isEmpty()) {
            memberRepository.save(ConnectionMember.builder()
                .connection(conn)
                .user(owner)
                .role(ConnectionRole.OWNER)
                .build());
        }
    }

    public User getOrCreateDemoUser(Long userId) {
        if (userId == null) {
            throw UnifileException.unauthorized("Yêu cầu đăng nhập để thực hiện thao tác này");
        }
        return userRepository.findById(userId)
            .orElseThrow(() -> UnifileException.unauthorized("Không tìm thấy tài khoản người dùng: " + userId));
    }

    private ProviderDtos.ProviderResponse mapToDto(ProviderConnection entity, ConnectionRole myRole) {
        return ProviderDtos.ProviderResponse.builder()
            .id(entity.getId())
            .providerType(entity.getProviderType())
            .displayName(entity.getDisplayName())
            .status(entity.getStatus())
            .rootPath(entity.getRootPath())
            .capabilities(entity.getCapabilities())
            .myRole(myRole)
            .ownerEmail(entity.getUser() != null ? entity.getUser().getEmail() : null)
            .createdAt(entity.getCreatedAt())
            .updatedAt(entity.getUpdatedAt())
            .build();
    }

    private ProviderDtos.ConnectionMemberResponse mapMemberToDto(ConnectionMember member) {
        return ProviderDtos.ConnectionMemberResponse.builder()
            .id(member.getId())
            .userId(member.getUser().getId())
            .email(member.getUser().getEmail())
            .displayName(member.getUser().getDisplayName())
            .role(member.getRole())
            .createdAt(member.getCreatedAt())
            .build();
    }
}
