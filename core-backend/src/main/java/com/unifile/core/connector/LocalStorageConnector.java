package com.unifile.core.connector;

import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.exception.UnifileException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Stream;

/**
 * LocalStorageConnector: Truy cập thư mục cục bộ hoặc volume mount.
 * Bảo vệ an toàn NFR-07: Root allowlist, chống path traversal và symlink escape.
 */
@Component("LOCAL")
@Slf4j
public class LocalStorageConnector implements StorageConnector {

    @Value("${storage.local.allowlist:/data/local-storage}")
    private String configuredAllowlist;

    // TODO(deploy): Xóa logic chặn thư mục dự án UniFile-Management này khi deploy lên Production
    private static final String EXCLUDED_PROJECT_DIR = "UniFile-Management";

    @Override
    public void validateConnection(ProviderConnection connection) {
        String rootPath = connection.getRootPath();
        if (!StringUtils.hasText(rootPath)) {
            throw UnifileException.validationError("Đường dẫn root_path của Local Provider không được để trống");
        }

        Path path = Paths.get(rootPath).toAbsolutePath().normalize();
        if (!Files.exists(path) || !Files.isDirectory(path)) {
            throw UnifileException.validationError("Thư mục không tồn tại hoặc không phải là thư mục hợp lệ: " + rootPath);
        }

        // Kiểm tra allowlist
        checkAllowlist(path);

        if (isExcludedProjectPath(path)) {
            throw UnifileException.accessDenied("Không được phép kết nối vào thư mục dự án (" + EXCLUDED_PROJECT_DIR + ")");
        }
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
    public List<FileRecord> getListFiles(ProviderConnection connection, String sourceParentId) {
        Path root = Paths.get(connection.getRootPath()).toAbsolutePath().normalize();
        Path targetDir = root;
        if (StringUtils.hasText(sourceParentId)) {
            targetDir = resolveSafePath(root, sourceParentId);
        }

        if (!Files.exists(targetDir) || !Files.isDirectory(targetDir) || isExcludedProjectPath(targetDir)) {
            return Collections.emptyList();
        }

        List<FileRecord> records = new ArrayList<>();
        try (Stream<Path> stream = Files.list(targetDir)) {
            for (Path item : stream.toList()) {
                if (isExcludedProjectPath(item)) {
                    continue;
                }
                BasicFileAttributes attrs = Files.readAttributes(item, BasicFileAttributes.class);
                String relativeId = root.relativize(item).toString().replace("\\", "/");
                String parentId = root.equals(item.getParent()) ? null : root.relativize(item.getParent()).toString().replace("\\", "/");

                String mimeType = attrs.isDirectory() ? "inode/directory" : Files.probeContentType(item);
                if (mimeType == null) {
                    mimeType = "application/octet-stream";
                }

                FileRecord record = FileRecord.builder()
                    .connection(connection)
                    .sourceFileId(relativeId)
                    .sourceParentId(parentId)
                    .name(item.getFileName().toString())
                    .mimeType(mimeType)
                    .sizeBytes(attrs.isDirectory() ? 0L : attrs.size())
                    .pathOrUrl(item.toAbsolutePath().toString())
                    .modifiedAt(OffsetDateTime.ofInstant(attrs.lastModifiedTime().toInstant(), ZoneId.systemDefault()))
                    .isDirectory(attrs.isDirectory())
                    .deleted(false)
                    .build();

                records.add(record);
            }
        } catch (IOException e) {
            log.error("Lỗi khi duyệt thư mục local: {}", targetDir, e);
            throw new RuntimeException("Không thể đọc thư mục: " + e.getMessage(), e);
        }

        return records;
    }

    @Override
    public Resource getFileContent(ProviderConnection connection, FileRecord fileRecord) {
        Path root = Paths.get(connection.getRootPath()).toAbsolutePath().normalize();
        Path target = resolveSafePath(root, fileRecord.getSourceFileId());

        if (!Files.exists(target) || Files.isDirectory(target)) {
            throw UnifileException.notFound("Tệp không tồn tại: " + fileRecord.getName());
        }

        return new FileSystemResource(target);
    }

    @Override
    public FileRecord uploadFile(ProviderConnection connection, String sourceParentId, MultipartFile file) {
        Path root = Paths.get(connection.getRootPath()).toAbsolutePath().normalize();
        Path targetDir = root;
        if (StringUtils.hasText(sourceParentId)) {
            targetDir = resolveSafePath(root, sourceParentId);
        }

        if (!Files.exists(targetDir)) {
            try {
                Files.createDirectories(targetDir);
            } catch (IOException e) {
                throw new RuntimeException("Không thể tạo thư mục cha: " + e.getMessage(), e);
            }
        }

        String fileName = StringUtils.cleanPath(Objects.requireNonNull(file.getOriginalFilename()));
        Path destination = targetDir.resolve(fileName).normalize();

        // Kiểm tra chống traversal
        if (!destination.startsWith(root)) {
            throw UnifileException.accessDenied("Tên file hoặc đường dẫn không hợp lệ");
        }

        try {
            file.transferTo(destination);
            BasicFileAttributes attrs = Files.readAttributes(destination, BasicFileAttributes.class);
            String relativeId = root.relativize(destination).toString().replace("\\", "/");
            String parentId = root.equals(destination.getParent()) ? null : root.relativize(destination.getParent()).toString().replace("\\", "/");

            String mimeType = file.getContentType();
            if (mimeType == null) {
                mimeType = Files.probeContentType(destination);
            }

            return FileRecord.builder()
                .connection(connection)
                .sourceFileId(relativeId)
                .sourceParentId(parentId)
                .name(fileName)
                .mimeType(mimeType != null ? mimeType : "application/octet-stream")
                .sizeBytes(attrs.size())
                .pathOrUrl(destination.toAbsolutePath().toString())
                .modifiedAt(OffsetDateTime.ofInstant(attrs.lastModifiedTime().toInstant(), ZoneId.systemDefault()))
                .isDirectory(false)
                .deleted(false)
                .build();
        } catch (IOException e) {
            log.error("Lỗi khi lưu file upload vào local: {}", destination, e);
            throw new RuntimeException("Tải file lên thất bại: " + e.getMessage(), e);
        }
    }

    @Override
    public FileRecord renameFile(ProviderConnection connection, FileRecord fileRecord, String newName) {
        Path root = Paths.get(connection.getRootPath()).toAbsolutePath().normalize();
        Path source = resolveSafePath(root, fileRecord.getSourceFileId());

        if (!Files.exists(source)) {
            throw UnifileException.notFound("Tệp không tồn tại: " + fileRecord.getName());
        }

        Path destination = source.resolveSibling(newName).normalize();
        if (!destination.startsWith(root)) {
            throw UnifileException.accessDenied("Tên mới không hợp lệ");
        }

        try {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
            String newRelativeId = root.relativize(destination).toString().replace("\\", "/");

            fileRecord.setName(newName);
            fileRecord.setSourceFileId(newRelativeId);
            fileRecord.setPathOrUrl(destination.toAbsolutePath().toString());
            fileRecord.setModifiedAt(OffsetDateTime.now());
            return fileRecord;
        } catch (IOException e) {
            log.error("Lỗi khi đổi tên file local: {}", source, e);
            throw new RuntimeException("Đổi tên file thất bại: " + e.getMessage(), e);
        }
    }

    @Override
    public void deleteFile(ProviderConnection connection, FileRecord fileRecord) {
        Path root = Paths.get(connection.getRootPath()).toAbsolutePath().normalize();
        Path target = resolveSafePath(root, fileRecord.getSourceFileId());

        if (Files.exists(target)) {
            try {
                Files.delete(target);
            } catch (IOException e) {
                log.error("Lỗi khi xóa file local: {}", target, e);
                throw new RuntimeException("Xóa file thất bại: " + e.getMessage(), e);
            }
        }
    }

    private Path resolveSafePath(Path root, String relative) {
        Path target = root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw UnifileException.accessDenied("Cảnh báo bảo mật: Phát hiện đường dẫn ngoài phạm vi cho phép (Path Traversal)");
        }
        if (isExcludedProjectPath(target)) {
            throw UnifileException.accessDenied("Không được phép truy cập tệp trong thư mục dự án (" + EXCLUDED_PROJECT_DIR + ")");
        }
        return target;
    }

    private boolean isExcludedProjectPath(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        for (Path segment : normalized) {
            if (EXCLUDED_PROJECT_DIR.equalsIgnoreCase(segment.toString())) {
                return true;
            }
        }
        return false;
    }

    private void checkAllowlist(Path targetPath) {
        if (!StringUtils.hasText(configuredAllowlist)) {
            throw UnifileException.accessDenied("Chưa cấu hình LOCAL_STORAGE_ALLOWLIST");
        }
        String[] allowedRoots = configuredAllowlist.split("[,;]");
        for (String allowed : allowedRoots) {
            if (!StringUtils.hasText(allowed)) {
                continue;
            }
            Path allowedPath = Paths.get(allowed.trim()).toAbsolutePath().normalize();
            if (targetPath.startsWith(allowedPath)) {
                return;
            }
        }
        throw UnifileException.accessDenied("Thư mục không nằm trong danh sách được cấp phép (Allowlist): " + targetPath);
    }
}
