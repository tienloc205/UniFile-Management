package com.unifile.core.service;

import com.unifile.core.client.MlWorkerClient;
import com.unifile.core.connector.StorageConnector;
import com.unifile.core.connector.StorageConnectorFactory;
import com.unifile.core.domain.entity.ContentIndex;
import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.IndexError;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.SyncJob;
import com.unifile.core.domain.enums.IndexKind;
import com.unifile.core.domain.enums.SyncJobStatus;
import com.unifile.core.repository.ContentIndexRepository;
import com.unifile.core.repository.FileRecordRepository;
import com.unifile.core.repository.IndexErrorRepository;
import com.unifile.core.repository.SyncJobRepository;
import com.unifile.core.repository.VectorIndexRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class SyncJobWorker {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");

    private final SyncJobRepository syncJobRepository;
    private final FileRecordRepository fileRecordRepository;
    private final ContentIndexRepository contentIndexRepository;
    private final IndexErrorRepository indexErrorRepository;
    private final VectorIndexRepository vectorIndexRepository;
    private final StorageConnectorFactory connectorFactory;
    private final TextExtractor textExtractor;
    private final MlWorkerClient mlWorkerClient;
    private final TransactionTemplate transactionTemplate;

    @Async("indexingExecutor")
    public void runSyncAsync(Long jobId) {
        executeSync(jobId);
    }

    /** Thực thi đồng bộ; tách riêng để test gọi đồng bộ trực tiếp. */
    public void executeSync(Long jobId) {
        SyncJob job = syncJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            log.warn("Không tìm thấy SyncJob id={}", jobId);
            return;
        }

        ProviderConnection connection = transactionTemplate.execute(status -> {
            SyncJob managed = syncJobRepository.findById(jobId).orElseThrow();
            managed.setStatus(SyncJobStatus.RUNNING);
            managed.setStartedAt(OffsetDateTime.now());
            syncJobRepository.save(managed);
            ProviderConnection conn = managed.getConnection();
            // Khởi tạo các thuộc tính cần thiết của connection trong transaction
            conn.getProviderType();
            conn.getRootPath();
            conn.getCredentialsRef();
            return conn;
        });

        StorageConnector connector = connectorFactory.getConnector(connection.getProviderType());
        Set<String> seenSourceIds = new HashSet<>();
        Set<String> visitedFolders = new HashSet<>();
        Deque<String> folderQueue = new ArrayDeque<>();
        folderQueue.add(""); // "" đại diện cho thư mục gốc (root)

        int scanned = 0;
        int indexed = 0;
        int failed = 0;
        boolean rootScanFailed = false;

        try {
            while (!folderQueue.isEmpty()) {
                String currentParent = folderQueue.poll();
                String parentArg = StringUtils.hasText(currentParent) ? currentParent : null;

                List<FileRecord> entries;
                try {
                    entries = connector.listFiles(connection, parentArg);
                } catch (Exception e) {
                    if (parentArg == null) {
                        rootScanFailed = true;
                        throw e;
                    }
                    failed++;
                    recordError(jobId, currentParent, "FOLDER_LIST_ERROR", e.getMessage());
                    continue;
                }

                for (FileRecord entry : entries) {
                    scanned++;
                    seenSourceIds.add(entry.getSourceFileId());

                    if (Boolean.TRUE.equals(entry.getIsDirectory()) && visitedFolders.add(entry.getSourceFileId())) {
                        folderQueue.add(entry.getSourceFileId());
                    }

                    try {
                        boolean didIndex = processSingleEntry(connection, connector, entry);
                        if (didIndex) {
                            indexed++;
                        }
                    } catch (Exception e) {
                        failed++;
                        log.warn("Lỗi indexing file {} (jobId={}): {}", entry.getSourceFileId(), jobId, e.getMessage());
                        recordError(jobId, entry.getSourceFileId(), "INDEX_ERROR", e.getMessage());
                    }
                }

                updateProgress(jobId, scanned, indexed, failed);
            }

            if (!rootScanFailed) {
                reconcileDeletedFiles(connection.getId(), seenSourceIds);
            }

            final int finalScanned = scanned;
            final int finalIndexed = indexed;
            final int finalFailed = failed;
            transactionTemplate.executeWithoutResult(status -> {
                SyncJob managed = syncJobRepository.findById(jobId).orElseThrow();
                managed.setScannedCount(finalScanned);
                managed.setIndexedCount(finalIndexed);
                managed.setFailedCount(finalFailed);
                managed.setStatus(SyncJobStatus.COMPLETED);
                managed.setCompletedAt(OffsetDateTime.now());
                syncJobRepository.save(managed);
            });
            log.info("Hoàn thành SyncJob id={}: scanned={}, indexed={}, failed={}", jobId, scanned, indexed, failed);
        } catch (Exception fatal) {
            log.error("SyncJob id={} thất bại toàn cục: {}", jobId, fatal.getMessage(), fatal);
            recordError(jobId, "ROOT", "SYNC_FATAL", fatal.getMessage());
            final int finalScanned = scanned;
            final int finalIndexed = indexed;
            final int finalFailed = failed + 1;
            transactionTemplate.executeWithoutResult(status -> {
                SyncJob managed = syncJobRepository.findById(jobId).orElseThrow();
                managed.setScannedCount(finalScanned);
                managed.setIndexedCount(finalIndexed);
                managed.setFailedCount(finalFailed);
                managed.setStatus(SyncJobStatus.FAILED);
                managed.setCompletedAt(OffsetDateTime.now());
                syncJobRepository.save(managed);
            });
        }
    }

    private boolean processSingleEntry(ProviderConnection connection, StorageConnector connector, FileRecord scanned) throws Exception {
        FileRecord savedRecord = transactionTemplate.execute(status -> upsertFileRecord(connection, scanned));
        if (savedRecord == null || Boolean.TRUE.equals(savedRecord.getIsDirectory())) {
            return false;
        }
        if (textExtractor.isSupported(savedRecord.getName(), savedRecord.getMimeType())) {
            return indexText(connection, connector, savedRecord);
        }
        if (isSupportedImage(savedRecord.getName(), savedRecord.getMimeType())) {
            return indexImageEmbedding(connection, connector, savedRecord);
        }
        return false;
    }

    private boolean indexText(ProviderConnection connection, StorageConnector connector, FileRecord savedRecord) throws Exception {
        if (isIndexUpToDate(savedRecord.getId(), IndexKind.TEXT, savedRecord.getModifiedAt())) {
            return false;
        }
        Resource resource = connector.getFileContent(connection, savedRecord);
        String extractedText;
        try (InputStream is = resource.getInputStream()) {
            extractedText = textExtractor.extract(is, savedRecord.getName(), savedRecord.getMimeType());
        }

        transactionTemplate.executeWithoutResult(status -> {
            ContentIndex index = contentIndexRepository
                .findByFileRecordIdAndIndexKind(savedRecord.getId(), IndexKind.TEXT)
                .orElseGet(() -> ContentIndex.builder()
                    .fileRecord(savedRecord)
                    .indexKind(IndexKind.TEXT)
                    .build());
            index.setExtractedText(extractedText);
            index.setIndexedAt(OffsetDateTime.now());
            contentIndexRepository.save(index);
        });
        return true;
    }

    private boolean indexImageEmbedding(ProviderConnection connection, StorageConnector connector, FileRecord savedRecord) throws Exception {
        if (isIndexUpToDate(savedRecord.getId(), IndexKind.IMAGE_EMBEDDING, savedRecord.getModifiedAt())) {
            return false;
        }
        Resource resource = connector.getFileContent(connection, savedRecord);
        byte[] imageBytes;
        try (InputStream is = resource.getInputStream()) {
            imageBytes = is.readAllBytes();
        }
        MlWorkerClient.EmbeddingResult result = mlWorkerClient.embedImage(
            imageBytes, savedRecord.getName(), savedRecord.getMimeType()
        );
        transactionTemplate.executeWithoutResult(status ->
            vectorIndexRepository.upsertImageEmbedding(
                savedRecord.getId(), result.vector(), result.modelVersion(), result.dimension()
            )
        );
        return true;
    }

    private boolean isIndexUpToDate(Long fileId, IndexKind kind, OffsetDateTime modifiedAt) {
        Optional<ContentIndex> existingIdx = contentIndexRepository.findByFileRecordIdAndIndexKind(fileId, kind);
        return existingIdx.isPresent()
            && modifiedAt != null
            && existingIdx.get().getIndexedAt() != null
            && !modifiedAt.isAfter(existingIdx.get().getIndexedAt());
    }

    private boolean isSupportedImage(String fileName, String mimeType) {
        if (StringUtils.hasText(mimeType)) {
            String lower = mimeType.toLowerCase();
            if (lower.equals("image/jpeg") || lower.equals("image/jpg")
                || lower.equals("image/png") || lower.equals("image/webp")) {
                return true;
            }
        }
        if (!StringUtils.hasText(fileName)) {
            return false;
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return false;
        }
        return IMAGE_EXTENSIONS.contains(fileName.substring(dot + 1).toLowerCase());
    }

    private FileRecord upsertFileRecord(ProviderConnection connection, FileRecord scanned) {
        return fileRecordRepository.findByConnectionIdAndSourceFileId(connection.getId(), scanned.getSourceFileId())
            .map(existing -> {
                existing.setSourceParentId(scanned.getSourceParentId());
                existing.setName(scanned.getName());
                existing.setMimeType(scanned.getMimeType());
                existing.setSizeBytes(scanned.getSizeBytes());
                existing.setPathOrUrl(scanned.getPathOrUrl());
                existing.setModifiedAt(scanned.getModifiedAt());
                existing.setIsDirectory(scanned.getIsDirectory());
                existing.setDeleted(false);
                return fileRecordRepository.save(existing);
            })
            .orElseGet(() -> {
                scanned.setConnection(connection);
                return fileRecordRepository.save(scanned);
            });
    }

    private void reconcileDeletedFiles(Long connectionId, Set<String> seenSourceIds) {
        transactionTemplate.executeWithoutResult(status -> {
            List<FileRecord> existing = fileRecordRepository.findByConnectionIdAndDeletedFalse(connectionId);
            for (FileRecord record : existing) {
                if (!seenSourceIds.contains(record.getSourceFileId())) {
                    record.setDeleted(true);
                    fileRecordRepository.save(record);
                    contentIndexRepository.deleteByFileRecordId(record.getId());
                }
            }
        });
    }

    private void updateProgress(Long jobId, int scanned, int indexed, int failed) {
        transactionTemplate.executeWithoutResult(status -> {
            syncJobRepository.findById(jobId).ifPresent(managed -> {
                managed.setScannedCount(scanned);
                managed.setIndexedCount(indexed);
                managed.setFailedCount(failed);
                syncJobRepository.save(managed);
            });
        });
    }

    private void recordError(Long jobId, String sourceFileId, String code, String message) {
        transactionTemplate.executeWithoutResult(status -> {
            syncJobRepository.findById(jobId).ifPresent(managed -> {
                IndexError err = IndexError.builder()
                    .syncJob(managed)
                    .sourceFileId(sourceFileId != null ? sourceFileId : "UNKNOWN")
                    .errorCode(code)
                    .errorMessage(message != null ? message : "Unknown error")
                    .build();
                indexErrorRepository.save(err);
            });
        });
    }
}
