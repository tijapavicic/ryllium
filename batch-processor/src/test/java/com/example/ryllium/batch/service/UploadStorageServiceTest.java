package com.example.ryllium.batch.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link UploadStorageService}.
 */
class UploadStorageServiceTest {

    @TempDir
    Path tempDir;

    private UploadStorageService service;

    @BeforeEach
    void setUp() throws IOException {
        // Create service with test directory
        service = new TestableUploadStorageService(tempDir);
    }

    @Test
    @DisplayName("should append single chunk to file")
    void appendChunk_SingleChunk_CreatesFile() throws IOException {
        String uploadId = "test-upload-1";
        String content = "id,name,value\n1,test,100";
        InputStream stream = new ByteArrayInputStream(content.getBytes());

        service.appendChunk(uploadId, stream);

        Path resultFile = service.getUploadFile(uploadId);
        assertThat(resultFile).exists();
        assertThat(Files.readString(resultFile)).isEqualTo(content);
    }

    @Test
    @DisplayName("should append multiple chunks in order")
    void appendChunk_MultipleChunks_AppendsCorrectly() throws IOException {
        String uploadId = "test-upload-2";
        String chunk1 = "id,name,value\n";
        String chunk2 = "1,Alice,100\n";
        String chunk3 = "2,Bob,200\n";

        service.appendChunk(uploadId, new ByteArrayInputStream(chunk1.getBytes()));
        service.appendChunk(uploadId, new ByteArrayInputStream(chunk2.getBytes()));
        service.appendChunk(uploadId, new ByteArrayInputStream(chunk3.getBytes()));

        Path resultFile = service.getUploadFile(uploadId);
        String fullContent = Files.readString(resultFile);
        
        assertThat(fullContent).isEqualTo(chunk1 + chunk2 + chunk3);
    }

    @Test
    @DisplayName("should handle empty chunk")
    void appendChunk_EmptyChunk_HandlesGracefully() throws IOException {
        String uploadId = "test-upload-3";
        
        service.appendChunk(uploadId, new ByteArrayInputStream(new byte[0]));

        Path resultFile = service.getUploadFile(uploadId);
        assertThat(resultFile).exists();
        assertThat(Files.size(resultFile)).isZero();
    }

    @Test
    @DisplayName("should handle large chunk")
    void appendChunk_LargeChunk_HandlesCorrectly() throws IOException {
        String uploadId = "test-upload-4";
        byte[] largeData = new byte[1024 * 1024]; // 1MB
        for (int i = 0; i < largeData.length; i++) {
            largeData[i] = (byte) (i % 256);
        }

        service.appendChunk(uploadId, new ByteArrayInputStream(largeData));

        Path resultFile = service.getUploadFile(uploadId);
        assertThat(Files.size(resultFile)).isEqualTo(largeData.length);
    }

    @Test
    @DisplayName("should generate correct file path for upload ID")
    void getUploadFile_ValidUploadId_ReturnsCorrectPath() {
        Path result = service.getUploadFile("my-upload-id");
        
        assertThat(result.getFileName().toString()).isEqualTo("my-upload-id.csv");
    }

    @Test
    @DisplayName("should isolate files for different upload IDs")
    void appendChunk_DifferentUploads_IsolatedFiles() throws IOException {
        service.appendChunk("upload-a", new ByteArrayInputStream("data-a".getBytes()));
        service.appendChunk("upload-b", new ByteArrayInputStream("data-b".getBytes()));

        assertThat(Files.readString(service.getUploadFile("upload-a"))).isEqualTo("data-a");
        assertThat(Files.readString(service.getUploadFile("upload-b"))).isEqualTo("data-b");
    }

    /**
     * Testable version that uses a configurable directory.
     */
    static class TestableUploadStorageService extends UploadStorageService {
        private final Path uploadDir;

        TestableUploadStorageService(Path uploadDir) throws IOException {
            this.uploadDir = uploadDir;
            Files.createDirectories(uploadDir);
        }

        @Override
        public Path getUploadFile(String uploadId) {
            return uploadDir.resolve(uploadId + ".csv");
        }
    }
}

