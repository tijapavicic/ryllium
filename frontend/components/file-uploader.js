import { ApiClient, ApiError } from "../services/api-client.js";

/**
 * File Uploader Web Component
 *
 * States: IDLE → UPLOADING → PROCESSING → COMPLETED/FAILED
 */
class FileUploader extends HTMLElement {
  static STATES = {
    IDLE: "idle",
    UPLOADING: "uploading",
    PROCESSING: "processing",
    COMPLETED: "completed",
    FAILED: "failed"
  };

  connectedCallback() {
    const baseUrl = this.getAttribute("gateway-base-url") || "http://localhost:8080";
    this.apiClient = new ApiClient(baseUrl);
    this.state = FileUploader.STATES.IDLE;
    this.eventSource = null;
    this.abortController = null;

    this.innerHTML = `
      <section class="panel">
        <div class="upload-header">
          <h2>Upload CSV File</h2>
          <span id="state-badge" class="state-badge state-idle">Ready</span>
        </div>

        <div class="file-input-wrapper">
          <label for="file" class="file-label">
            <svg class="file-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/>
              <polyline points="14 2 14 8 20 8"/>
              <line x1="12" y1="18" x2="12" y2="12"/>
              <line x1="9" y1="15" x2="15" y2="15"/>
            </svg>
            <span id="file-name">Choose a file or drag it here</span>
          </label>
          <input id="file" type="file" accept=".csv,.tsv,.txt" />
        </div>

        <div id="file-info" class="file-info" style="display: none;">
          <span id="file-size"></span>
          <button id="clear-file" class="btn-icon" title="Clear file">×</button>
        </div>

        <div class="button-group">
          <button id="start" class="btn btn-primary" disabled>
            <span class="btn-text">Upload & Process</span>
            <span class="btn-spinner" style="display: none;"></span>
          </button>
          <button id="cancel" class="btn btn-secondary" style="display: none;">Cancel</button>
        </div>

        <div class="progress-section" style="display: none;">
          <div class="progress-header">
            <span id="progress-phase">Uploading...</span>
            <span id="progress-percent">0%</span>
          </div>
          <div class="progress-bar">
            <div id="bar" class="progress-fill"></div>
          </div>
          <p id="progress-detail" class="progress-detail"></p>
        </div>

        <div id="success-panel" class="success-panel" style="display: none;">
          <div class="success-icon">✓</div>
          <div class="success-content">
            <h3>Processing Complete</h3>
            <p id="success-message"></p>
            <div id="success-stats" class="success-stats"></div>
          </div>
          <button id="new-upload" class="btn btn-primary">Upload Another File</button>
        </div>

        <div id="error-panel" class="error-panel" style="display: none;">
          <div class="error-icon">!</div>
          <div class="error-content">
            <div class="error-header">
              <span id="error-code" class="error-code"></span>
              <span id="error-status" class="error-status"></span>
            </div>
            <p id="error-message" class="error-message"></p>
            <ul id="error-details" class="error-details"></ul>
            <div id="error-trace" class="error-trace"></div>
          </div>
          <button id="retry" class="btn btn-secondary">Try Again</button>
        </div>
      </section>
    `;

    this.cacheElements();
    this.bindEvents();
    this.updateUI();
  }

  cacheElements() {
    this.fileInput = this.querySelector("#file");
    this.fileNameLabel = this.querySelector("#file-name");
    this.fileInfo = this.querySelector("#file-info");
    this.fileSize = this.querySelector("#file-size");
    this.clearFileBtn = this.querySelector("#clear-file");
    this.startButton = this.querySelector("#start");
    this.cancelButton = this.querySelector("#cancel");
    this.stateBadge = this.querySelector("#state-badge");
    this.progressSection = this.querySelector(".progress-section");
    this.progressPhase = this.querySelector("#progress-phase");
    this.progressPercent = this.querySelector("#progress-percent");
    this.progressDetail = this.querySelector("#progress-detail");
    this.bar = this.querySelector("#bar");
    this.successPanel = this.querySelector("#success-panel");
    this.successMessage = this.querySelector("#success-message");
    this.successStats = this.querySelector("#success-stats");
    this.newUploadBtn = this.querySelector("#new-upload");
    this.errorPanel = this.querySelector("#error-panel");
    this.errorCode = this.querySelector("#error-code");
    this.errorStatus = this.querySelector("#error-status");
    this.errorMessage = this.querySelector("#error-message");
    this.errorDetails = this.querySelector("#error-details");
    this.errorTrace = this.querySelector("#error-trace");
    this.retryBtn = this.querySelector("#retry");
  }

