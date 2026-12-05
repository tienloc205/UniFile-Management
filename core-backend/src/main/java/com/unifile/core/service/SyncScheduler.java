package com.unifile.core.service;

import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ProviderConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Tự động lập lịch đồng bộ định kỳ cho các nguồn lưu trữ đang ACTIVE (FR-20).
 */
@Component
@ConditionalOnProperty(name = "app.sync.schedule-enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class SyncScheduler {

    private final ProviderConnectionRepository connectionRepository;
    private final SyncService syncService;

    @Value("${storage.local.enabled:true}")
    private boolean localStorageEnabled = true;

    @Scheduled(
        fixedDelayString = "${app.sync.schedule-delay-ms:1800000}",
        initialDelayString = "${app.sync.initial-delay-ms:60000}"
    )
    public void syncAllActiveProviders() {
        List<ProviderConnection> activeConnections = connectionRepository.findByStatus(ProviderStatus.ACTIVE);
        if (activeConnections.isEmpty()) {
            return;
        }
        log.info("Bắt đầu đợt đồng bộ định kỳ cho {} nguồn lưu trữ ACTIVE", activeConnections.size());
        for (ProviderConnection conn : activeConnections) {
            if (!localStorageEnabled && conn.getProviderType() == ProviderType.LOCAL) {
                log.debug("Bỏ qua đồng bộ định kỳ cho LOCAL connection id={} vì storage.local.enabled=false", conn.getId());
                continue;
            }
            try {
                syncService.startSync(conn.getUser().getId(), conn.getId());
            } catch (UnifileException e) {
                // Bỏ qua nhẹ nhàng nếu nguồn đó đang có job QUEUED/RUNNING
                log.debug("Bỏ qua đồng bộ định kỳ cho connection id={}: {}", conn.getId(), e.getMessage());
            } catch (Exception e) {
                log.warn("Không thể khởi chạy đồng bộ định kỳ cho connection id={}: {}", conn.getId(), e.getMessage());
            }
        }
    }
}
