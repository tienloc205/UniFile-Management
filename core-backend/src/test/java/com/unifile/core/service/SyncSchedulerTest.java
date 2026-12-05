package com.unifile.core.service;

import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.User;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ProviderConnectionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncSchedulerTest {

    @Mock
    private ProviderConnectionRepository connectionRepository;
    @Mock
    private SyncService syncService;

    @InjectMocks
    private SyncScheduler scheduler;

    @Test
    void triggersSyncForActiveProvidersAndSkipsConflicts() {
        User u = User.builder().id(1L).email("demo@unifile.local").build();
        ProviderConnection c1 = ProviderConnection.builder()
            .id(10L).user(u).providerType(ProviderType.LOCAL).status(ProviderStatus.ACTIVE).build();
        ProviderConnection c2 = ProviderConnection.builder()
            .id(20L).user(u).providerType(ProviderType.GOOGLE_DRIVE).status(ProviderStatus.ACTIVE).build();

        when(connectionRepository.findByStatus(ProviderStatus.ACTIVE)).thenReturn(List.of(c1, c2));
        when(syncService.startSync(1L, 10L)).thenThrow(UnifileException.conflict("Đang chạy"));

        assertDoesNotThrow(() -> scheduler.syncAllActiveProviders());

        verify(syncService).startSync(1L, 10L);
        verify(syncService).startSync(1L, 20L);
    }

    @Test
    void skipsLocalProvidersWhenLocalDisabled() {
        ReflectionTestUtils.setField(scheduler, "localStorageEnabled", false);
        User u = User.builder().id(1L).email("demo@unifile.local").build();
        ProviderConnection localConn = ProviderConnection.builder()
            .id(10L).user(u).providerType(ProviderType.LOCAL).status(ProviderStatus.ACTIVE).build();
        ProviderConnection driveConn = ProviderConnection.builder()
            .id(20L).user(u).providerType(ProviderType.GOOGLE_DRIVE).status(ProviderStatus.ACTIVE).build();

        when(connectionRepository.findByStatus(ProviderStatus.ACTIVE)).thenReturn(List.of(localConn, driveConn));

        assertDoesNotThrow(() -> scheduler.syncAllActiveProviders());

        verify(syncService, never()).startSync(1L, 10L);
        verify(syncService).startSync(1L, 20L);
    }
}
