package com.unifile.core.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unifile.core.constant.GoogleDriveConstants;
import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.exception.UnifileException;
import com.unifile.core.service.GoogleOAuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Component("GOOGLE_DRIVE")
@Slf4j
public class GoogleDriveConnector implements StorageConnector {

    private final GoogleOAuthService oAuthService;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Autowired
    public GoogleDriveConnector(
        GoogleOAuthService oAuthService,
        ObjectMapper objectMapper,
        RestClient.Builder restClientBuilder
    ) {
        this.oAuthService = oAuthService;
        this.objectMapper = objectMapper;
        this.restClient = restClientBuilder.build();
    }

    public GoogleDriveConnector(GoogleOAuthService oAuthService, ObjectMapper objectMapper) {
        this(oAuthService, objectMapper, RestClient.builder());
    }

    // Bộ nhớ đệm dành riêng cho kịch bản Demo / Mock (khi chưa cấu hình GCP credentials)
    private final Map<String, List<FileRecord>> mockFilesByConnection = new ConcurrentHashMap<>();
    private final Map<String, byte[]> mockFileContents = new ConcurrentHashMap<>();

    @Override
    public void validateConnection(ProviderConnection connection) {
        if (isMockConnection(connection)) {
            log.info("Xác thực kết nối Google Drive (Chế độ Demo/Mock)");
            initMockDataIfNeeded(connection);
            return;
        }

        String token = oAuthService.getValidAccessToken(connection);
        if (!StringUtils.hasText(token)) {
            throw UnifileException.validationError("Không thể lấy token xác thực Google Drive");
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
        if (isMockConnection(connection)) {
            return listMockFiles(connection, sourceParentId);
        }

        String token = oAuthService.getValidAccessToken(connection);

        String query;
        if (!StringUtils.hasText(sourceParentId) || "root".equalsIgnoreCase(sourceParentId)) {
            query = "'root' in parents and trashed = false";
        } else {
            query = "'" + sourceParentId + "' in parents and trashed = false";
        }

        try {
            String jsonResp = restClient.get()
                .uri(GoogleDriveConstants.DRIVE_API_FILES + "?q={q}&fields=files(id,name,mimeType,size,modifiedTime,parents,webViewLink)&pageSize=100", query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(String.class);

            JsonNode root = objectMapper.readTree(jsonResp);
            JsonNode filesNode = root.path("files");
            List<FileRecord> records = new ArrayList<>();

            if (filesNode.isArray()) {
                for (JsonNode item : filesNode) {
                    records.add(mapJsonToFileRecord(connection, item, sourceParentId));
                }
            }

            log.info("Google Drive listFiles: {} tệp được tải cho connection id={}", records.size(), connection.getId());
            return records;
        } catch (Exception e) {
            log.error("Lỗi khi gọi Google Drive API listFiles: {}", e.getMessage(), e);
            throw UnifileException.internalError("Lỗi kết nối Google Drive: " + e.getMessage());
        }
    }

    @Override
    public Resource getFileContent(ProviderConnection connection, FileRecord fileRecord) {
        if (isMockConnection(connection)) {
            byte[] content = mockFileContents.getOrDefault(
                fileRecord.getSourceFileId(), 
                ("Nội dung tệp mẫu của Google Drive: " + fileRecord.getName()).getBytes(StandardCharsets.UTF_8)
            );
            return new ByteArrayResource(content);
        }

        String token = oAuthService.getValidAccessToken(connection);

        String mimeType = fileRecord.getMimeType();
        String downloadUrl;
        // Xử lý tệp định dạng riêng của Google (Google Docs, Sheets, Slides) bằng cách export sang PDF
        if (mimeType != null && mimeType.startsWith("application/vnd.google-apps.")) {
            downloadUrl = GoogleDriveConstants.DRIVE_API_FILES + "/" + fileRecord.getSourceFileId() + "/export?mimeType=application/pdf";
        } else {
            downloadUrl = GoogleDriveConstants.DRIVE_API_FILES + "/" + fileRecord.getSourceFileId() + "?alt=media";
        }

        try {
            byte[] bytes = restClient.get()
                .uri(downloadUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .body(byte[].class);

            if (bytes == null) {
                bytes = new byte[0];
            }
            return new ByteArrayResource(bytes);
        } catch (Exception e) {
            log.error("Lỗi khi tải tệp từ Google Drive id={}: {}", fileRecord.getSourceFileId(), e.getMessage());
            throw UnifileException.internalError("Không thể tải nội dung tệp từ Google Drive: " + e.getMessage());
        }
    }

    @Override
    public FileRecord uploadFile(ProviderConnection connection, String sourceParentId, MultipartFile file) {
        if (isMockConnection(connection)) {
            return uploadMockFile(connection, sourceParentId, file);
        }

        String token = oAuthService.getValidAccessToken(connection);
        String parent = StringUtils.hasText(sourceParentId) ? sourceParentId : "root";

        try {
            // Chuẩn bị Multipart Related payload cho Google Drive upload
            String boundary = "-------UnifileBoundary" + System.currentTimeMillis();
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("name", file.getOriginalFilename());
            metadata.put("parents", List.of(parent));

            String metadataJson = objectMapper.writeValueAsString(metadata);
            String fileContentType = StringUtils.hasText(file.getContentType()) 
                ? file.getContentType() 
                : MediaType.APPLICATION_OCTET_STREAM_VALUE;

            StringBuilder bodyBuilder = new StringBuilder();
            bodyBuilder.append("--").append(boundary).append("\r\n");
            bodyBuilder.append("Content-Type: application/json; charset=UTF-8\r\n\r\n");
            bodyBuilder.append(metadataJson).append("\r\n");
            bodyBuilder.append("--").append(boundary).append("\r\n");
            bodyBuilder.append("Content-Type: ").append(fileContentType).append("\r\n\r\n");

            byte[] part1 = bodyBuilder.toString().getBytes(StandardCharsets.UTF_8);
            byte[] fileBytes = file.getBytes();
            byte[] part3 = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

            byte[] fullPayload = new byte[part1.length + fileBytes.length + part3.length];
            System.arraycopy(part1, 0, fullPayload, 0, part1.length);
            System.arraycopy(fileBytes, 0, fullPayload, part1.length, fileBytes.length);
            System.arraycopy(part3, 0, fullPayload, part1.length + fileBytes.length, part3.length);

            String response = restClient.post()
                .uri(GoogleDriveConstants.DRIVE_API_UPLOAD)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.CONTENT_TYPE, "multipart/related; boundary=" + boundary)
                .body(fullPayload)
                .retrieve()
                .body(String.class);

            JsonNode uploadedNode = objectMapper.readTree(response);
            String driveId = uploadedNode.path("id").asText();
            String name = uploadedNode.path("name").asText(file.getOriginalFilename());
            String mime = uploadedNode.path("mimeType").asText(fileContentType);

            return FileRecord.builder()
                .connection(connection)
                .sourceFileId(driveId)
                .sourceParentId(parent)
                .name(name)
                .mimeType(mime)
                .sizeBytes(file.getSize())
                .pathOrUrl("https://drive.google.com/file/d/" + driveId)
                .modifiedAt(OffsetDateTime.now())
                .isDirectory(false)
                .deleted(false)
                .build();
        } catch (Exception e) {
            log.error("Lỗi khi tải tệp lên Google Drive: {}", e.getMessage(), e);
            throw UnifileException.internalError("Tải tệp lên Google Drive thất bại: " + e.getMessage());
        }
    }

    @Override
    public FileRecord renameFile(ProviderConnection connection, FileRecord fileRecord, String newName) {
        if (isMockConnection(connection)) {
            fileRecord.setName(newName);
            fileRecord.setModifiedAt(OffsetDateTime.now());
            return fileRecord;
        }

        String token = oAuthService.getValidAccessToken(connection);

        try {
            Map<String, String> body = Map.of("name", newName);
            String response = restClient.patch()
                .uri(GoogleDriveConstants.DRIVE_API_FILES + "/" + fileRecord.getSourceFileId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

            JsonNode node = objectMapper.readTree(response);
            fileRecord.setName(node.path("name").asText(newName));
            fileRecord.setModifiedAt(OffsetDateTime.now());
            return fileRecord;
        } catch (Exception e) {
            log.error("Lỗi khi đổi tên file trên Google Drive: {}", e.getMessage(), e);
            throw UnifileException.internalError("Đổi tên trên Google Drive thất bại: " + e.getMessage());
        }
    }

    @Override
    public void deleteFile(ProviderConnection connection, FileRecord fileRecord) {
        if (isMockConnection(connection)) {
            List<FileRecord> list = mockFilesByConnection.getOrDefault(String.valueOf(connection.getId()), new ArrayList<>());
            list.removeIf(f -> f.getSourceFileId().equals(fileRecord.getSourceFileId()));
            mockFileContents.remove(fileRecord.getSourceFileId());
            return;
        }

        String token = oAuthService.getValidAccessToken(connection);

        try {
            restClient.delete()
                .uri(GoogleDriveConstants.DRIVE_API_FILES + "/" + fileRecord.getSourceFileId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .retrieve()
                .toBodilessEntity();
            log.info("Đã xóa tệp trên Google Drive id={}", fileRecord.getSourceFileId());
        } catch (Exception e) {
            log.error("Lỗi khi xóa tệp trên Google Drive: {}", e.getMessage(), e);
            throw UnifileException.internalError("Xóa tệp trên Google Drive thất bại: " + e.getMessage());
        }
    }

    private FileRecord mapJsonToFileRecord(ProviderConnection connection, JsonNode node, String currentParentId) {
        String id = node.path("id").asText();
        String name = node.path("name").asText();
        String mimeType = node.path("mimeType").asText("");
        boolean isDir = GoogleDriveConstants.FOLDER_MIME.equalsIgnoreCase(mimeType);

        Long size = null;
        if (!isDir && node.has("size")) {
            try {
                size = node.path("size").asLong();
            } catch (Exception ignored) {}
        }

        OffsetDateTime modifiedAt = OffsetDateTime.now();
        if (node.has("modifiedTime")) {
            try {
                modifiedAt = OffsetDateTime.parse(node.path("modifiedTime").asText());
            } catch (Exception ignored) {}
        }

        String webLink = node.path("webViewLink").asText("https://drive.google.com/file/d/" + id);

        return FileRecord.builder()
            .connection(connection)
            .sourceFileId(id)
            .sourceParentId(currentParentId)
            .name(name)
            .mimeType(mimeType)
            .sizeBytes(size)
            .pathOrUrl(webLink)
            .modifiedAt(modifiedAt)
            .isDirectory(isDir)
            .deleted(false)
            .build();
    }

    private boolean isMockConnection(ProviderConnection connection) {
        String creds = connection.getCredentialsRef();
        return StringUtils.hasText(creds) && creds.contains("\"isMock\":true");
    }

    private void initMockDataIfNeeded(ProviderConnection connection) {
        String key = String.valueOf(connection.getId());
        if (!mockFilesByConnection.containsKey(key)) {
            List<FileRecord> samples = new ArrayList<>();
            samples.add(FileRecord.builder()
                .connection(connection)
                .sourceFileId("gdrive-folder-001")
                .name("Tai_lieu_Do_an")
                .mimeType(GoogleDriveConstants.FOLDER_MIME)
                .isDirectory(true)
                .modifiedAt(OffsetDateTime.now().minusDays(2))
                .pathOrUrl("https://drive.google.com/drive/folders/gdrive-folder-001")
                .deleted(false)
                .build());

            samples.add(FileRecord.builder()
                .connection(connection)
                .sourceFileId("gdrive-file-002")
                .name("SRS_UniFile_Management_v1.1.pdf")
                .mimeType("application/pdf")
                .sizeBytes(1_240_500L)
                .isDirectory(false)
                .modifiedAt(OffsetDateTime.now().minusDays(1))
                .pathOrUrl("https://drive.google.com/file/d/gdrive-file-002")
                .deleted(false)
                .build());

            samples.add(FileRecord.builder()
                .connection(connection)
                .sourceFileId("gdrive-file-003")
                .name("Kien_truc_he_thong.png")
                .mimeType("image/png")
                .sizeBytes(845_200L)
                .isDirectory(false)
                .modifiedAt(OffsetDateTime.now().minusHours(5))
                .pathOrUrl("https://drive.google.com/file/d/gdrive-file-003")
                .deleted(false)
                .build());

            mockFilesByConnection.put(key, samples);
        }
    }

    private List<FileRecord> listMockFiles(ProviderConnection connection, String sourceParentId) {
        initMockDataIfNeeded(connection);
        List<FileRecord> all = mockFilesByConnection.getOrDefault(String.valueOf(connection.getId()), Collections.emptyList());
        if (!StringUtils.hasText(sourceParentId) || "root".equalsIgnoreCase(sourceParentId)) {
            return all.stream().filter(f -> f.getSourceParentId() == null || "root".equalsIgnoreCase(f.getSourceParentId())).toList();
        }
        return all.stream().filter(f -> sourceParentId.equalsIgnoreCase(f.getSourceParentId())).toList();
    }

    private FileRecord uploadMockFile(ProviderConnection connection, String sourceParentId, MultipartFile file) {
        initMockDataIfNeeded(connection);
        String mockId = "gdrive-" + UUID.randomUUID().toString().substring(0, 8);
        FileRecord newRecord = FileRecord.builder()
            .connection(connection)
            .sourceFileId(mockId)
            .sourceParentId(sourceParentId)
            .name(file.getOriginalFilename())
            .mimeType(file.getContentType())
            .sizeBytes(file.getSize())
            .isDirectory(false)
            .pathOrUrl("https://drive.google.com/file/d/" + mockId)
            .modifiedAt(OffsetDateTime.now())
            .deleted(false)
            .build();

        try {
            mockFileContents.put(mockId, file.getBytes());
        } catch (Exception ignored) {}

        mockFilesByConnection.computeIfAbsent(String.valueOf(connection.getId()), k -> new ArrayList<>()).add(newRecord);
        return newRecord;
    }
}
