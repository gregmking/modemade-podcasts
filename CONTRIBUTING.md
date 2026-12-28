# Contributing

## Setup

Install JDK 21 and Android SDK 37.2 (Android 17 QPR2; the Compose dependencies require the minor API level). Use the included Gradle 9.9.4 wrapper from the repository root. Set the SDK path using Android Studio or an untracked local.properties. Source/target bytecode is JVM 17. Credentials and custom signing are not needed to build or test.

```sh
./gradlew :app:assembleMaterialDebug :app:assembleNothingDebug
./gradlew :app:lintMaterialRelease :app:lintNothingRelease :app:testMaterialDebugUnitTest :app:testNothingDebugUnitTest :app:assembleMaterialRelease :app:assembleNothingRelease --console=plain
```

Use gradlew.bat on Windows. The latter checks the same release lint, per-flavor tests and unsigned builds as CI. APKs are under app/build/outputs/apk/<flavor>/<buildType>/.

To smoke-test on Android 13 or newer:

```sh
./gradlew :app:installMaterialDebug :app:installNothingDebug
```

Both debug app labels identify the respective flavor; each debug app has its own application ID/data. The placeholder displays its flavor and works in light and dark mode. Release builds are unsigned and share a single application ID, so choosing between signed release APKs later will replace that app in place, provided signing identity and upgrade-compatible version are the same. There is no release publishing workflow.

## Project structure

- app/src/main: platform host and skin-independent code (currently the placeholder).
- app/src/material and app/src/nothing: per-flavor resources and future renderer wiring.
- app/src/materialDebug and app/src/nothingDebug: debug-only launcher names.
- app/src/test: JVM tests shared by both flavors.
- gradle/libs.versions.toml: pinned dependencies shared with the Modemade ecosystem.

Modemade UI integration is deliberately deferred until its API is established and a specific commit can be pinned via the approved Git submodule/composite build strategy.

Use focused branches and PRs into main. Verify each issue against the code, add regression tests, run CI on both flavors, and request independent review before merging. Report what could not be verified. Avoid duplicate skin-specific state or services, unnecessary libraries, unsupported feature claims, copied OEM assets, and app signing or release activity outside a release task.

Treat [Earnest v1.4.4](https://github.com/gregmking/Earnest/releases/tag/v1.4.4) as a behavioral reference, not a dependency. When bringing code or assets across, preserve applicable original copyright, license, attribution and regression tests. Do not copy local configuration or credentials, and do not modify Earnest. See the [architecture](docs/architecture.md) and [roadmap](docs/feature-parity.md).
