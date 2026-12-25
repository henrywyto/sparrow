# Sparrow 麻雀計分

A mahjong score keeper for Android 8.0 and later. It works offline and asks for no permissions.

![Sparrow in light, dark and Liquid Glass](docs/screenshots.png)

- **Four rule sets:** Hong Kong, Taiwanese, Japanese Riichi and Chinese Official
- **Two languages:** English and Traditional Chinese
- **Three looks:** light, dark and Liquid Glass
- **Money** in Hong Kong dollars or pounds, with who pays whom at the end
- Tick hand patterns or type the total; dealer, rounds and repeats are tracked for you
- Join a game partway through, and change the stakes or edit any hand at any time
- Win/loss graphs, player statistics, and results shared as a picture or exported as a PDF

Sparrow only keeps score. It doesn't handle payments.

## Install

Download the APK from [Releases](https://github.com/henrywyto/sparrow/releases) and open it on your phone.

## Build

Open the folder in Android Studio, or run `./gradlew assembleRelease` with the Android SDK installed.
Tests need Java 21: `./gradlew testDebugUnitTest`. Screenshots go to `build/shots`.

- `core/` scoring rules, patterns, settlement and running totals (no Android code)
- `ui/` screens, themes and both languages, side by side as `t("English", "中文")`
- `EngineTest` checks the scoring; `AppTest` plays through the app

To add a currency, extend `currencies`, `hkStakes`, `roundings` and `withStakesFor` in `core/Models.kt`,
and its name in `ui/Words.kt`.

### Signing

The release key isn't in this repository. Without it, release builds use your own debug key and won't
install over the published app. To sign with a key of your own, create `keystore.properties`:

```
storeFile=your.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

## Third-party work

- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant, Apache License 2.0
- Jetpack Compose, AndroidX and Kotlin libraries, Apache License 2.0
- Tile characters: a small subset of [LXGW WenKai TC](https://github.com/lxgw/LxgwWenkaiTC), SIL Open Font License 1.1

The licence texts are in `app/src/main/assets/licences`.
