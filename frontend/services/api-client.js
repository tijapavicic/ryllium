/**
 * Custom error class that carries error details from the backend.
 */
export class ApiError extends Error {

  constructor(errorCode, message, details = [], path = null, status = 0, traceId = null) {
    super(message);
    this.name = "ApiError";
    this.errorCode = errorCode;
    this.details = details;
    this.path = path;
    this.status = status;
    this.traceId = traceId;
  }

  /**
   * Returns a user-friendly error message with details.
   */
  getDisplayMessage() {
    let msg = `[${this.errorCode}] ${this.message}`;
    if (this.details && this.details.length > 0) {
      msg += `: ${this.details.join(", ")}`;
    }
    return msg;
  }
}

export class ApiClient {
  constructor(baseUrl) {
    this.baseUrl = baseUrl.replace(/\/$/, "");
  }

  /**
   * Parse error response and throw ApiError with details.
   */
  async handleErrorResponse(response, fallbackMessage) {
    let errorData;
    try {
      errorData = await response.json();
    } catch {
      throw new ApiError(
        "UNKNOWN_ERROR",
        fallbackMessage,
        [],
        null,
        response.status
      );
    }

    throw new ApiError(
      errorData.errorCode || "UNKNOWN_ERROR",
      errorData.message || fallbackMessage,
      errorData.details || [],
      errorData.path,
      response.status,
      errorData.traceId
    );
  }

  async initUpload(file) {
    const response = await fetch(`${this.baseUrl}/api/upload/init`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        filename: file.name,
        totalBytes: file.size,
        contentType: file.type || "application/octet-stream"
      })
    });
    if (!response.ok) {
      await this.handleErrorResponse(response, "Upload initialization failed");
    }
    return response.json();
  }

  async uploadChunk(uploadId, chunkIndex, blob) {
    const response = await fetch(`${this.baseUrl}/api/upload/${uploadId}/chunk?chunkIndex=${chunkIndex}`, {
      method: "POST",
      headers: { "Content-Type": "application/octet-stream" },
      body: blob
    });
    if (!response.ok) {
      await this.handleErrorResponse(response, `Chunk ${chunkIndex} upload failed`);
    }
  }

  async finalize(uploadId, filename, totalBytes) {
    const params = new URLSearchParams({ filename, totalBytes: String(totalBytes) });
    const response = await fetch(`${this.baseUrl}/api/upload/${uploadId}/finalize?${params}`, {
      method: "POST"
    });
    if (!response.ok) {
      await this.handleErrorResponse(response, "Upload finalization failed");
    }
    return response.json();
  }

  subscribeProgress(jobId, onMessage, onError = null) {
    const source = new EventSource(`${this.baseUrl}/api/jobs/${jobId}/progress`);

    source.addEventListener("progress", (event) => {
      try {
        const payload = JSON.parse(event.data);
        onMessage(payload);
        if (["COMPLETED", "FAILED", "STOPPED"].includes(payload.status)) {
          source.close();
        }
      } catch (e) {
        console.error("Failed to parse progress event:", e);
      }
    });

    source.onerror = (event) => {
      console.error("SSE connection error:", event);
      source.close();
      if (onError) {
        onError(new Error("Connection to server lost"));
      }
    };

    return source;
  }
}

