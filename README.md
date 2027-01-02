# Modemade Podcasts

**A podcast player for the shows you follow.**

Modemade Podcasts plays podcasts from any public or private feed. It is free and open source.

[![Latest release](https://img.shields.io/github/v/release/gregmking/modemade-podcasts?style=flat-square&label=release&color=3DDC84)](https://github.com/gregmking/modemade-podcasts/releases/latest) [![Android 13+](https://img.shields.io/badge/Android-13%2B-3DDC84?style=flat-square)](#get-the-app) [![MIT license](https://img.shields.io/badge/license-MIT-222222?style=flat-square)](LICENSE) [![Build status](https://github.com/gregmking/modemade-podcasts/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/gregmking/modemade-podcasts/actions/workflows/ci.yml)

## Three looks

Every release comes in three versions with the same features. One follows Google's Material 3 Expressive design for Pixel phones, one is made for Nothing phones, and one follows Samsung's One UI. Each of them runs on any phone with Android 13 or newer.

### Pixel

<img src="docs/readme/pixel-player.png" width="240" alt="Player in the Pixel look, with the episode cover and chapters"> <img src="docs/readme/pixel-show.png" width="240" alt="Show page in the Pixel look, with its episodes"> <img src="docs/readme/pixel-recap.png" width="240" alt="First page of the yearly recap in the Pixel look">

### Nothing

<img src="docs/readme/nothing-player.png" width="240" alt="Player in the Nothing look, with the time left in large dots"> <img src="docs/readme/nothing-show.png" width="240" alt="Show page in the Nothing look, with its episodes"> <img src="docs/readme/nothing-recap.png" width="240" alt="First page of the yearly recap in the Nothing look, with a dot for each day">

### One UI

<img src="docs/readme/oneui-player.png" width="240" alt="Player in the One UI look"> <img src="docs/readme/oneui-show.png" width="240" alt="Show page in the One UI look"> <img src="docs/readme/oneui-recap.png" width="240" alt="First page of the yearly recap in the One UI look">

*The shows and covers shown are examples.*

## Features

- Find shows by name, browse charts and categories, add a feed address or import an OPML file
- Queue episodes and download them for offline listening
- Change the speed, trim silence, make voices clearer and set a sleep timer
- Chapters and transcripts, including transcripts made on your phone with a speech model you download
- Audio and video episodes, with Android Auto and Google Cast
- Home screen widgets for what is playing and what is up next
- Listening statistics, a yearly recap and library backups

## Get the app

1. Open the [latest release](https://github.com/gregmking/modemade-podcasts/releases/latest).
2. Download the file ending in `Pixel.apk`, `Nothing.apk` or `OneUI.apk`.
3. Open it on your phone and allow the install if Android asks.

Modemade Podcasts needs Android 13 or newer.

You can switch looks at any time by installing another file over the one you have. Your shows, progress and settings stay.

## Privacy

There are no accounts, ads or analytics. The app connects to publishers for feeds and episodes, to Apple Podcasts for charts of popular shows, and to Podcast Index when you search for shows or browse Discover. Transcripts made on your phone stay there. See the [privacy notes](PRIVACY.md).

## Build it yourself

```sh
git clone --recurse-submodules https://github.com/gregmking/modemade-podcasts.git
cd modemade-podcasts
./gradlew :app:installMaterialDebug :app:installNothingDebug :app:installOneuiDebug
```

This needs JDK 21 and Android SDK 37.2. `material` is the Pixel look. Searching for shows by name needs your own Podcast Index key; feed addresses and OPML work without one. The [contributing guide](CONTRIBUTING.md) covers setup, tests and pull requests.

## More from Modemade

[Music](https://github.com/gregmking/modemade-music) · [Podcasts](https://github.com/gregmking/modemade-podcasts) · [Voice](https://github.com/gregmking/modemade-voice) · [Search](https://github.com/gregmking/modemade-search) · [Reader](https://github.com/gregmking/modemade-reader) · [Shared design system](https://github.com/gregmking/modemade-ui)

[MIT license](LICENSE) · [Third-party notices](NOTICE.md) · Not affiliated with Google, Nothing or Samsung.
