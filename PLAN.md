# Android IDE — plan

An Android app with **code editor + chat + optional terminal** and a **local LLM** built in.
Works offline; projects live on internal storage or the SD card.

Minimum target device: 4 GB Chromebook (Android gets 2–3 GB RAM), arm64.

## Architecture

```
┌────────────────── APK (arm64-v8a) ───────────────┐
│ WebView UI (assets/web, served by AssetLoader)   │
│  ├─ Editor (CodeMirror 6) + FIM ghost text       │
│  ├─ Chat (streaming; code blocks → Insert/Save)  │
│  ├─ Terminal (xterm.js), collapsible             │
│  └─ File browser (workspace folder)              │
│        │ window.Native (JS bridge)                │
│ Kotlin                                            │
│  ├─ FileBridge  (All files access)               │
│  ├─ Pty         (JNI forkpty → /system/bin/sh)   │
│  ├─ HardwareProbe + ModelManager                 │
│  ├─ GitBridge   (JGit, HTTPS + token)            │
│  └─ LlamaService (foreground service)            │
│        └─ llama-server process → 127.0.0.1       │
└───────────────────────────────────────────────────┘
```

- llama.cpp official Android arm64 release (pinned tag, default `b12807`), fetched and
  stripped in CI by `scripts/fetch-llama.sh`, shipped as `jniLibs` so it can be executed.
- One model loaded at a time (RAM). Chat via `/v1/chat/completions`, autocomplete via `/infill`.

## Models

Catalog: Qwen2.5-Coder Instruct GGUF, Q4_K_M.

| Model | File | RAM needed | Note |
|---|---|---|---|
| 0.5B | ~0.5 GB | ~0.8 GB | bottom device |
| 1.5B | ~1.1 GB | ~1.5 GB | |
| 3B | ~2.1 GB | ~2.7 GB | non-commercial license |
| 7B | ~4.7 GB | ~5.5 GB | |

- **HardwareProbe** measures Android RAM, cores, CPU features (dotprod/i8mm), free storage.
- App shows **3 options**: largest model that fits (RAM needed ≤ ~45 % of Android RAM) as
  ⭐ *Recommended*, plus its neighbours (*Faster* / *⚠ Better but risky*).
- **Find GGUF on device**: scan common folders + file picker; validate GGUF magic,
  chat template and FIM support (no FIM → autocomplete disabled).
- Download from Hugging Face with resume + sha256 check; user picks the storage folder.

## Phases

- [ ] **F0 Skeleton** — Gradle project, WebView layout (code | chat, terminal toggle),
      CI builds APK with llama.cpp bundled, diagnostics card (device, RAM, CPU,
      `llama-server --version`, file access, storage volumes).
      *Done when:* APK installs on the Chromebook and diagnostics show llama-server OK.
- [ ] **F1 Model runtime** — LlamaService, HardwareProbe, ModelManager, first-run wizard,
      status bar (model, RAM, tok/s, unload).
      *Done when:* pick a model and get an answer to a test prompt.
- [ ] **F2 Editor + Chat + files** — file browser (new/rename/delete), CodeMirror tabs,
      save, chat with streaming + markdown, attach file/selection, code-block buttons
      *Insert / Replace selection / Save as*. Two panes side by side; tabs on narrow screens.
      *Done when:* ask for code in chat → save to SD card → open in editor.
- [ ] **F3 Autocomplete** — FIM via `/infill`, ghost text, Tab to accept, debounce, toggle.
      *Done when:* suggestions appear while typing in ≲ 1–2 s on 0.5B.
- [ ] **F4 Terminal** — JNI forkpty + xterm.js, starts in workspace, resize, multiple sessions.
      *Done when:* `ls`, `cd`, interactive programs work.
- [ ] **F6 GitHub (optional)** — OAuth Device Flow login, token in Android Keystore,
      JGit: clone / status / diff / commit / push / pull / branches, git marks in file browser.
- [ ] **F5 Polish** — settings (context, threads, temperature, model folder), theme,
      restore open files, error handling (model crashed, no space, …).

## Risks

- Small models write weaker code → user chooses model by hardware, clearly labelled.
- Android may kill the process under memory pressure → foreground service, auto-restart, notice.
- SD card access on ChromeOS may differ from phones → verified in F0 diagnostics.

## Release / secrets

Public repo: no keystore, tokens or passwords in git. CI secrets:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Without them CI signs with a throwaway debug key (APK then can't be updated in place).
