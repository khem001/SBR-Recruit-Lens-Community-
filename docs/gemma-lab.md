# Gemma LiteRT experimental device gate

Branch feature/gemma-litert only. Official runtime com.google.ai.edge.litertlm:litertlm-android:0.18.0, CPU, 1024 context. AGP 8.13.2 / Gradle 8.13 / Kotlin 2.3.0 are intentionally isolated from the successful main build. Model revision 28299f30ee4d43294517a4ac93abd6163412f07f, size 3659530240 bytes and SHA-256 pinned from https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/blob/28299f30ee4d43294517a4ac93abd6163412f07f/gemma-4-E4B-it.litertlm . No weights embedded. Uses existing worker and unloads MNN before LiteRT; CPU only until real device tests. Cancellation is checked between probes, not inside a blocking native generation. Partial downloads are deleted, not resumed. Existing valid file is checked before inference. Model backup does not include this experimental file yet.

No automatic document routing, vision, GPU, scoring, or production readiness claims. Device acceptance requires synthetic Thai/English exact-copy and extraction/evidence tests, latency/PSS/thermal measurement, cancellation/recovery, repeated loading and switching, and large portfolio batches; do not merge until build and device checks succeed. Typhoon GGUF remains pending separate compatible runtime integration.

Reference: https://developers.google.com/edge/litert-lm/android and https://developer.android.com/build/kotlin-support .
