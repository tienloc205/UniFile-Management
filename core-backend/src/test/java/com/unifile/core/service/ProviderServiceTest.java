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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProviderServiceTest {

    @Mock
    private ProviderConnectionRepository connectionRepository;
    @Mock
    private ConnectionMemberRepository memberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StorageConnectorFactory connectorFactory;
    @Mock
    private StorageConnector storageConnector;

    private CredentialCipher cipher;
    private ProviderService providerService;

    @BeforeEach
    void setUp() {
        cipher = new CredentialCipher("unit-test-key");
        providerService = new ProviderService(
            connectionRepository, memberRepository, userRepository, connectorFactory, cipher
        );
    }

    @Test
    void disconnectRevokesCredentialsAndFiltersList() {
        User user = User.builder().id(1L).email("demo@unifile.local").build();
        ProviderConnection conn = ProviderConnection.builder()
            .id(10L)
            .user(user)
            .providerType(ProviderType.GOOGLE_DRIVE)
            .displayName("Drive")
            .status(ProviderStatus.ACTIVE)
            .credentialsRef(cipher.encrypt("{\"accessToken\":\"secret\"}"))
            .build();

        when(connectionRepository.findAccessibleByIdAndUserId(10L, 1L)).thenReturn(Optional.of(conn));
        providerService.disconnectProvider(1L, 10L);

        assertEquals(ProviderStatus.DISCONNECTED, conn.getStatus());
        assertNull(conn.getCredentialsRef());
        verify(connectionRepository).save(conn);

        when(connectionRepository.findAccessibleByUserIdAndStatus(1L, ProviderStatus.ACTIVE)).thenReturn(List.of());
        assertTrue(providerService.listProviders(1L).isEmpty());
    }

    @Test
    void registerGoogleDriveEncryptsCredentials() {
        User user = User.builder().id(1L).email("demo@unifile.local").build();
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(connectorFactory.getConnector(ProviderType.GOOGLE_DRIVE)).thenReturn(storageConnector);
        when(storageConnector.getCapabilities()).thenReturn(Map.of("canUpload", true));
        when(connectionRepository.findByUserId(1L)).thenReturn(List.of());
        when(connectionRepository.save(any())).thenAnswer(inv -> {
            ProviderConnection saved = inv.getArgument(0);
            saved.setId(5L);
            return saved;
        });

        ProviderDtos.ProviderResponse resp = providerService.registerGoogleDriveProvider(
            1L,
            Map.of("accessToken", "tok-123"),
            Map.of("email", "u@gmail.com")
        );

        assertEquals(5L, resp.getId());
        verify(connectionRepository).save(argThat(c ->
            c.getCredentialsRef() != null
                && c.getCredentialsRef().startsWith("enc:v1:")
                && !c.getCredentialsRef().contains("tok-123")
                && cipher.decrypt(c.getCredentialsRef()).contains("tok-123")
        ));
    }

    @Test
    void viewerCannotDisconnectOrShareConnection() {
        User owner = User.builder().id(1L).email("owner@test.com").build();
        User viewer = User.builder().id(2L).email("viewer@test.com").build();
        ProviderConnection conn = ProviderConnection.builder()
            .id(10L).user(owner).providerType(ProviderType.GOOGLE_DRIVE).status(ProviderStatus.ACTIVE).build();
        ConnectionMember membership = ConnectionMember.builder()
            .id(1L).connection(conn).user(viewer).role(ConnectionRole.VIEWER).build();

        when(connectionRepository.findAccessibleByIdAndUserId(10L, 2L)).thenReturn(Optional.of(conn));
        when(memberRepository.findByConnectionIdAndUserId(10L, 2L)).thenReturn(Optional.of(membership));

        UnifileException ex = assertThrows(UnifileException.class,
            () -> providerService.disconnectProvider(2L, 10L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getHttpStatus());
    }

    @Test
    void ownerCanAddMemberWithViewerOrEditorRole() {
        User owner = User.builder().id(1L).email("owner@test.com").build();
        User bob = User.builder().id(2L).email("bob@test.com").displayName("Bob").build();
        ProviderConnection conn = ProviderConnection.builder()
            .id(10L).user(owner).providerType(ProviderType.GOOGLE_DRIVE).status(ProviderStatus.ACTIVE).build();

        when(connectionRepository.findAccessibleByIdAndUserId(10L, 1L)).thenReturn(Optional.of(conn));
        when(userRepository.findByEmail("bob@test.com")).thenReturn(Optional.of(bob));
        when(memberRepository.findByConnectionIdAndUserId(10L, 2L)).thenReturn(Optional.empty());
        when(memberRepository.save(any(ConnectionMember.class))).thenAnswer(inv -> {
            ConnectionMember m = inv.getArgument(0);
            m.setId(7L);
            return m;
        });

        ProviderDtos.ConnectionMemberResponse res = providerService.addMember(
            1L, 10L, "Bob@Test.com", ConnectionRole.EDITOR
        );
        assertEquals(7L, res.getId());
        assertEquals("bob@test.com", res.getEmail());
        assertEquals(ConnectionRole.EDITOR, res.getRole());
    }
}
