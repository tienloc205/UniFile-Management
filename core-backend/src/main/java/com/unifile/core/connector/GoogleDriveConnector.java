package com.unifile.core.connector;

import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.exception.UnifileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * GoogleDriveConnector: Stub implementation for Google Drive.
 * According to planning, Google Drive OAuth integration will be fully implemented in W3+.
 */
@Component("GOOGLE_DRIVE")
@Slf4j
public class GoogleDriveConnector implements StorageConnector {

    @Override
    public void validateConnection(ProviderConnection connection) {
        log.info("Google Drive connection validation stub - will verify OAuth token in W3+");
    }

    @Override
    public Map<String, Object> getCapabilities() {
        return Map.of(
            "canUpload", true,
            "canDownload", true,
            "canRename", true,
            "canDelete", true,
            "canStream", true
        );
    }

    @Override
    public List<FileRecord> listFiles(ProviderConnection connection, String sourceParentId) {
        log.info("Google Drive listFiles stub called");
        return Collections.emptyList();
    }

    @Override
    public Resource getFileContent(ProviderConnection connection, FileRecord fileRecord) {
        throw UnifileException.unsupportedOperation("Google Drive download sẽ khả dụng sau khi hoàn tất tích hợp OAuth trong W3+");
    }

    @Override
    public FileRecord uploadFile(ProviderConnection connection, String sourceParentId, MultipartFile file) {
        throw UnifileException.unsupportedOperation("Google Drive upload sẽ khả dụng sau khi hoàn tất tích hợp OAuth trong W3+");
    }

    @Override
    public FileRecord renameFile(ProviderConnection connection, FileRecord fileRecord, String newName) {
        throw UnifileException.unsupportedOperation("Google Drive rename sẽ khả dụng sau khi hoàn tất tích hợp OAuth trong W3+");
    }

    @Override
    public void deleteFile(ProviderConnection connection, FileRecord fileRecord) {
        throw UnifileException.unsupportedOperation("Google Drive delete sẽ khả dụng sau khi hoàn tất tích hợp OAuth trong W3+");
    }
}
