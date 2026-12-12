# SBR Recruit Lens Community

Public development workspace for the Android document reader and evidence-review application. Baseline: V2.1 Auto Workspace. Native OCR and MNN are local; Google Sheets/Drive import is optional and read-only. Use synthetic documents for all development and testing. The app is not a hiring decision engine.

## Build
- Java 17, Gradle 8.9, Android SDK 35, NDK 28.2.13676358 for MNN.
- Core tests: `sh integration/test.sh`.
- Offline build: `gradle :app:assembleDebug`.
- Native build: `bash native/build.sh && gradle -PnativeEngine :app:assembleDebug`.
- GitHub Actions builds and verifies debug APKs; UI smoke is a separate job. Artifacts retained one day. Debug APKs are not production signed and must not replace an existing differently signed installation.

## Separation
All general Android development, core tests, OCR/model runtime, and generic Connect logic live here. Organization-specific OAuth setup, signing keys, protected release workflow, and internal documentation stay private. No applicant data, account tokens, private Git history, model binaries, or signing credentials are imported. Community builds do not redistribute third-party provider marks; names still identify integrations. Model and dependency licenses apply independently. License for project source is pending owner selection; public visibility alone is not an open-source license.

## Status
Qwen3.5 4B integration needs device validation. Gemma LiteRT-LM and Typhoon GGUF support are not yet implemented. No external inference API is required. Do not use real applicant data for QA.
