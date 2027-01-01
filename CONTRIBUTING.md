# Contributing

## Setup

Install JDK 21 and Android SDK 37.2 (Android 17 QPR2; the Compose dependencies require the minor API level). Use the included Gradle 9.9.4 wrapper from the repository root. Set the SDK path using Android Studio or an untracked local.properties. Source/target bytecode is JVM 17. Credentials and custom signing are not needed to build or test.

```sh
./gradlew :app:lintMaterialDebug :app:lintNothingDebug :app:lintOneuiDebug :app:testMaterialDebugUnitTest :app:testNothingDebugUnitTest :app:testOneuiDebugUnitTest :app:assembleMaterialDebug :app:assembleNothingDebug :app:assembleOneuiDebug --console=plain
```

Use gradlew.bat on Windows. CI runs the same lint, per-flavor tests and debug builds. Release builds are made only for a release, by the Release check workflow: start it from the Actions tab on `main`, or push a version tag. It signs and publishes nothing. APKs are under app/build/outputs/apk/<flavor>/<buildType>/.

To smoke-test on Android 13 or newer:

```sh
./gradlew :app:installMaterialDebug :app:installNothingDebug :app:installOneuiDebug
```

The debug app labels identify the respective flavor; each debug app has its own application ID/data. The app uses separate flavor names and storage. The release builds share one application ID and signing key, so one can be installed over another. Gradle builds them unsigned; the maintainer signs and publishes them for a release.

## Trying it on a phone over Wi-Fi

Turn on Wireless debugging in the phone's developer options, choose Pair device with pairing code, and use the addresses it shows. The pairing address and the connection address have different ports. A computer needs pairing once.

```sh
adb pair <address>:<pairing port>
adb connect <address>:<port>
./gradlew :app:installNothingDebug
./gradlew :app:connectedNothingDebugAndroidTest
```

The last command runs the device tests on every phone that is connected. Every look installs on any phone, beside the others.

## Project structure

- app/src/main: platform host and skin-independent code (source-ported podcast features).
- app/src/material, app/src/nothing and app/src/oneui: per-flavor resources and skin-specific renderer wiring.
- app/src/plain: what Nothing and One UI share in place of Material 3.
- app/src/materialDebug, app/src/nothingDebug and app/src/oneuiDebug: debug-only launcher names.
- app/src/test: JVM tests shared by every flavor.
- gradle/libs.versions.toml: pinned dependencies shared with the Modemade ecosystem.

Initialize the pinned Modemade UI submodule with `git submodule update --init --recursive`. Gradle composite dependency substitution selects the recorded version; each flavor consumes its matching skin. Optional Podcast Index credentials may be configured locally as `podcastindex.key` and `podcastindex.secret` in untracked local.properties (or environment variables PODCASTINDEX_KEY/PODCASTINDEX_SECRET). Without them search is unavailable; direct feed and OPML flows work. Never commit credentials.

Use focused branches and PRs into main. Verify each issue against the code, add regression tests, run CI on every flavor, and request independent review before merging. Report what could not be verified. Avoid duplicate skin-specific state or services, unnecessary libraries, unsupported feature claims, copied OEM assets, and app signing or release activity outside a release task.

Earnest v1.4.4 was the behavioral reference, never a dependency; its repository has since been deleted. When bringing in code or assets from elsewhere, preserve applicable original copyright, license, attribution and regression tests. Do not copy local configuration or credentials. See the [architecture](docs/architecture.md) and [roadmap](docs/feature-parity.md).