  bindEvents() {
    this.fileInput.addEventListener("change", () => this.handleFileSelect());
    this.clearFileBtn.addEventListener("click", () => this.clearFile());
    this.startButton.addEventListener("click", () => this.handleUpload());
    this.cancelButton.addEventListener("click", () => this.handleCancel());
    this.newUploadBtn.addEventListener("click", () => this.reset());
    this.retryBtn.addEventListener("click", () => this.reset());

    // Drag and drop support
    const wrapper = this.querySelector(".file-input-wrapper");
    wrapper.addEventListener("dragover", (e) => {
      e.preventDefault();
      wrapper.classList.add("dragover");
    });
    wrapper.addEventListener("dragleave", () => {
      wrapper.classList.remove("dragover");
    });
    wrapper.addEventListener("drop", (e) => {
      e.preventDefault();
      wrapper.classList.remove("dragover");
      if (e.dataTransfer.files.length > 0) {
        this.fileInput.files = e.dataTransfer.files;
        this.handleFileSelect();
      }
    });
  }

  handleFileSelect() {
    const file = this.fileInput.files?.[0];
    if (file) {
      this.fileNameLabel.textContent = file.name;
      this.fileSize.textContent = this.formatBytes(file.size);
      this.fileInfo.style.display = "flex";
      this.startButton.disabled = false;
    }
  }

  clearFile() {
    this.fileInput.value = "";
    this.fileNameLabel.textContent = "Choose a file or drag it here";
    this.fileInfo.style.display = "none";
    this.startButton.disabled = true;
  }

  formatBytes(bytes) {
    if (bytes === 0) return "0 Bytes";
    const k = 1024;
    const sizes = ["Bytes", "KB", "MB", "GB"];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + " " + sizes[i];
  }

  setState(newState) {
    this.state = newState;
    this.updateUI();
  }

  updateUI() {
    const { IDLE, UPLOADING, PROCESSING, COMPLETED, FAILED } = FileUploader.STATES;
    const isWorking = [UPLOADING, PROCESSING].includes(this.state);

    // File input
    this.fileInput.disabled = isWorking;
    this.clearFileBtn.disabled = isWorking;
    this.querySelector(".file-input-wrapper").classList.toggle("disabled", isWorking);

    // Buttons
    this.startButton.disabled = isWorking || !this.fileInput.files?.[0];
    this.startButton.style.display = [COMPLETED, FAILED].includes(this.state) ? "none" : "flex";
    this.startButton.querySelector(".btn-spinner").style.display = isWorking ? "inline-block" : "none";
    this.startButton.querySelector(".btn-text").textContent = isWorking ? "Processing..." : "Upload & Process";
    this.cancelButton.style.display = isWorking ? "inline-flex" : "none";

    // State badge
    this.stateBadge.className = `state-badge state-${this.state}`;
    const badgeText = {
      [IDLE]: "Ready",
      [UPLOADING]: "Uploading",
      [PROCESSING]: "Processing",
      [COMPLETED]: "Completed",
      [FAILED]: "Failed"
    };
    this.stateBadge.textContent = badgeText[this.state];

    // Progress section
    this.progressSection.style.display = isWorking ? "block" : "none";

    // Result panels
    this.successPanel.style.display = this.state === COMPLETED ? "flex" : "none";
    this.errorPanel.style.display = this.state === FAILED ? "flex" : "none";
  }

  async handleUpload() {
    const file = this.fileInput.files?.[0];
    if (!file) return;

    this.setState(FileUploader.STATES.UPLOADING);
    this.abortController = new AbortController();
    this.hideError();
    this.bar.style.width = "0%";

    try {
      // Initialize upload
      this.progressPhase.textContent = "Initializing...";
      this.progressDetail.textContent = "";

      const init = await this.apiClient.initUpload(file);
      const uploadId = init.uploadId;
      const chunkSize = init.recommendedChunkSizeBytes || 64 * 1024 * 1024;
      const totalChunks = Math.ceil(file.size / chunkSize);

      // Upload chunks
      this.progressPhase.textContent = "Uploading chunks...";

      for (let chunkIndex = 0; chunkIndex < totalChunks; chunkIndex++) {
        if (this.abortController.signal.aborted) {
          throw new Error("Upload cancelled");
        }

        const start = chunkIndex * chunkSize;
        const end = Math.min(start + chunkSize, file.size);
        const chunk = file.slice(start, end);

        await this.apiClient.uploadChunk(uploadId, chunkIndex, chunk);

        const pct = Math.floor(((chunkIndex + 1) / totalChunks) * 100);
        this.bar.style.width = `${pct}%`;
        this.progressPercent.textContent = `${pct}%`;
        this.progressDetail.textContent = `Chunk ${chunkIndex + 1} of ${totalChunks} (${this.formatBytes(end)} / ${this.formatBytes(file.size)})`;
      }

      // Finalize and start processing
      this.setState(FileUploader.STATES.PROCESSING);
      this.progressPhase.textContent = "Starting batch processing...";
      this.progressDetail.textContent = "Waiting for job to start...";
      this.bar.style.width = "0%";
      this.progressPercent.textContent = "0%";

      const status = await this.apiClient.finalize(uploadId, file.name, file.size);
      const jobId = status.jobId || uploadId;

      this.progressDetail.textContent = `Job ID: ${status.batchExecutionId ?? jobId}`;

      // Subscribe to progress
      this.eventSource = this.apiClient.subscribeProgress(
        jobId,
        (payload) => this.handleProgressUpdate(payload),
        (error) => {
          this.showError(error);
          this.setState(FileUploader.STATES.FAILED);
        }
      );

    } catch (error) {
      if (error.message === "Upload cancelled") {
        this.reset();
      } else {
        this.showError(error);
        this.setState(FileUploader.STATES.FAILED);
      }
    }
  }

