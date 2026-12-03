package com.unifile.core.connector;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.service.GoogleOAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class GoogleDriveConnectorTest {

    @Mock
    private GoogleOAuthService oAuthService;

    private GoogleDriveConnector connector;
    private ProviderConnection mockConnection;

    @BeforeEach
    void setUp() {
        connector = new GoogleDriveConnector(oAuthService, new ObjectMapper());

        mockConnection = ProviderConnection.builder()
            .id(99L)
            .providerType(ProviderType.GOOGLE_DRIVE)
            .displayName("Google Drive Mock")
            .credentialsRef("{\"isMock\":true}")
            .build();
    }

    @Test
    void testValidateConnection_MockMode() {
        assertDoesNotThrow(() -> connector.validateConnection(mockConnection));
    }

    @Test
    void testListFiles_MockMode() {
        List<FileRecord> files = connector.getListFiles(mockConnection, null);
        assertNotNull(files);
        assertFalse(files.isEmpty());
        assertTrue(files.stream().anyMatch(f -> f.getName().contains("SRS_UniFile_Management")));
    }

    @Test
    void testUploadAndGetContent_MockMode() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file", 
            "test-gdrive-doc.txt", 
            "text/plain", 
            "Hello Google Drive".getBytes()
        );

        FileRecord uploaded = connector.uploadFile(mockConnection, "root", file);
        assertNotNull(uploaded);
        assertEquals("test-gdrive-doc.txt", uploaded.getName());

        Resource content = connector.getFileContent(mockConnection, uploaded);
        assertNotNull(content);
        assertEquals(18, content.contentLength());
    }

    @Test
    void testRenameAndDelete_MockMode() {
        List<FileRecord> initialFiles = connector.getListFiles(mockConnection, null);
        FileRecord target = initialFiles.get(0);
        String oldName = target.getName();

        FileRecord renamed = connector.renameFile(mockConnection, target, "Renamed_" + oldName);
        assertEquals("Renamed_" + oldName, renamed.getName());

        connector.deleteFile(mockConnection, renamed);
        List<FileRecord> afterDelete = connector.getListFiles(mockConnection, null);
        assertFalse(afterDelete.stream().anyMatch(f -> f.getSourceFileId().equals(target.getSourceFileId())));
    }
}
