"use strict";

// window.Native is injected by NativeBridge.kt. When the page is opened in a
// normal browser (UI development), fall back to a stub so nothing crashes.
const Native = window.Native || {
  appVersion: () => "dev",
  deviceInfo: () => JSON.stringify({ totalMemMb: 0, availMemMb: 0, cores: 0, abis: [], sdk: 0, device: "browser", cpuFeatures: "" }),
  hasAllFilesAccess: () => false,
  requestAllFilesAccess: () => {},
  storageVolumes: () => "[]",
  runLlamaSelfTest: () => window.onLlamaSelfTest(JSON.stringify({ ok: false, output: "not running on Android" })),
};

const $ = (id) => document.getElementById(id);

function setText(id, text, cls) {
  const el = $(id);
  el.textContent = text;
  el.className = cls || "";
}

/* ---------------- layout: panes, tabs, terminal toggle ---------------- */

const workspace = $("workspace");
const narrow = window.matchMedia("(max-width: 720px)");

function showPane(name) {
  document.querySelectorAll(".pane").forEach((p) => p.classList.toggle("active", p.dataset.pane === name));
  document.querySelectorAll(".tabs button").forEach((b) => b.setAttribute("aria-selected", String(b.dataset.pane === name)));
  if (name === "terminal") workspace.classList.remove("no-terminal");
}

document.querySelectorAll(".tabs button").forEach((b) => b.addEventListener("click", () => showPane(b.dataset.pane)));

$("toggle-terminal").addEventListener("click", () => {
  const hidden = workspace.classList.toggle("no-terminal");
  $("toggle-terminal").textContent = hidden ? "Terminal ▸" : "Terminal ▾";
});

// Terminal is optional: hidden by default.
workspace.classList.add("no-terminal");
$("toggle-terminal").textContent = "Terminal ▸";
showPane("editor");
narrow.addEventListener("change", () => showPane("editor"));

/* ---------------- F0 diagnostics ---------------- */

function renderDevice() {
  const d = JSON.parse(Native.deviceInfo());
  setText("d-app", Native.appVersion());
  setText("d-device", `${d.device} · Android SDK ${d.sdk} · ${d.abis.join(", ")}`);
  setText("d-ram", `${d.totalMemMb} MB total · ${d.availMemMb} MB free${d.lowMemory ? " · LOW" : ""}`, d.lowMemory ? "warn" : "");
  const feats = d.cpuFeatures.split(/\s+/);
  const fast = ["asimddp", "i8mm", "sve"].filter((f) => feats.includes(f));
  setText("d-cpu", `${d.cores} cores · ${fast.length ? fast.join(", ") : "no dotprod/i8mm"}`);
}

function renderAccess() {
  const ok = Native.hasAllFilesAccess();
  setText("d-access", ok ? "granted" : "not granted", ok ? "ok" : "warn");
  $("btn-access").hidden = ok;
}

function renderVolumes() {
  const list = $("d-volumes");
  list.replaceChildren();
  for (const v of JSON.parse(Native.storageVolumes())) {
    const li = document.createElement("li");
    const kind = v.primary ? "internal" : v.removable ? "SD/USB" : "other";
    const free = v.freeMb == null ? "?" : `${(v.freeMb / 1024).toFixed(1)} GB free`;
    li.textContent = `${v.label} [${kind}] ${v.path || "(no path)"} · ${v.state} · ${free} · ${v.writable ? "writable" : "read-only"}`;
    list.appendChild(li);
  }
  if (!list.children.length) list.innerHTML = "<li>none</li>";
}

window.onLlamaSelfTest = (json) => {
  const r = JSON.parse(json);
  const firstLine = (r.output || "").split("\n").find((l) => l.startsWith("version")) || r.output || "";
  setText("d-llama", r.ok ? `OK · ${firstLine}` : `FAILED · ${r.output}`, r.ok ? "ok" : "err");
};

window.onNativeResume = () => {
  renderAccess();
  renderVolumes();
};

$("btn-access").addEventListener("click", () => Native.requestAllFilesAccess());

renderDevice();
renderAccess();
renderVolumes();
Native.runLlamaSelfTest();
