(() => {
  const $ = (id) => document.getElementById(id);

  const viewUnpaired = $("view-unpaired");
  const viewPending = $("view-pending");
  const viewHub = $("view-hub");
  const statusBadge = $("status-badge");
  const hostLabel = $("host-label");
  const logoutBtn = $("logout-btn");
  const verifyCode = $("verify-code");
  const pendingDevice = $("pending-device");
  const unpairedMsg = $("unpaired-msg");
  const deviceNameEl = $("device-name");
  const netModeEl = $("net-mode");
  const freeSpaceEl = $("free-space");
  const dropzone = $("dropzone");
  const fileInput = $("file-input");
  const uploadList = $("upload-list");
  const fileList = $("file-list");
  const activePanel = $("active-panel");
  const activeList = $("active-list");

  let pollTimer = null;
  let lastSessionState = "";

  function setBadge(text, cls) {
    statusBadge.textContent = text;
    statusBadge.className = cls ? `badge ${cls}` : "badge";
  }

  function showView(mode) {
    viewUnpaired.classList.toggle("hidden", mode !== "unpaired");
    viewPending.classList.toggle("hidden", mode !== "pending");
    viewHub.classList.toggle("hidden", mode !== "approved");
    logoutBtn.classList.toggle("hidden", mode !== "approved" && mode !== "pending");
  }

  function fmtBytes(bytes) {
    if (bytes == null || bytes < 0) return "—";
    if (bytes < 1024) return `${bytes} B`;
    const kb = bytes / 1024;
    if (kb < 1024) return `${kb.toFixed(1)} KB`;
    const mb = kb / 1024;
    if (mb < 1024) return `${mb.toFixed(1)} MB`;
    return `${(mb / 1024).toFixed(2)} GB`;
  }

  function fmtSpeed(bps) {
    if (!bps || bps <= 0) return "—";
    return `${fmtBytes(bps)}/s`;
  }

  function readPairFragment() {
    const hash = window.location.hash || "";
    if (!hash.startsWith("#")) return "";
    const params = new URLSearchParams(hash.slice(1));
    const secret = params.get("pair") || "";
    if (secret && window.history && window.history.replaceState) {
      // Strip pairing secret immediately so it never lingers in browser history.
      window.history.replaceState(null, document.title, window.location.pathname + window.location.search);
    }
    return secret;
  }

  async function apiJson(url, opts = {}) {
    const res = await fetch(url, { credentials: "same-origin", cache: "no-store", ...opts });
    let data = {};
    try { data = await res.json(); } catch (_) {}
    return { ok: res.ok, status: res.status, data };
  }

  async function tryPair(secret) {
    setBadge("PAIRING", "warn");
    const r = await apiJson("/api/pair", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ secret }),
    });
    if (!r.ok) {
      showView("unpaired");
      setBadge("ERROR", "danger");
      unpairedMsg.textContent = r.data.error || "Invalid pairing link. Re-scan the QR code from Karvo.";
      return;
    }
    applySessionPayload(r.data);
  }

  function applySessionPayload(data) {
    if (data.hostName) hostLabel.textContent = data.hostName.toUpperCase();
    const st = data.status || "unpaired";
    if (st === "pending") {
      showView("pending");
      setBadge("WAITING", "warn");
      verifyCode.textContent = data.verifyCode || "----";
      pendingDevice.textContent = `Requested as: ${data.deviceName || "Browser"}`;
    } else if (st === "approved") {
      showView("approved");
      setBadge("CONNECTED", "ok");
      deviceNameEl.textContent = data.deviceName || "Browser";
      if (lastSessionState !== "approved") {
        refreshFiles();
      }
      refreshStatus();
    } else {
      showView("unpaired");
      setBadge("UNPAIRED", "");
    }
    lastSessionState = st;
  }

  async function poll() {
    const r = await apiJson("/api/session");
    if (!r.ok) {
      setBadge("OFFLINE", "danger");
      return;
    }
    applySessionPayload(r.data);
  }

  async function refreshStatus() {
    const r = await apiJson("/api/status");
    if (!r.ok) return;
    const d = r.data;
    if (d.hostName) hostLabel.textContent = d.hostName.toUpperCase();
    if (d.deviceName) deviceNameEl.textContent = d.deviceName;
    if (d.networkMode) netModeEl.textContent = d.networkMode;
    freeSpaceEl.textContent = fmtBytes(d.freeBytes);
    renderActiveTransfers(d.transfers || []);
  }

  function renderActiveTransfers(items) {
    activePanel.classList.toggle("hidden", items.length === 0);
    if (items.length === 0) return;
    activeList.innerHTML = "";
    for (const tx of items) {
      const pct = tx.totalBytes > 0 ? Math.min(100, Math.round((tx.transferredBytes * 100) / tx.totalBytes)) : 0;
      const row = document.createElement("div");
      row.className = "row-item";
      row.innerHTML = `
        <div class="row-top">
          <div class="row-info">
            <div class="row-name"></div>
            <div class="row-meta"></div>
          </div>
          <button class="btn btn-danger btn-sm" type="button">STOP</button>
        </div>
        <div class="progress-track"><div class="progress-bar" style="width:${pct}%"></div></div>
      `;
      row.querySelector(".row-name").textContent = tx.fileName;
      row.querySelector(".row-meta").textContent = `${(tx.direction || "").toUpperCase()} · ${fmtBytes(tx.transferredBytes)} / ${fmtBytes(tx.totalBytes)} · ${fmtSpeed(tx.bytesPerSec)}`;
      row.querySelector("button").addEventListener("click", () => {
        fetch(`/api/transfers/${encodeURIComponent(tx.id)}/abort`, { method: "POST", credentials: "same-origin" });
      });
      activeList.appendChild(row);
    }
  }

  async function refreshFiles() {
    const r = await apiJson("/api/files");
    if (!r.ok) return;
    const files = r.data.files || [];
    fileList.innerHTML = "";
    if (files.length === 0) {
      const empty = document.createElement("div");
      empty.className = "empty";
      empty.textContent = "No files shared yet. Pick files or a folder inside Karvo on your phone.";
      fileList.appendChild(empty);
      return;
    }
    for (const f of files) {
      const row = document.createElement("div");
      row.className = "row-item";
      const top = document.createElement("div");
      top.className = "row-top";
      const info = document.createElement("div");
      info.className = "row-info";
      const name = document.createElement("div");
      name.className = "row-name";
      name.textContent = f.name;
      const meta = document.createElement("div");
      meta.className = "row-meta";
      meta.textContent = `${fmtBytes(f.size)}${f.fromFolder ? " · FOLDER" : ""}`;
      info.appendChild(name);
      info.appendChild(meta);
      const dl = document.createElement("a");
      dl.className = "btn btn-primary btn-sm";
      dl.href = `/api/download/${encodeURIComponent(f.id)}`;
      dl.textContent = "DOWNLOAD";
      dl.setAttribute("download", f.name);
      top.appendChild(info);
      top.appendChild(dl);
      row.appendChild(top);
      fileList.appendChild(row);
    }
  }

  function uploadFile(file) {
    const row = document.createElement("div");
    row.className = "row-item";
    const top = document.createElement("div");
    top.className = "row-top";
    const info = document.createElement("div");
    info.className = "row-info";
    const nameEl = document.createElement("div");
    nameEl.className = "row-name";
    nameEl.textContent = file.name;
    const metaEl = document.createElement("div");
    metaEl.className = "row-meta";
    metaEl.textContent = `Queued · ${fmtBytes(file.size)}`;
    info.appendChild(nameEl);
    info.appendChild(metaEl);
    const cancelBtn = document.createElement("button");
    cancelBtn.className = "btn btn-danger btn-sm";
    cancelBtn.type = "button";
    cancelBtn.textContent = "CANCEL";
    top.appendChild(info);
    top.appendChild(cancelBtn);
    const track = document.createElement("div");
    track.className = "progress-track";
    const bar = document.createElement("div");
    bar.className = "progress-bar";
    track.appendChild(bar);
    row.appendChild(top);
    row.appendChild(track);
    uploadList.prepend(row);

    const xhr = new XMLHttpRequest();
    const startMs = Date.now();
    let lastUiMs = 0;

    xhr.open("POST", "/api/upload", true);
    xhr.withCredentials = true;
    xhr.setRequestHeader("X-Filename", encodeURIComponent(file.name));
    xhr.setRequestHeader("Content-Type", file.type || "application/octet-stream");

    xhr.upload.onprogress = (ev) => {
      if (!ev.lengthComputable) return;
      const now = Date.now();
      if (now - lastUiMs < 120 && ev.loaded < ev.total) return;
      lastUiMs = now;
      const pct = Math.min(100, Math.round((ev.loaded * 100) / ev.total));
      const elapsed = Math.max(1, now - startMs);
      const bps = (ev.loaded * 1000) / elapsed;
      bar.style.width = `${pct}%`;
      metaEl.textContent = `${pct}% · ${fmtBytes(ev.loaded)} / ${fmtBytes(ev.total)} · ${fmtSpeed(bps)}`;
    };

    xhr.onload = () => {
      cancelBtn.remove();
      if (xhr.status >= 200 && xhr.status < 300) {
        bar.style.width = "100%";
        let savedName = file.name;
        try {
          const parsed = JSON.parse(xhr.responseText);
          if (parsed.fileName) savedName = parsed.fileName;
        } catch (_) {}
        metaEl.textContent = `Saved on Android as ${savedName}`;
        refreshStatus();
      } else {
        let msg = `Upload failed (${xhr.status})`;
        try {
          const parsed = JSON.parse(xhr.responseText);
          if (parsed.error) msg = parsed.error;
        } catch (_) {}
        metaEl.textContent = msg;
      }
    };

    xhr.onerror = () => {
      cancelBtn.remove();
      metaEl.textContent = "Connection lost during upload";
    };

    xhr.onabort = () => {
      cancelBtn.remove();
      metaEl.textContent = "Cancelled";
    };

    cancelBtn.addEventListener("click", () => xhr.abort());
    xhr.send(file);
  }

  function handleFiles(fileListObj) {
    for (const file of Array.from(fileListObj || [])) {
      uploadFile(file);
    }
  }

  dropzone.addEventListener("click", () => fileInput.click());
  dropzone.addEventListener("keydown", (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      fileInput.click();
    }
  });
  dropzone.addEventListener("dragover", (e) => {
    e.preventDefault();
    dropzone.classList.add("dragover");
  });
  dropzone.addEventListener("dragleave", () => dropzone.classList.remove("dragover"));
  dropzone.addEventListener("drop", (e) => {
    e.preventDefault();
    dropzone.classList.remove("dragover");
    handleFiles(e.dataTransfer.files);
  });
  fileInput.addEventListener("change", () => {
    handleFiles(fileInput.files);
    fileInput.value = "";
  });

  $("refresh-files-btn").addEventListener("click", refreshFiles);
  $("retry-pair-btn").addEventListener("click", () => poll());
  logoutBtn.addEventListener("click", async () => {
    await apiJson("/api/logout", { method: "POST" });
    lastSessionState = "unpaired";
    showView("unpaired");
    setBadge("DISCONNECTED", "");
  });

  async function init() {
    const secret = readPairFragment();
    if (secret) {
      await tryPair(secret);
    } else {
      await poll();
    }
    if (pollTimer) clearInterval(pollTimer);
    pollTimer = setInterval(poll, 1800);
  }

  init();
})();
