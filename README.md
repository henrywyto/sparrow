# Sparrow 麻雀計分

A mahjong score keeper that works offline, with no account and no tracking.

- **iPhone, iPad, Mac, Windows and Linux:** open **[henrywyto.github.io/sparrow](https://henrywyto.github.io/sparrow/)** and install it from the browser
- **Android 8.0 or later:** the Android app from [Releases](https://github.com/henrywyto/sparrow/releases), or the web app

![Sparrow in light, dark and Liquid Glass](docs/screenshots.png)

- **Four rule sets:** Hong Kong, Taiwanese, Japanese Riichi and Chinese Official
- **Three languages:** English, Traditional Chinese and Simplified Chinese
- **Three looks:** light, dark and Liquid Glass
- **Money** in Hong Kong dollars, Chinese yuan, New Taiwan dollars, Japanese yen or pounds, with who pays whom at the end
- Tick hand patterns or type the total; dealer, rounds and repeats are tracked for you
- Join a game partway through, and change the stakes or edit any hand at any time
- Win/loss graphs, player statistics, and results shared as a picture or exported as a PDF

The Android app looks for a new version on GitHub once a day and offers to install it. From Android 12, once you've
updated that way, later versions install by themselves on Wi-Fi while the phone is idle. Turn this off in **Settings > Updates**.

Sparrow only keeps score. It doesn't handle payments.

## Install the web app

- **iPhone and iPad:** in Safari, tap Share, then **Add to Home Screen**. Do this before your first game, because the Home Screen app keeps its own scores.
- **Mac:** in Safari, choose File, then **Add to Dock**.
- **Windows and Linux:** in Chrome or Edge, use the install button in the address bar.

Scores stay in that browser or phone. **Settings > Backup** saves them to a file, which the web and Android apps can both restore.

## Build the Android app

Open the folder in Android Studio, or run `./gradlew assembleRelease` with the Android SDK installed.
Tests need Java 21: `./gradlew testDebugUnitTest`. Screenshots go to `build/shots`.

- `core/` scoring rules, patterns, settlement and running totals (no Android code)
- `ui/` screens, themes and all three languages, side by side as `t("English", "繁體中文", "简体中文")`
- `EngineTest` checks the scoring; `AppTest` plays through the app

To add a currency, add a line to `currencies` in `core/Models.kt` and its name in `ui/Words.kt`,
then do the same in `web/core.js` and `web/app.js`.

### Signing

The release key isn't in this repository. Without it, release builds use your own debug key and won't
install over the published app. To sign with a key of your own, create `keystore.properties`:

```
storeFile=your.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

### Releasing

Raise `versionCode` and `versionName` in `app/build.gradle.kts`, describe the changes in `RELEASE_NOTES.md`, and push to `main`.
GitHub then tests, builds, signs and publishes the release (`.github/workflows/release.yml`). It needs two repository secrets:
`KEYSTORE_BASE64` (the keystore file as base64) and `KEYSTORE_PASSWORD`.

## The web app

`web/` is plain HTML, CSS and JavaScript with no build step. To try it: `python3 -m http.server -d web`, then open `localhost:8000`.

`core.js` is a port of the Android app's `core/`, so change both together. To check they agree:

1. `./gradlew testDebugUnitTest` writes the hand patterns (`web/patterns.js`) and 320 random games with their results
2. `node web/test/parity.mjs` checks that the web app gets the same results
3. `python3 web/test/play.py` plays through the web app in Safari's engine and Chrome

`web/publish.sh` puts the web app on the `gh-pages` branch, which GitHub Pages serves.

## Third-party work

- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant, Apache License 2.0
- Jetpack Compose, AndroidX and Kotlin libraries, Apache License 2.0
- Tile characters: a small subset of [LXGW WenKai TC](https://github.com/lxgw/LxgwWenkaiTC), SIL Open Font License 1.1

The licence texts are in `app/src/main/assets/licences` and `web/licences`.
