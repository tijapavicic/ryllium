package com.example.ryllium.gateway.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * Forwards upload chunks to batch-processor using a streaming request body.
 */
@Service
public class UploadForwardingService {

    private final HttpClient httpClient = HttpClient.newBuilder().build();
    private final String batchProcessorUrl;

    public UploadForwardingService(@Value("${ryllium.batch-processor.url}") String batchProcessorUrl) {
        this.batchProcessorUrl = batchProcessorUrl;
    }

    public void forwardChunk(String uploadId, int chunkIndex, InputStream stream) throws Exception {
        String url = batchProcessorUrl + "/api/batch/chunk/" + uploadId + "?chunkIndex=" + chunkIndex;

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> stream))
                .build();

        HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("Chunk forwarding failed with HTTP " + status);
        }
    }
}

