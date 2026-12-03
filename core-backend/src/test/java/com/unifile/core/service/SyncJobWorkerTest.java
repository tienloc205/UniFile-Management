package com.unifile.core.service;

import com.unifile.core.client.MlWorkerClient;
import com.unifile.core.connector.StorageConnector;
import com.unifile.core.connector.StorageConnectorFactory;
import com.unifile.core.domain.entity.*;
import com.unifile.core.domain.enums.IndexKind;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.domain.enums.SyncJobStatus;
import com.unifile.core.repository.ContentIndexRepository;
import com.unifile.core.repository.FileRecordRepository;
import com.unifile.core.repository.IndexErrorRepository;
import com.unifile.core.repository.SyncJobRepository;
import com.unifile.core.repository.VectorIndexRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncJobWorkerTest {

    @Mock private SyncJobRepository syncJobRepository;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private ContentIndexRepository contentIndexRepository;
    @Mock private IndexErrorRepository indexErrorRepository;
    @Mock private VectorIndexRepository vectorIndexRepository;
    @Mock private StorageConnectorFactory connectorFactory;
    @Mock private StorageConnector storageConnector;
    @Mock private MlWorkerClient mlWorkerClient;

    private SyncJobWorker worker;
    private ProviderConnection connection;
    private SyncJob job;

    @BeforeEach
    void setUp() {
        TransactionTemplate txTemplate = new TransactionTemplate() {
            @Override
            public <T> T execute(TransactionCallback<T> action) {
                return action.doInTransaction(mock(TransactionStatus.class));
            }

            @Override
            public void executeWithoutResult(Consumer<TransactionStatus> action) {
                action.accept(mock(TransactionStatus.class));
            }
        };

        worker = new SyncJobWorker(
            syncJobRepository,
            fileRecordRepository,
            contentIndexRepository,
            indexErrorRepository,
            vectorIndexRepository,
            connectorFactory,
            new TextExtractor(),
            mlWorkerClient,
            txTemplate
        );

        User user = User.builder().id(1L).email("demo@unifile.local").build();
        connection = ProviderConnection.builder()
            .id(10L)
            .user(user)
            .providerType(ProviderType.LOCAL)
            .displayName("Docs")
            .rootPath("D:/docs")
            .status(ProviderStatus.ACTIVE)
            .build();

        job = SyncJob.builder()
            .id(100L)
            .connection(connection)
            .status(SyncJobStatus.QUEUED)
            .build();

        when(syncJobRepository.findById(100L)).thenReturn(Optional.of(job));
        when(connectorFactory.getConnector(ProviderType.LOCAL)).thenReturn(storageConnector);
        when(fileRecordRepository.save(any())).thenAnswer(inv -> {
            FileRecord r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId(Math.abs((long) r.getSourceFileId().hashCode()) + 1);
            }
            return r;
        });
    }

    @Test
    void isolatesPerFileErrorAndReconcilesDeletedFiles() {
        FileRecord okTxt = FileRecord.builder()
            .connection(connection)
            .sourceFileId("a.txt")
            .name("a.txt")
            .mimeType("text/plain")
            .modifiedAt(OffsetDateTime.now())
            .isDirectory(false)
            .build();
        FileRecord brokenPdf = FileRecord.builder()
            .connection(connection)
            .sourceFileId("broken.pdf")
            .name("broken.pdf")
            .mimeType("application/pdf")
            .modifiedAt(OffsetDateTime.now())
            .isDirectory(false)
            .build();

        FileRecord deletedOld = FileRecord.builder()
            .id(999L)
            .connection(connection)
            .sourceFileId("old.txt")
            .name("old.txt")
            .deleted(false)
            .build();

        when(storageConnector.getListFiles(connection, null)).thenReturn(List.of(okTxt, brokenPdf));
        when(fileRecordRepository.findByConnectionIdAndSourceFileId(10L, "a.txt")).thenReturn(Optional.empty());
        when(fileRecordRepository.findByConnectionIdAndSourceFileId(10L, "broken.pdf")).thenReturn(Optional.empty());
        when(contentIndexRepository.findByFileRecordIdAndIndexKind(any(), eq(IndexKind.TEXT)))
            .thenReturn(Optional.empty());

        when(storageConnector.getFileContent(eq(connection), argThat(f -> "a.txt".equals(f.getSourceFileId()))))
            .thenReturn(new ByteArrayResource("Noi dung tai lieu".getBytes(StandardCharsets.UTF_8)));
        when(storageConnector.getFileContent(eq(connection), argThat(f -> "broken.pdf".equals(f.getSourceFileId()))))
            .thenReturn(new ByteArrayResource("corrupt pdf bytes".getBytes(StandardCharsets.UTF_8)));

        when(fileRecordRepository.findByConnectionIdAndDeletedFalse(10L)).thenReturn(List.of(deletedOld));

        worker.executeSync(100L);

        assertEquals(SyncJobStatus.COMPLETED, job.getStatus());
        assertEquals(2, job.getScannedCount());
        assertEquals(1, job.getIndexedCount());
        assertEquals(1, job.getFailedCount());

        verify(indexErrorRepository).save(argThat(err -> "broken.pdf".equals(err.getSourceFileId())));
        verify(contentIndexRepository).save(argThat(idx -> "Noi dung tai lieu".equals(idx.getExtractedText())));
        assertTrue(deletedOld.getDeleted());
        verify(contentIndexRepository).deleteByFileRecordId(999L);
    }

    @Test
    void embedsSupportedImagesViaMlWorkerAndStoresPgVector() {
        FileRecord photo = FileRecord.builder()
            .connection(connection)
            .sourceFileId("pho.jpg")
            .name("pho.jpg")
            .mimeType("image/jpeg")
            .modifiedAt(OffsetDateTime.now())
            .isDirectory(false)
            .build();

        when(storageConnector.getListFiles(connection, null)).thenReturn(List.of(photo));
        when(fileRecordRepository.findByConnectionIdAndSourceFileId(10L, "pho.jpg")).thenReturn(Optional.empty());
        when(contentIndexRepository.findByFileRecordIdAndIndexKind(any(), eq(IndexKind.IMAGE_EMBEDDING)))
            .thenReturn(Optional.empty());
        when(storageConnector.getFileContent(eq(connection), any()))
            .thenReturn(new ByteArrayResource(new byte[]{1, 2, 3, 4}));

        float[] vec = new float[512];
        vec[0] = 0.5f;
        when(mlWorkerClient.embedImage(any(), eq("pho.jpg"), eq("image/jpeg")))
            .thenReturn(new MlWorkerClient.EmbeddingResult(vec, "clip-ViT-B-32", 512));
        when(fileRecordRepository.findByConnectionIdAndDeletedFalse(10L)).thenReturn(List.of());

        worker.executeSync(100L);

        assertEquals(SyncJobStatus.COMPLETED, job.getStatus());
        assertEquals(1, job.getIndexedCount());
        assertEquals(0, job.getFailedCount());
        verify(vectorIndexRepository).upsertImageEmbedding(any(), eq(vec), eq("clip-ViT-B-32"), eq(512));
    }
}
