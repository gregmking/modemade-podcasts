# Architecture and initial decisions

Status: full source baseline imported; both-skin builds, regression and real-device verification are tracked separately.

## App identity and build matrix

One shared Android app with product flavor dimension skin (material, nothing). Release IDs are both com.gregmking.modemade.podcasts. Debug IDs are com.gregmking.modemade.podcasts.material.debug and com.gregmking.modemade.podcasts.nothing.debug, enabling parallel visual inspection and testing with isolated data. Earnest's com.gregmking.earnest is separate and untouched. Release style switches eventually require the same signing certificate, compatible version code and the same storage schema; release variants cannot coexist. No signing or publication is part of this milestone.

The wrapper, SDK and Kotlin/Compose toolchain are aligned with the Earnest v1.4.4 baseline (JDK 21, JVM 17 bytecode, minSdk 33, compileSdk 37.2, targetSdk 37). Pin the minimum dependencies actually needed.

## Ownership and boundaries

- App owns data: feed subscriptions, episode metadata, caches, downloads, local settings, history, parsing, persistence and network policy.
- App owns playback: Media3 service/session and persisted queue; screen actions go through a common controller. No skin-specific Media3 services.
- App owns presentation state: a skin-independent view model/state/action model for each feature; keep skin selection at composition/navigation boundaries.
- Modemade UI owns primitive design contracts, tokens and implementations, not podcast domain logic. Feature screens use shared semantic contracts. Deviate at selected screen layout boundaries when needed; keep behavior identical.
- No runtime skin chooser in this phase. Build flavors select implementation at compile time without parallel copies of feature code.
- Nothing OS-inspired implementation must use original UI work and appropriately licensed assets; do not ship OEM proprietary resources or imply endorsement.

## Shared library dependency

The app includes the public https://github.com/gregmking/modemade-ui Git repository as a submodule pinned to the reviewed commit 5cdcb71957decd1ffe6c63483cf72ebbd7f288cf, with Gradle includeBuild and explicit dependency substitution. CI and local builds will initialize the same recorded submodule commit with no private credentials. A stable versioned Maven artifact is a future decision, not a current dependency. Do not follow moving branches or publish incomplete dependency artifacts.

## Porting and behavior

Port verified, MIT-licensed app logic and tests from the pinned Earnest v1.4.4 reference (commit 912af6a6726570c2b9c0cd25814bc62f30ea5088), preserving notices and reporting behavior differences. New repository history and app identity are intentional; do not copy old repo history, local state, private signing configuration or keys. Public, license-reviewed runtime assets are explicitly listed in NOTICE.md. The old app remains independently maintained. The complete source port preserves the original feature implementations and regression tests. Skin-specific presentation improvements must share the same data, media session and actions. See [feature parity roadmap](feature-parity.md).

Data safety, minimal permissions, testable bounded decoding, private feed credential boundaries, reliable offline files and single session ownership are non-negotiable invariants. A later data migration/import is explicit and user-controlled, not automatic cross-app access. Scope and privacy docs must evolve with implemented features.

## Verification

Both skins must pass lint, unit tests and release assembly. Later add screenshot tests (light/dark, normal and large fonts, narrow/expanded screens), accessibility and behavior tests, and physical device tests including background playback and signed style switching. Review each PR; do not claim those later checks passed until executed.
