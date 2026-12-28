# Modemade Podcasts

An experimental, open-source Android podcast player in the Modemade family.

**Status: project foundation only.** The app currently launches a neutral placeholder screen. Feed discovery, subscriptions, playback, downloads, and the two visual styles are not implemented yet. This is a separate project inspired by [Earnest](https://github.com/gregmking/Earnest), not its upgrade or replacement.

The intended Material 3 Expressive and independently developed Nothing OS-inspired frontends will share one podcast app and consume [Modemade UI](https://github.com/gregmking/modemade-ui). This project is not affiliated with or endorsed by Nothing or Google.

## Build

Android 13+ (API 33), JDK 21, Android SDK 37.2 and its platform/build tools. Use the checked-in Gradle wrapper.

```sh
./gradlew :app:assembleMaterialDebug :app:assembleNothingDebug
```

On Windows run `gradlew.bat` instead. Both debug flavors can be installed side by side alongside Earnest, with independent storage. See [CONTRIBUTING.md](CONTRIBUTING.md) for CI commands and unsigned release builds.

## Development

- [Architecture and decisions](docs/architecture.md)
- [Feature parity roadmap](docs/feature-parity.md), tracking the Earnest 1.4.4 reference
- [Privacy scope](PRIVACY.md)
- [Security reporting](SECURITY.md)
- [Contribution and build instructions](CONTRIBUTING.md)

No public APK releases or production signing are configured yet.

Licensed under the [MIT License](LICENSE).
