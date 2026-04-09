import { ApiClient } from "../services/api-client.js";

class FileUploader extends HTMLElement {
  connectedCallback() {
    const baseUrl = this.getAttribute("gateway-base-url") || "http://localhost:8080";
    this.apiClient = new ApiClient(baseUrl);

    this.innerHTML = `
      <section class="panel">
        <label for="file">Select CSV file</label>
        <input id="file" type="file" />
        <div style="margin-top: 0.8rem;">
          <button id="start">Upload</button>
        </div>
        <div class="progress"><div id="bar"></div></div>
        <p class="mono" id="status">Idle</p>
      </section>
    `;

    this.fileInput = this.querySelector("#file");
    this.startButton = this.querySelector("#start");
    this.bar = this.querySelector("#bar");
    this.statusText = this.querySelector("#status");

    this.startButton.addEventListener("click", () => this.handleUpload());
  }

  async handleUpload() {
    const file = this.fileInput.files?.[0];
    if (!file) {
      this.statusText.textContent = "Pick a file first.";
      return;
    }

    this.startButton.disabled = true;

    try {
      const init = await this.apiClient.initUpload(file);
      const uploadId = init.uploadId;
      const chunkSize = init.recommendedChunkSizeBytes || 64 * 1024 * 1024;
      const totalChunks = Math.ceil(file.size / chunkSize);

      this.statusText.textContent = `Uploading ${totalChunks} chunks...`;

      for (let chunkIndex = 0; chunkIndex < totalChunks; chunkIndex += 1) {
        const start = chunkIndex * chunkSize;
        const end = Math.min(start + chunkSize, file.size);
        const chunk = file.slice(start, end);

        await this.apiClient.uploadChunk(uploadId, chunkIndex, chunk);

        const pct = Math.floor(((chunkIndex + 1) / totalChunks) * 100);
        this.bar.style.width = `${pct}%`;
        this.statusText.textContent = `Uploaded chunk ${chunkIndex + 1}/${totalChunks}`;
      }

      const status = await this.apiClient.finalize(uploadId, file.name, file.size);
      this.statusText.textContent = `Batch started: ${status.batchExecutionId ?? "n/a"}`;

      this.apiClient.subscribeProgress(uploadId, (payload) => {
        this.statusText.textContent = `Job ${payload.status} | read=${payload.readCount} write=${payload.writeCount}`;
        if (payload.progressPercent != null) {
          this.bar.style.width = `${payload.progressPercent}%`;
        }
      });
    } catch (error) {
      this.statusText.textContent = `Error: ${error.message}`;
    } finally {
      this.startButton.disabled = false;
    }
  }
}

customElements.define("file-uploader", FileUploader);

