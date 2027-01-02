# Modemade Podcasts agent guidance

Read README.md, CONTRIBUTING.md and docs/architecture.md before material changes. The project is a fresh app, separate from Earnest. The app is source-ported from the pinned Earnest v1.4.4 baseline; visual adaptation and verification remain separate from feature code.

## Build and validation

- Use the checked-in wrapper (JDK 21; JVM 17 output) and version catalog in gradle/libs.versions.toml. Android 13+; verify compile/target settings in app/build.gradle.kts.
- Run every variant: ./gradlew :app:lintMaterialDebug :app:lintNothingDebug :app:lintOneuiDebug :app:testMaterialDebugUnitTest :app:testNothingDebugUnitTest :app:testOneuiDebugUnitTest :app:assembleMaterialDebug :app:assembleNothingDebug :app:assembleOneuiDebug --console=plain. Release builds are made only for a release, by the Release check workflow: start it from the Actions tab on `main`, or push a version tag. It signs and publishes nothing.
- Debug variants install independently. Gradle builds release variants unsigned, and the maintainer signs them for a release. They must retain the same application ID and version schema across styles.
- Verify root causes against current code; add focused tests; review the actual diff. Distinguish CI, local builds, and physical-device checks.
- Keep secrets, signing materials, local config, generated outputs and copied proprietary assets out of commits.

## Architectural guardrails

Keep app-owned state, repository, persistence, media service and command routing independent of the visual style. Every flavor must consume the same domain implementation; no duplicated players, databases, network stacks, or persistence keys. Use the pinned Modemade UI submodule and its composite Gradle dependency; never follow a moving branch without review. Use semantic shared UI contracts; permit screen-level layout differences only through narrow renderer boundaries, not forked feature/business code. The Nothing and One UI builds stay free of Material 3 (`checkSkinIsolation` checks it).

The following invariants apply to the source-ported features and future work:

- Media3 service owns session, persisted queue and playback; route UI, auto, widget and other external controls consistently. Preserve resume, manual/automatic queue, background/foreground lifecycle, and audio focus behavior.
- Feed and metadata requests require decoded byte/parser bounds and cancellation preservation. Failed/incomplete responses must not replace cached episodes or validators. Private feed Basic auth must be HTTPS-only, challenge/origin/realm-scoped; no credentials in logs, fixtures, redirects or backups.
- Resume partial downloads only after checking Content-Range, total and byte count; don't publish incomplete files. Preserve shared audio lifecycle and transcript alignment. Keep transcription offline, independent foreground IDs and Stop controls, bounded payloads.
- Define and test Room migrations, backup/import semantics and data safety. Do not use destructive migration to paper over schema errors; exclude secrets/downloads/sensitive caches from backup. Separate app identity means no implicit Earnest storage access.
- Request permissions only when functionality requires them. Add no telemetry or external account without explicit product review. Keep strings in resources; test accessibility, large text, light/dark, RTL and adaptive layouts for every skin.
- Preserve origin and license notices for imported code/assets. Design inspirations do not authorize copying OEM proprietary components, fonts or logos.

Use targeted PRs into main; no merge, tag, signing, or publish without owner direction.
