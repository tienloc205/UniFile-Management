package com.unifile.core.service;

import com.unifile.core.connector.StorageConnector;
import com.unifile.core.connector.StorageConnectorFactory;
import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.dto.FileDtos;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.repository.FileRecordRepository;
import com.unifile.core.repository.ProviderConnectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.unifile.core.domain.entity.ContentIndex;
import com.unifile.core.domain.enums.IndexKind;
import com.unifile.core.repository.ContentIndexRepository;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileService {

    private final FileRecordRepository fileRecordRepository;
    private final ProviderConnectionRepository connectionRepository;
    private final StorageConnectorFactory connectorFactory;
    private final ContentIndexRepository contentIndexRepository;
    private final TextExtractor textExtractor;

    @Value("${storage.local.enabled:true}")
    private boolean localStorageEnabled = true;

    @Transactional
    public List<FileDtos.FileItemResponse> listFiles(Long userId, Long connectionId, String parentFolderId) {
        ProviderConnection conn = connectionRepository.findByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));
        ensureProviderEnabled(conn);

        StorageConnector connector = connectorFactory.getConnector(conn.getProviderType());
        List<FileRecord> scannedFiles = connector.getListFiles(conn, parentFolderId);

        // Đồng bộ các file record vào DB để quản lý ID nội bộ (Long PK)
        for (FileRecord scanned : scannedFiles) {
            fileRecordRepository.findByConnectionIdAndSourceFileId(conn.getId(), scanned.getSourceFileId())
                .ifPresentOrElse(
                    existing -> {
                        existing.setName(scanned.getName());
                        existing.setSizeBytes(scanned.getSizeBytes());
                        existing.setModifiedAt(scanned.getModifiedAt());
                        existing.setPathOrUrl(scanned.getPathOrUrl());
                        existing.setDeleted(false);
                        fileRecordRepository.save(existing);
                        scanned.setId(existing.getId());
                    },
                    () -> {
                        FileRecord saved = fileRecordRepository.save(scanned);
                        scanned.setId(saved.getId());
                    }
                );
        }

        return scannedFiles.stream().map(this::mapToDto).toList();
    }

    @Transactional(readOnly = true)
    public FileDtos.FileItemResponse getFileMetadata(Long userId, Long fileId) {
        FileRecord file = getFileAndCheckAccess(userId, fileId);
        return mapToDto(file);
    }

    @Transactional(readOnly = true)
    public Resource downloadFileContent(Long userId, Long fileId) {
        FileRecord file = getFileAndCheckAccess(userId, fileId);
        StorageConnector connector = connectorFactory.getConnector(file.getConnection().getProviderType());
        return connector.getFileContent(file.getConnection(), file);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> extractFileText(Long userId, Long fileId, int maxChars) {
        FileRecord file = getFileAndCheckAccess(userId, fileId);
        if (Boolean.TRUE.equals(file.getIsDirectory())) {
            throw UnifileException.validationError("Không thể đọc nội dung văn bản của thư mục");
        }
        int boundedMax = Math.max(1, Math.min(maxChars, 50_000));

        String text = contentIndexRepository
            .findByFileRecordIdAndIndexKind(fileId, IndexKind.TEXT)
            .map(ContentIndex::getExtractedText)
            .orElse(null);

        String source = "index";
        if (text == null) {
            if (!textExtractor.isSupported(file.getName(), file.getMimeType())) {
                throw UnifileException.unsupportedOperation("Định dạng tệp không hỗ trợ đọc văn bản trực tiếp: " + file.getMimeType());
            }
            StorageConnector connector = connectorFactory.getConnector(file.getConnection().getProviderType());
            Resource resource = connector.getFileContent(file.getConnection(), file);
            try (InputStream is = resource.getInputStream()) {
                text = textExtractor.extract(is, file.getName(), file.getMimeType());
                source = "live_extract";
            } catch (Exception e) {
                throw UnifileException.internalError("Không thể trích xuất văn bản từ tệp: " + e.getMessage());
            }
        }

        boolean truncated = text.length() > boundedMax;
        String content = truncated ? text.substring(0, boundedMax) : text;
        return Map.of(
            "file_id", file.getId(),
            "name", file.getName(),
            "source", source,
            "content", content,
            "truncated", truncated
        );
    }

    @Transactional
    public FileDtos.FileItemResponse uploadFile(Long userId, Long connectionId, String parentFolderId, MultipartFile multipartFile) {
        ProviderConnection conn = connectionRepository.findByIdAndUserId(connectionId, userId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy kết nối provider: " + connectionId));
        ensureProviderEnabled(conn);

        StorageConnector connector = connectorFactory.getConnector(conn.getProviderType());
        FileRecord uploadedRecord = connector.uploadFile(conn, parentFolderId, multipartFile);

        // Lưu bản ghi vào database
        FileRecord saved = fileRecordRepository.findByConnectionIdAndSourceFileId(conn.getId(), uploadedRecord.getSourceFileId())
            .map(existing -> {
                existing.setSizeBytes(uploadedRecord.getSizeBytes());
                existing.setModifiedAt(uploadedRecord.getModifiedAt());
                existing.setDeleted(false);
                return fileRecordRepository.save(existing);
            })
            .orElseGet(() -> fileRecordRepository.save(uploadedRecord));

        log.info("Uploaded file: id={}, name={}", saved.getId(), saved.getName());
        return mapToDto(saved);
    }

    @Transactional
    public FileDtos.FileItemResponse renameFile(Long userId, Long fileId, String newName) {
        if (!StringUtils.hasText(newName)) {
            throw UnifileException.validationError("Tên file mới không được để trống");
        }

        FileRecord file = getFileAndCheckAccess(userId, fileId);
        StorageConnector connector = connectorFactory.getConnector(file.getConnection().getProviderType());

        FileRecord updated = connector.renameFile(file.getConnection(), file, newName);
        FileRecord saved = fileRecordRepository.save(updated);

        log.info("Renamed file: id={}, newName={}", saved.getId(), saved.getName());
        return mapToDto(saved);
    }

    @Transactional
    public void deleteFile(Long userId, Long fileId, Boolean confirm) {
        if (confirm == null || !confirm) {
            throw UnifileException.validationError("Hành động xóa yêu cầu người dùng xác nhận rõ ràng (confirm=true)");
        }

        FileRecord file = getFileAndCheckAccess(userId, fileId);
        StorageConnector connector = connectorFactory.getConnector(file.getConnection().getProviderType());

        // Xóa vật lý hoặc move to trash tại connector
        connector.deleteFile(file.getConnection(), file);

        // Soft-delete trong database để duy trì audit logs
        file.setDeleted(true);
        fileRecordRepository.save(file);

        log.info("Deleted file: id={}, name={}", file.getId(), file.getName());
    }

    public FileRecord getFileAndCheckAccess(Long userId, Long fileId) {
        FileRecord file = fileRecordRepository.findById(fileId)
            .orElseThrow(() -> UnifileException.notFound("Không tìm thấy file: " + fileId));

        if (!file.getConnection().getUser().getId().equals(userId)) {
            throw UnifileException.accessDenied("Bạn không có quyền truy cập file này");
        }
        ensureProviderEnabled(file.getConnection());

        return file;
    }

    private void ensureProviderEnabled(ProviderConnection conn) {
        if (!localStorageEnabled && conn.getProviderType() == ProviderType.LOCAL) {
            throw UnifileException.unsupportedOperation("Local Storage đã bị tắt trên máy chủ này (chế độ Cloud-only).");
        }
    }

    private FileDtos.FileItemResponse mapToDto(FileRecord entity) {
        return FileDtos.FileItemResponse.builder()
            .id(entity.getId())
            .connectionId(entity.getConnection().getId())
            .providerType(entity.getConnection().getProviderType().name())
            .sourceFileId(entity.getSourceFileId())
            .sourceParentId(entity.getSourceParentId())
            .name(entity.getName())
            .mimeType(entity.getMimeType())
            .sizeBytes(entity.getSizeBytes())
            .pathOrUrl(entity.getPathOrUrl())
            .modifiedAt(entity.getModifiedAt())
            .isDirectory(entity.getIsDirectory())
            .deleted(entity.getDeleted())
            .build();
    }
}
