# Launch Play

Android client for a self-hosted [Downtify](https://github.com/henriquesebastiao/downtify) server. It plays the library on that server, searches from the phone, and keeps two skins.

The screenshots play recordings the rights holders allowed this repository to show: **The Contention** by Analog, and **Venerate** by Paria.

<p align="center">
  <img src="docs/player-launch.png" width="270" alt="Launch skin playing The Contention by Analog. Yellow PLAY mark, color cover, round transport buttons, cover centered under the buttons.">
  <img src="docs/player-eink.png" width="270" alt="E-ink skin playing Venerate by Paria. Paper background, black PLAY mark, grayscale cover, round transport buttons.">
</p>

<p align="center">
  <img src="docs/search-eink.png" width="270" alt="E-ink search for Venerate. The track by Paria is listed under In library, with the round transport buttons above.">
</p>

## Skins

Both skins live on the Server tab. The choice is saved on the phone. E-ink is the default.

| | E-ink | Launch |
|---|---|---|
| Paper | `#e7e2d4` | white |
| Ink | `#1a1a1a` | `#09090b` |
| Accent | ink | yellow `#facc15` |
| Rules | 1px | 2px, 4px hard shadow |
| Type | serif titles, JetBrains Mono labels | Inter titles |
| Covers | grayscale | color |

The launcher mark stays a black page with a play cutout.

## Playback

Round buttons sit under the wordmark and stay put when the page changes: previous, play or pause, next, shuffle, repeat. On the player, the cover is centered under that row.

Search takes a song name or a Spotify, YouTube, Deezer, or SoundCloud link. Tracks already in the library show up under **In library**. Likes, lyrics, radio, playlists, podcasts, and the download queue have their own tabs.

Genre chips filter songs, albums, and artists from the library already loaded on the phone. Blank genres stay under All. Downtify's web library has no genre query, so the filter does not ask the server for one.

Quality `auto` asks for Opus 160 off Wi-Fi. Playback uses the Downtify library, and `/api/stream/file` for a track that is not downloaded yet.

Package: `lol.llmfao.launchplay`. Minimum Android 8.0 (API 26).

## Connect a server

Launch Play does not ship a server address. A fresh install leaves the address empty. Open the Server tab, enter the URL of your Downtify server, and tap CONNECT. Pair from that tab when you want the phone named on the server. An address you save stays on that phone.

```bash
./gradlew :app:assembleDebug
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. The build needs JDK 17 and an Android SDK.

This repository does not contain Downtify, yt-dlp, or the official Downtify Android app. Downtify is AGPL-3.0. Launch Play only calls the server HTTP API.

## Blood

`core/` is Blood 0.0.27 source for video ids, Spotify URI normalization, stream URLs, and album track order. `liblaunchcore.so` is not in the APK. The phone runs the Kotlin `Catalog` object. Blood's TLS stack is unaudited and must not carry the device token.

## License

Original Launch Play code is [MIT](LICENSE).

Inter 4.1 and JetBrains Mono 2.304 are shipped unmodified under the [SIL Open Font License 1.1](OFL.txt). Inter and Inter UI are trademarks of rsms. JetBrains Mono is a trademark of JetBrains s.r.o.

The transport glyphs in `app/src/main/kotlin/lol/llmfao/launchplay/ui/Chrome.kt` use path data from Material Icons, Apache License 2.0. See [NOTICE](NOTICE).
