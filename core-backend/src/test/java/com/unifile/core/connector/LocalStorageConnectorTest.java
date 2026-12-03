package com.unifile.core.connector;

import com.unifile.core.domain.entity.FileRecord;
import com.unifile.core.domain.entity.ProviderConnection;
import com.unifile.core.domain.entity.User;
import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import com.unifile.core.exception.UnifileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalStorageConnectorTest {

    private LocalStorageConnector connector;

    @TempDir
    Path tempDir;

    private ProviderConnection connection;

    @BeforeEach
    void setUp() {
        connector = new LocalStorageConnector();
        org.springframework.test.util.ReflectionTestUtils.setField(
            connector, "configuredAllowlist", tempDir.toAbsolutePath().toString()
        );

        User user = User.builder().id(1L).email("test@unifile.local").build();
        connection = ProviderConnection.builder()
            .id(1L)
            .user(user)
            .providerType(ProviderType.LOCAL)
            .displayName("Test Local Storage")
            .rootPath(tempDir.toAbsolutePath().toString())
            .status(ProviderStatus.ACTIVE)
            .build();
    }

    @Test
    void testValidateConnection_Success() {
        assertDoesNotThrow(() -> connector.validateConnection(connection));
    }

    @Test
    void testUploadAndListFiles() throws IOException {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "hello.txt",
            "text/plain",
            "Hello UniFile Local!".getBytes()
        );

        FileRecord uploaded = connector.uploadFile(connection, null, file);
        assertNotNull(uploaded);
        assertEquals("hello.txt", uploaded.getName());
        assertEquals("hello.txt", uploaded.getSourceFileId());

        List<FileRecord> list = connector.getListFiles(connection, null);
        assertEquals(1, list.size());
        assertEquals("hello.txt", list.get(0).getName());
    }

    @Test
    void testRenameFile() throws IOException {
        Path file = tempDir.resolve("original.txt");
        Files.writeString(file, "content");

        FileRecord record = FileRecord.builder()
            .connection(connection)
            .sourceFileId("original.txt")
            .name("original.txt")
            .build();

        FileRecord renamed = connector.renameFile(connection, record, "renamed.txt");
        assertEquals("renamed.txt", renamed.getName());
        assertTrue(Files.exists(tempDir.resolve("renamed.txt")));
        assertFalse(Files.exists(file));
    }

    @Test
    void testDeleteFile() throws IOException {
        Path file = tempDir.resolve("delete_me.txt");
        Files.writeString(file, "to be deleted");

        FileRecord record = FileRecord.builder()
            .connection(connection)
            .sourceFileId("delete_me.txt")
            .name("delete_me.txt")
            .build();

        connector.deleteFile(connection, record);
        assertFalse(Files.exists(file));
    }

    @Test
    void testValidateConnection_OutsideAllowlistRejected() {
        ProviderConnection outside = ProviderConnection.builder()
            .id(2L)
            .providerType(ProviderType.LOCAL)
            .rootPath(tempDir.getParent().toAbsolutePath().toString())
            .build();
        assertThrows(UnifileException.class, () -> connector.validateConnection(outside));
    }
}
