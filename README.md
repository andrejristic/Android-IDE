# Android IDE

Code editor + chat + terminal for Android, with a local LLM (llama.cpp) built in.
Runs offline on arm64 devices, down to a 4 GB Chromebook.

**Status:** early development — see [PLAN.md](PLAN.md).

## Build

APKs are built by GitHub Actions ([.github/workflows/build.yml](.github/workflows/build.yml)):
push to `main` → download the APK from the run's artifacts.

Local build (needs Android SDK, JDK 17, Gradle 8.11):

```sh
bash scripts/fetch-llama.sh   # fetches llama.cpp Android binaries into jniLibs
gradle assembleRelease
```

## Third-party

- [llama.cpp](https://github.com/ggml-org/llama.cpp) — MIT, bundled as prebuilt Android binaries.
