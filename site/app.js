(() => {
  const THEME_LABELS = {
    mono: "B&W MONO",
    cyan: "CYAN DARK",
    amber: "SIGNAL AMBER",
    mint: "PHOSPHOR MINT",
    light: "PAPER MONO",
    ocean: "OCEAN DARK",
    stone: "WARM STONE",
    terracotta: "TERRACOTTA",
  };
  const CORNER_LABELS = {
    chamfer: "CHAMFER",
    crisp: "SHARP",
    tech: "ROUNDED",
  };

  const root = document.documentElement;
  const activeLabel = document.getElementById("active-theme-label");
  const metaTheme = document.querySelector('meta[name="theme-color"]');

  function updateLabel() {
    const t = root.dataset.theme || "mono";
    const c = root.dataset.corner || "chamfer";
    if (activeLabel) {
      activeLabel.textContent = `${THEME_LABELS[t] || t.toUpperCase()} · ${CORNER_LABELS[c] || c.toUpperCase()}`;
    }
    const bg = getComputedStyle(root).getPropertyValue("--bg").trim();
    if (metaTheme && bg) metaTheme.setAttribute("content", bg);
  }

  function applyTheme(theme) {
    if (!THEME_LABELS[theme]) return;
    root.dataset.theme = theme;
    localStorage.setItem("yorhal-theme", theme);
    document.querySelectorAll("[data-set-theme]").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.setTheme === theme);
    });
    updateLabel();
  }

  function applyCorner(corner) {
    if (!CORNER_LABELS[corner]) return;
    root.dataset.corner = corner;
    localStorage.setItem("yorhal-corner", corner);
    document.querySelectorAll("[data-set-corner]").forEach((btn) => {
      btn.classList.toggle("active", btn.dataset.setCorner === corner);
    });
    updateLabel();
  }

  document.querySelectorAll("[data-set-theme]").forEach((btn) => {
    btn.addEventListener("click", () => applyTheme(btn.dataset.setTheme));
  });
  document.querySelectorAll("[data-set-corner]").forEach((btn) => {
    btn.addEventListener("click", () => applyCorner(btn.dataset.setCorner));
  });

  const savedTheme = localStorage.getItem("yorhal-theme");
  const savedCorner = localStorage.getItem("yorhal-corner");
  if (savedTheme && THEME_LABELS[savedTheme]) applyTheme(savedTheme);
  if (savedCorner && CORNER_LABELS[savedCorner]) applyCorner(savedCorner);
  updateLabel();

  // Interactive demo card (sample data only)
  const cardNum = document.getElementById("demo-card-number");
  const toggleCardBtn = document.getElementById("toggle-card-btn");
  let cardShown = false;
  toggleCardBtn?.addEventListener("click", () => {
    cardShown = !cardShown;
    cardNum.textContent = cardShown ? "4532  0151  1283  0366" : "••••  ••••  ••••  0366";
    toggleCardBtn.textContent = cardShown ? "HIDE" : "REVEAL";
    toggleCardBtn.setAttribute("aria-pressed", String(cardShown));
  });

  const cvvEl = document.getElementById("demo-cvv");
  let cvvShown = false;
  document.getElementById("toggle-cvv-btn")?.addEventListener("click", () => {
    cvvShown = !cvvShown;
    cvvEl.textContent = cvvShown ? "412" : "•••";
  });

  const pinEl = document.getElementById("demo-pin");
  let pinShown = false;
  document.getElementById("toggle-pin-btn")?.addEventListener("click", () => {
    pinShown = !pinShown;
    pinEl.textContent = pinShown ? "7391" : "••••";
  });

  const copyDemoLabel = document.getElementById("demo-copy-label");
  document.getElementById("copy-demo-btn")?.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText("4532015112830366");
    } catch (_) {
      // Clipboard API may be unavailable on non-HTTPS previews.
    }
    copyDemoLabel.textContent = "COPIED";
    setTimeout(() => { copyDemoLabel.textContent = "COPY"; }, 1400);
  });

  // Hash copy buttons
  document.querySelectorAll("[data-copy]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(btn.dataset.copy);
      } catch (_) {}
      const orig = btn.textContent;
      btn.textContent = "COPIED";
      setTimeout(() => { btn.textContent = orig; }, 1400);
    });
  });
})();
