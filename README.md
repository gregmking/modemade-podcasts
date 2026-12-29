# Modemade Podcasts

An open-source Android podcast player in the Modemade family, adapted from the MIT-licensed [Earnest v1.4.4](https://github.com/gregmking/Earnest/tree/912af6a6726570c2b9c0cd25814bc62f30ea5088). This is an independent install, not an automatic upgrade or private-data migration.

The source port retains Earnest's subscriptions, RSS feeds, queue, media playback, downloads, video/PiP, transcripts and on-device transcription, chapters, notifications, Android Auto, Google Cast, widgets, local stats, backup and OPML. Podcast Index discovery requires separately provisioned optional build credentials. The primary Nothing-inspired surfaces consume the independent shared Nothing skin. Some specialized app widgets retain a token-adapted Material compatibility bridge (see architecture). Both flavors have passed the source regression suite and the real managed Android emulator UI suite. Host-rendered actual app screens verify the skin-specific presentation; physical-device playback, hardware integrations and signed skin switching remain verification work, not a claim of completed testing. See the parity checklist for exact automated evidence and remaining gates.

## Build

Android 13+, JDK 21, Android SDK 37.2. Clone recursively or run `git submodule update --init --recursive`. Use the checked-in wrapper:

```sh
./gradlew :app:assembleMaterialDebug :app:assembleNothingDebug
```

Debug APKs use separate identities; release flavors use the common application ID and are unsigned. No release has been published. Modemade is independently developed and not affiliated with Nothing or Google.

Each skin has its own adaptive icon and launch animation of the same original microphone: Pixel's carries the wave its player draws, and Nothing's is flat white with one red part and starts as a grid of dots. Both have a themed monochrome layer.

See [contribution instructions](CONTRIBUTING.md), [privacy](PRIVACY.md), [architecture](docs/architecture.md), [parity checklist](docs/feature-parity.md), [notices](NOTICE.md), and [MIT license](LICENSE).
