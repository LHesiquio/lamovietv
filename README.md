# LaMovie TV APK for Android TV — Unofficial LaMovie Client (Download)

**LaMovie TV** is a free, open-source native Android TV app for browsing and streaming the lamovie.org catalog. Download the latest **LaMovie TV APK** for Android TV from GitHub Releases — no login or account required, with local favorites and a fast TV-friendly interface.

- **Download latest release:** https://github.com/LHesiquio/lamovietv/releases/latest
- **Direct APK download (v1.1.0):** https://github.com/LHesiquio/lamovietv/releases/download/v1.1.0/LaMovieTV-v1.1.0.apk
- **Source code:** https://github.com/LHesiquio/lamovietv
- **License:** MIT (open source)

## What is LaMovie TV?

LaMovie TV is an unofficial Android TV client inspired by the lamovie.org interface. It brings the catalog to Android TV with D-pad navigation, a hero slider, category rows, paginated movie/series/anime grids, search, detail pages, episodes, seasons and native video playback powered by ExoPlayer (Media3).

## Download and install LaMovie TV APK on Android TV

1. Download **LaMovieTV-v1.1.0.apk** from the [Releases page](https://github.com/LHesiquio/lamovietv/releases/latest).
2. On your Android TV or Android device, enable **Install unknown apps** for your file manager/browser.
3. Open the downloaded APK and install **LaMovie TV**.
4. Launch the app from your Android TV launcher and enjoy.

Requirements: **Android 7.0 (API 24) or newer**, designed for Android TV (landscape, D-pad remote). The release APK is debug-signed for easy sideloading.

You can also install via ADB:

```bash
adb install -r LaMovieTV-v1.1.0.apk
```

For a real TV with network debugging enabled:

```bash
adb connect <tv-ip>:5555
adb install -r LaMovieTV-v1.1.0.apk
```

## Features

- **Home in the lamovie.org style**: sidebar navigation (Home, Movies, Series, Anime, Upcoming, Favorites), header with logo, search bar and Settings shortcut, hero slider with thumbnails, and section rows (Recently added movies, Recently added series, Updated series, Recently added anime, Upcoming).
- **Poster cards** with certification, audio languages, TMDB badge + rating, year, title and original title. Long-press (or the MENU key) toggles favorite.
- **Movies / Series / Anime / Upcoming**: paginated grid (21 items per page).
- **Search**: find movies, series and anime by title (minimum 3 characters, paginated).
- **Detail screen** with poster, backdrop, original title, metadata (release date, genres, rating, votes, runtime, languages), overview, and seasons/episodes for series and anime.
- **Watched episodes & large seasons**: clicking an episode marks it as watched (`VISTO`); episodes are shown in a fast 2-column virtualized grid and season chips scroll horizontally, so long seasons (20+ episodes) stay easy to browse with the remote.
- **Native playback** with ExoPlayer/Media3 (HLS/MP4 at the highest available quality): a hidden WebView resolves the embed stream and ExoPlayer plays it fullscreen; if no embed can be resolved, it falls back to the WebView player.
- **Auto-play next episode**: when an episode ends, the next episode of the loaded season is resolved and played automatically.
- **Resume playback**: the current minute of a movie or episode is saved automatically and restored when you open it again (native playback; not available in the WebView fallback).
- **Local favorites** stored on the device (SharedPreferences).
- **Bounded cache**: Coil/OkHttp image and HTTP caches have size caps, and the WebView cache is cleared when leaving the player. "Clear cache" button in Settings.
- **Self-updating endpoints**: bundled `endpoints.json` (version 2) plus a downloadable override ("Update endpoints" button); the override is only used when its version is >= the bundled one. The "Check for app update" button opens the latest GitHub release.

## FAQ

### Is LaMovie TV free?
Yes. LaMovie TV is free and open source under the MIT License.

### Is LaMovie TV available on Google Play?
No. LaMovie TV is distributed as an APK through GitHub Releases only. Install it by sideloading the APK or using ADB.

### What Android version do I need?
Android 7.0 (API 24) or newer. It is designed for Android TV with a remote/D-pad, but can be installed on Android devices that allow sideloading.

### Is LaMovie TV official?
No. This is an unofficial personal project, not affiliated with or endorsed by lamovie.org or the owners of its content. The name, logo, catalog, trademarks and displayed content belong to their respective owners.

### Where can I download the latest LaMovie TV APK?
Always from the official GitHub Releases page: https://github.com/LHesiquio/lamovietv/releases/latest

## Updates (configured repository)

`app/src/main/assets/endpoints.json` points to `LHesiquio/lamovietv`:

- `endpoints_url`: `https://raw.githubusercontent.com/LHesiquio/lamovietv/main/app/src/main/assets/endpoints.json`
- `releases_url`: `https://api.github.com/repos/LHesiquio/lamovietv/releases/latest`

If you fork the project, replace `LHesiquio/lamovietv` with your own `user/repo`.

## Build from source

Requires JDK 17 + Android SDK (platform 34).

```bash
# with Android Studio: open the folder and run on an Android TV device/AVD
# or with the SDK installed:
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

The source code of this project is released under the **MIT License** (see [`LICENSE`](LICENSE)).

The **Work Sans** font bundled in `app/src/main/res/font/` is licensed under the **SIL Open Font License 1.1** (see [`licenses/WorkSans-OFL.txt`](licenses/WorkSans-OFL.txt)).

## Notice

Unofficial personal project, not affiliated with or endorsed by lamovie.org or the owners of its content. The name, logo, catalog, trademarks and displayed content belong to their respective owners. The API used is not public/official; if routes change, update `endpoints.json` (or the override from Settings). Embeds are provided by third parties; the app tries to resolve them automatically and uses the WebView player as a fallback. `search` requires at least 3 characters (API limitation).
