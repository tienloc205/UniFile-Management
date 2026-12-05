package com.unifile.core.service;

import com.unifile.core.domain.entity.ConnectionMember;
import com.unifile.core.domain.entity.IndexError;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.SyncJob;
import com.unifile.core.domain.enums.ConnectionRole;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.SyncJobStatus;
import com.unifile.core.dto.SyncDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.ConnectionMemberRepository;
import com.unifile.core.repository.IndexErrorRepository;
import com.unifile.core.repository.ProviderConnectionRepository;
import com.unifile.core.repository.SyncJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SyncService {

    private final SyncJobRepository syncJobRepository;
    private final IndexErrorRepository indexErrorRepository;
    private final ProviderConnectionRepository connectionRepository;
    private final ConnectionMemberRepository memberRepository;
    private final SyncJobWorker syncJobWorker;

    @Transactional
    public SyncDtos.SyncJobResponse startSync(Long userId, Long connectionId) {
        ProviderConnection conn = connectionRepository.findAccessibleByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));

        if (!resolveRole(userId, conn).canEdit()) {
            throw UnifileException.accessDenied("Tài khoản VIEWER không có quyền khởi chạy đồng bộ");
        }

        if (conn.getStatus() != ProviderStatus.ACTIVE) {
            throw UnifileException.validationError("Nguồn lưu trữ chưa kích hoạt hoặc đã ngắt kết nối");
        }

        boolean alreadyRunning = syncJobRepository.existsByConnectionIdAndStatusIn(
            connectionId, List.of(SyncJobStatus.QUEUED, SyncJobStatus.RUNNING)
        );
        if (alreadyRunning) {
            throw UnifileException.conflict("Đang có tiến trình đồng bộ chạy cho nguồn lưu trữ này");
        }

        SyncJob job = SyncJob.builder()
            .connection(conn)
            .status(SyncJobStatus.QUEUED)
            .build();
        SyncJob saved = syncJobRepository.save(job);

        syncJobWorker.runSyncAsync(saved.getId());
        return mapToDto(saved, List.of());
    }

    @Transactional(readOnly = true)
    public SyncDtos.SyncJobResponse getJob(Long userId, Long jobId) {
        SyncJob job = syncJobRepository.findById(jobId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy sync job: " + jobId));

        resolveRole(userId, job.getConnection());

        List<IndexError> errors = indexErrorRepository.findBySyncJobIdOrderByCreatedAtAsc(jobId);
        return mapToDto(job, errors);
    }

    @Transactional(readOnly = true)
    public List<SyncDtos.SyncJobResponse> listJobsByConnection(Long userId, Long connectionId) {
        connectionRepository.findAccessibleByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));

        return syncJobRepository.findByConnectionIdOrderByCreatedAtDesc(connectionId, PageRequest.of(0, 20))
            .getContent()
            .stream()
            .map(job -> mapToDto(job, List.of()))
            .toList();
    }

    private SyncDtos.SyncJobResponse mapToDto(SyncJob job, List<IndexError> errors) {
        return SyncDtos.SyncJobResponse.builder()
            .id(job.getId())
            .connectionId(job.getConnection().getId())
            .providerType(job.getConnection().getProviderType())
            .displayName(job.getConnection().getDisplayName())
            .status(job.getStatus())
            .scannedCount(job.getScannedCount())
            .indexedCount(job.getIndexedCount())
            .failedCount(job.getFailedCount())
            .startedAt(job.getStartedAt())
            .completedAt(job.getCompletedAt())
            .createdAt(job.getCreatedAt())
            .errors(errors.stream().map(this::mapError).toList())
            .build();
    }

    private SyncDtos.IndexErrorResponse mapError(IndexError err) {
        return SyncDtos.IndexErrorResponse.builder()
            .id(err.getId())
            .sourceFileId(err.getSourceFileId())
            .errorCode(err.getErrorCode())
            .errorMessage(err.getErrorMessage())
            .createdAt(err.getCreatedAt())
            .build();
    }

    private ConnectionRole resolveRole(Long userId, ProviderConnection conn) {
        if (conn.getUser() != null && conn.getUser().getId().equals(userId)) {
            return ConnectionRole.OWNER;
        }
        return memberRepository.findByConnectionIdAndUserId(conn.getId(), userId)
            .map(ConnectionMember::getRole)
            .orElseThrow(() -> UnifileException.accessDenied("Bạn không có quyền truy cập sync job này"));
    }
}
