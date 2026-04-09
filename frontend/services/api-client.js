export class ApiClient {
  constructor(baseUrl) {
    this.baseUrl = baseUrl.replace(/\/$/, "");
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
      throw new Error(`Init failed: ${response.status}`);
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
      throw new Error(`Chunk ${chunkIndex} failed: ${response.status}`);
    }
  }

  async finalize(uploadId, filename, totalBytes) {
    const params = new URLSearchParams({ filename, totalBytes: String(totalBytes) });
    const response = await fetch(`${this.baseUrl}/api/upload/${uploadId}/finalize?${params}`, {
      method: "POST"
    });
    if (!response.ok) {
      throw new Error(`Finalize failed: ${response.status}`);
    }
    return response.json();
  }

  subscribeProgress(jobId, onMessage) {
    const source = new EventSource(`${this.baseUrl}/api/jobs/${jobId}/progress`);
    source.addEventListener("progress", (event) => {
      const payload = JSON.parse(event.data);
      onMessage(payload);
      if (["COMPLETED", "FAILED", "STOPPED"].includes(payload.status)) {
        source.close();
      }
    });
    source.onerror = () => {
      source.close();
    };
    return source;
  }
}

