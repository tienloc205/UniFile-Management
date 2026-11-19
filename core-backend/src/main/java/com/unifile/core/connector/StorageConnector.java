package com.unifile.core.connector;

import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * StorageConnector interface: Chuẩn hóa toàn bộ thao tác truy cập file đa nguồn.
 * Mỗi provider (Local, Google Drive) sẽ triển khai interface này.
 */
public interface StorageConnector {

    /**
     * Khởi tạo và kiểm tra kết nối với provider.
     */
    void validateConnection(ProviderConnection connection);

    /**
     * Lấy capabilities mà provider này hỗ trợ (upload, rename, delete, v.v.).
     */
    Map<String, Object> getCapabilities();

    /**
     * Liệt kê file và thư mục theo parent ID (hoặc root nếu parentId = null).
     */
    List<FileRecord> listFiles(ProviderConnection connection, String sourceParentId);

    /**
     * Đọc nội dung file dạng Stream / Resource để download.
     */
    Resource getFileContent(ProviderConnection connection, FileRecord fileRecord);

    /**
     * Tải file lên provider.
     */
    FileRecord uploadFile(ProviderConnection connection, String sourceParentId, MultipartFile file);

    /**
     * Đổi tên file.
     */
    FileRecord renameFile(ProviderConnection connection, FileRecord fileRecord, String newName);

    /**
     * Xóa file hoặc chuyển vào thùng rác.
     */
    void deleteFile(ProviderConnection connection, FileRecord fileRecord);
}
