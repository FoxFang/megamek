class HudProgress extends HTMLElement {
  static observedAttributes = ["value", "max", "data-indeterminate"];

  connectedCallback() {
    if (!this.childElementCount) {
      for (let index = 0; index < 20; index++) {
        const segment = document.createElement("span");
        segment.setAttribute("aria-hidden", "true");
        segment.style.setProperty("--segment-index", index);
        this.append(segment);
      }
    }
    this.setAttribute("role", "progressbar");
    this.update();
  }

  attributeChangedCallback() {
    if (this.isConnected) this.update();
  }

  update() {
    const max = Math.max(1, Number(this.getAttribute("max")) || 100);
    const value = Math.min(max, Math.max(0, Number(this.getAttribute("value")) || 0));
    this.setAttribute("aria-valuemin", "0");
    this.setAttribute("aria-valuemax", max);
    if (this.hasAttribute("data-indeterminate")) this.removeAttribute("aria-valuenow");
    else this.setAttribute("aria-valuenow", value);
    const count = Math.floor(value / max * this.childElementCount);
    for (const [index, segment] of Array.from(this.children).entries()) {
      segment.classList.toggle("lit", index < count);
    }
  }
}

customElements.define("hud-progress", HudProgress);

(() => {
  const splash = document.querySelector("#startup-splash");
  const app = document.querySelector("#live-app");
  const status = document.querySelector("#startup-status");
  const retry = document.querySelector("#startup-retry");
  const proceed = document.querySelector("#startup-continue");
  const progress = splash.querySelector("hud-progress");
  const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)");
  let stage = "initial";
  let failedStage;

  function pending(nextStage, text) {
    if (stage === "ready" || stage === nextStage) return;
    if (nextStage === "connection" && stage !== "initial") return;
    if (stage === "failed" && nextStage === failedStage) return;
    stage = nextStage;
    status.textContent = text;
    retry.hidden = true;
    progress.hidden = false;
  }

  function failed(text) {
    if (stage === "ready") return;
    if (stage !== "failed") failedStage = stage;
    stage = "failed";
    status.textContent = text;
    progress.hidden = true;
    retry.hidden = false;
  }

  function allowContinue() {
    if (stage !== "ready" || !proceed.hidden) return;
    proceed.hidden = false;
    splash.classList.add("startup-ready");
    proceed.focus({ preventScroll: true });
  }

  progress.addEventListener("animationend", event => {
    if (event.animationName === "hud-startup-fill" && event.target === progress.lastElementChild) {
      allowContinue();
    }
  });
  reducedMotion.addEventListener("change", event => {
    if (event.matches) allowContinue();
  });

  retry.addEventListener("click", () => window.location.reload());
  splash.addEventListener("click", () => {
    if (proceed.hidden || splash.inert) return;
    app.inert = false;
    splash.inert = true;
    splash.classList.add("startup-dismissed");
  });
  document.addEventListener("error", event => {
    if (event.target instanceof HTMLScriptElement && event.target.closest("head")) {
      failed("Startup scripts unavailable.");
    }
  }, true);

  window.ttcStartup = {
    connectionPending: () => pending("connection", "Establishing server connection…"),
    catalogPending: () => pending("catalog", "Loading unit catalog…"),
    tacticalPending: () => pending("tactical", "Initializing tactical interface…"),
    failed,
    ready() {
      if (stage === "ready") return;
      stage = "ready";
      status.textContent = "System ready";
      progress.hidden = false;
      progress.setAttribute("value", "100");
      progress.removeAttribute("data-indeterminate");
      retry.hidden = true;
      if (reducedMotion.matches) allowContinue();
      else progress.classList.add("startup-filling");
    }
  };
})();