  handleProgressUpdate(payload) {
    if (payload.status === "FAILED") {
      this.showError(new ApiError(
        payload.errorMessage?.match(/\[(\w+)\]/)?.[1] || "JOB_FAILED",
        payload.errorMessage || "Batch job failed",
        [],
        null,
        0
      ));
      this.setState(FileUploader.STATES.FAILED);
      return;
    }

    if (payload.status === "COMPLETED") {
      this.showSuccess(payload);
      this.setState(FileUploader.STATES.COMPLETED);
      return;
    }

    // Update progress
    this.progressPhase.textContent = `Processing: ${payload.status}`;
    this.progressPercent.textContent = `${payload.progressPercent ?? 0}%`;
    this.bar.style.width = `${payload.progressPercent ?? 0}%`;

    const stats = [];
    if (payload.readCount) stats.push(`${payload.readCount.toLocaleString()} rows read`);
    if (payload.writeCount) stats.push(`${payload.writeCount.toLocaleString()} written`);
    if (payload.skipCount) stats.push(`${payload.skipCount.toLocaleString()} skipped`);
    this.progressDetail.textContent = stats.join(" • ") || "Processing...";
  }

  handleCancel() {
    if (this.abortController) {
      this.abortController.abort();
    }
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
    }
    this.reset();
  }

  showSuccess(payload) {
    this.successMessage.textContent = "Your file has been processed successfully.";
    this.successStats.innerHTML = `
      <div class="stat">
        <span class="stat-value">${(payload.readCount ?? 0).toLocaleString()}</span>
        <span class="stat-label">Rows Read</span>
      </div>
      <div class="stat">
        <span class="stat-value">${(payload.writeCount ?? 0).toLocaleString()}</span>
        <span class="stat-label">Records Written</span>
      </div>
      <div class="stat">
        <span class="stat-value">${(payload.skipCount ?? 0).toLocaleString()}</span>
        <span class="stat-label">Skipped</span>
      </div>
    `;
  }

  hideError() {
    this.errorPanel.style.display = "none";
  }

  showError(error) {
    if (error instanceof ApiError) {
      this.errorCode.textContent = error.errorCode;
      this.errorStatus.textContent = error.status ? `HTTP ${error.status}` : "";
      this.errorMessage.textContent = error.message;

      this.errorDetails.innerHTML = "";
      if (error.details?.length > 0) {
        error.details.forEach(detail => {
          const li = document.createElement("li");
          li.textContent = detail;
          this.errorDetails.appendChild(li);
        });
      }

      if (error.traceId) {
        this.errorTrace.textContent = `Trace ID: ${error.traceId}`;
        this.errorTrace.style.display = "block";
      } else {
        this.errorTrace.style.display = "none";
      }
    } else {
      this.errorCode.textContent = "ERROR";
      this.errorStatus.textContent = "";
      this.errorMessage.textContent = error.message || "An unexpected error occurred";
      this.errorDetails.innerHTML = "";
      this.errorTrace.style.display = "none";
    }
  }

  reset() {
    if (this.eventSource) {
      this.eventSource.close();
      this.eventSource = null;
    }
    this.abortController = null;
    this.clearFile();
    this.hideError();
    this.bar.style.width = "0%";
    this.progressPercent.textContent = "0%";
    this.setState(FileUploader.STATES.IDLE);
  }

  disconnectedCallback() {
    if (this.eventSource) {
      this.eventSource.close();
    }
  }
}

customElements.define("file-uploader", FileUploader);

