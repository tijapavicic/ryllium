import { ApiClient, ApiError } from "../services/api-client.js";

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
        <div id="error-panel" class="error-panel" style="display: none;">
          <div class="error-header">
            <span id="error-code" class="error-code"></span>
            <span id="error-status" class="error-status"></span>
          </div>
          <p id="error-message" class="error-message"></p>
          <ul id="error-details" class="error-details"></ul>
        </div>
      </section>
    `;

    this.fileInput = this.querySelector("#file");
    this.startButton = this.querySelector("#start");
    this.bar = this.querySelector("#bar");
    this.statusText = this.querySelector("#status");
    this.errorPanel = this.querySelector("#error-panel");
    this.errorCode = this.querySelector("#error-code");
    this.errorStatus = this.querySelector("#error-status");
    this.errorMessage = this.querySelector("#error-message");
    this.errorDetails = this.querySelector("#error-details");

    this.startButton.addEventListener("click", () => this.handleUpload());
  }

  /**
   * Hide the error panel and reset its content.
   */
  hideError() {
    this.errorPanel.style.display = "none";
    this.errorCode.textContent = "";
    this.errorStatus.textContent = "";
    this.errorMessage.textContent = "";
    this.errorDetails.innerHTML = "";
  }

  /**
   * Display error information in the error panel.
   * @param {ApiError|Error} error - The error to display
   */
  showError(error) {
    this.errorPanel.style.display = "block";

    if (error instanceof ApiError) {
      this.errorCode.textContent = error.errorCode;
      this.errorStatus.textContent = error.status ? `HTTP ${error.status}` : "";
      this.errorMessage.textContent = error.message;

      // Clear and populate details list
      this.errorDetails.innerHTML = "";
      if (error.details && error.details.length > 0) {
        error.details.forEach(detail => {
          const li = document.createElement("li");
          li.textContent = detail;
          this.errorDetails.appendChild(li);
        });
      }
    } else {
      // Fallback for generic errors
      this.errorCode.textContent = "ERROR";
      this.errorStatus.textContent = "";
      this.errorMessage.textContent = error.message || "An unexpected error occurred";
      this.errorDetails.innerHTML = "";
    }

    this.statusText.textContent = "Upload failed";
  }

  async handleUpload() {
    const file = this.fileInput.files?.[0];
    if (!file) {
      this.statusText.textContent = "Pick a file first.";
      return;
    }

    this.startButton.disabled = true;
    this.hideError();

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
        // Check if job failed
        if (payload.status === "FAILED") {
          this.showError(new ApiError(
            "JOB_FAILED",
            payload.errorMessage || "Batch job failed",
            [],
            null,
            0
          ));
          return;
        }

        this.statusText.textContent = `Job ${payload.status} | read=${payload.readCount} write=${payload.writeCount}`;
        if (payload.progressPercent != null) {
          this.bar.style.width = `${payload.progressPercent}%`;
        }
      });
    } catch (error) {
      this.showError(error);
    } finally {
      this.startButton.disabled = false;
    }
  }
}

customElements.define("file-uploader", FileUploader);

