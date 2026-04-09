package com.example.ryllium.batch.service;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Appends incoming upload chunks to a temp file that Spring Batch can read.
 */
@Service
public class UploadStorageService {

    private static final Path UPLOAD_DIR = Path.of("/tmp/ryllium/uploads");

    public UploadStorageService() throws IOException {
        Files.createDirectories(UPLOAD_DIR);
    }

    public void appendChunk(String uploadId, InputStream inputStream) throws IOException {
        Path target = getUploadFile(uploadId);
        try (OutputStream out = Files.newOutputStream(target,
                StandardOpenOption.CREATE,
                StandardOpenOption.APPEND)) {
            inputStream.transferTo(out);
        }
    }

    public Path getUploadFile(String uploadId) {
        return UPLOAD_DIR.resolve(uploadId + ".csv");
    }
}

