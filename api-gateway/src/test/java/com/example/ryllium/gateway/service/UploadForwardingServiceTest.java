package com.example.ryllium.gateway.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockserver.client.MockServerClient;
import org.mockserver.integration.ClientAndServer;
import org.mockserver.model.HttpRequest;
import org.mockserver.model.HttpResponse;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockserver.model.HttpRequest.request;
import static org.mockserver.model.HttpResponse.response;

/**
 * Unit tests for {@link UploadForwardingService}.
 * Uses MockServer to simulate the batch-processor HTTP endpoint.
 */
class UploadForwardingServiceTest {

    private static final int MOCK_SERVER_PORT = 18081;
    private ClientAndServer mockServer;
    private UploadForwardingService service;

    @BeforeEach
    void setUp() {
        mockServer = ClientAndServer.startClientAndServer(MOCK_SERVER_PORT);
        service = new UploadForwardingService("http://localhost:" + MOCK_SERVER_PORT);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        if (mockServer != null) {
            mockServer.stop();
        }
    }

    @Test
    @DisplayName("should successfully forward chunk when batch-processor returns 202")
    void forwardChunk_Success_Returns202() {
        new MockServerClient("localhost", MOCK_SERVER_PORT)
                .when(request()
                        .withMethod("POST")
                        .withPath("/api/batch/chunk/upload-123")
                        .withQueryStringParameter("chunkIndex", "0"))
                .respond(response()
                        .withStatusCode(202));

        InputStream stream = new ByteArrayInputStream("test,data,content".getBytes());

        assertThatCode(() -> service.forwardChunk("upload-123", 0, stream))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("should throw exception when batch-processor returns 500")
    void forwardChunk_ServerError_ThrowsException() {
        new MockServerClient("localhost", MOCK_SERVER_PORT)
                .when(request()
                        .withMethod("POST")
                        .withPath("/api/batch/chunk/upload-456"))
                .respond(response()
                        .withStatusCode(500)
                        .withBody("Internal Server Error"));

        InputStream stream = new ByteArrayInputStream("test,data".getBytes());

        assertThatThrownBy(() -> service.forwardChunk("upload-456", 0, stream))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("500");
    }

    @Test
    @DisplayName("should throw exception when batch-processor returns 400")
    void forwardChunk_BadRequest_ThrowsException() {
        new MockServerClient("localhost", MOCK_SERVER_PORT)
                .when(request()
                        .withMethod("POST")
                        .withPath("/api/batch/chunk/upload-789"))
                .respond(response()
                        .withStatusCode(400)
                        .withBody("Bad Request"));

        InputStream stream = new ByteArrayInputStream("invalid".getBytes());

        assertThatThrownBy(() -> service.forwardChunk("upload-789", 0, stream))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("400");
    }

    @Test
    @DisplayName("should properly construct URL with chunk index")
    void forwardChunk_CorrectUrlConstruction() {
        MockServerClient client = new MockServerClient("localhost", MOCK_SERVER_PORT);
        
        client.when(request()
                        .withMethod("POST")
                        .withPath("/api/batch/chunk/my-upload")
                        .withQueryStringParameter("chunkIndex", "5"))
                .respond(response().withStatusCode(202));

        InputStream stream = new ByteArrayInputStream("chunk data".getBytes());

        assertThatCode(() -> service.forwardChunk("my-upload", 5, stream))
                .doesNotThrowAnyException();

        client.verify(request()
                .withPath("/api/batch/chunk/my-upload")
                .withQueryStringParameter("chunkIndex", "5"));
    }
}

