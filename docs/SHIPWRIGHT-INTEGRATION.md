# Shipwright native-port integration — status and next work

## Current phase (this PR)
- Pinned source: https://github.com/Victorious93/Shipwright-Ports-V/tree/169134f3ff5cda2ba62ce6c30eba759f2a304b56
- Library N64 rows have an explicit compatibility action. Reuses GameLauncher.prepare for archives, then validates the uncompressed ROM with bounded streaming byte-order normalization, the pinned native CRC32C allowlist and version CRC.
- Reports the expected vanilla or Master Quest archive. Does not claim native play is available.
- Existing N64 launch remains unchanged. No ROMs, O2R game data, APKs, or signing keys are committed.
- JVM tests cover byte orders, recognized editions, rejected inputs and invalid checksums.

## Remaining before shipping one VictorLink64 APK

1. **Shipwright module:** repair and test the upstream Android BUILD_AS_LIBRARY path (application-only variant block currently unconditional; library BuildConfig version constants and resource namespace need checking). Use a pinned source dependency or reproducible AAR generated from the pinned fork, including submodule SHAs and patches, licenses and notices. Build arm64-v8a; leave existing VictorLink64 ABIs functional and gate native play on actual process ABI and GLES support.
2. **Native activity:** isolate SDL activity in an internal, non-exported dedicated process, remove upstream launcher intent filters and conflicting application manifest attributes. Audit native library names, C++ runtime, JNI and resource merges. Use explicit internal launch; avoid APK sandbox or a separate installed app. Verify target SDK 36 lifecycle and edge-to-edge behavior.
3. **ROM handoff:** use the existing SAF/import cache, validate again during handoff, copy the selected ROM atomically into a private staging directory, pass a controlled path to the extractor instead of reopening its picker. Use app-private native data root and preserve support file setup fixes. Do not expose arbitrary paths or request more permissions; retain vanilla/MQ distinctions.
4. **Extraction:** report progress, cancellation and actionable errors; ensure generated O2R archives are complete before marking ready, preserve existing saves and archive data, handle low disk space and interruption. Audit oversized input handling before native reads and cross-thread picker state. Keep temporary ROM copies out of durable saves.
5. **UI:** enable Play native only when runtime and ROM pass readiness checks; keep Play original. Keep native saves/config/mods separate from emulator states, optional user-approved migration, return to library, controller mapping and graphics settings.
6. **CI and release:** compile native module and all existing app variants, verify package content and licenses, prevent ROM/BIOS/game O2R inclusion while allowing engine-owned support resources, run JVM and instrumented tests, then device-test legal PAL MQ/vanilla ROMs, offline gameplay, controls, audio, saves, lifecycle, and all existing engines. Only publish a single full APK when integration is ready and tests pass.

No native integration or gameplay test is claimed in this phase. The compatibility detector is a preflight check, not proof of successful extraction.
