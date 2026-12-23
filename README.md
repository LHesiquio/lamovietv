# LaMovie TV (Android TV)

Unofficial native Android TV app for browsing and streaming the lamovie.org catalog. No login/sign-up; favorites are stored locally.

## Download
- Latest release: https://github.com/LHesiquio/lamovietv/releases/latest
- APK v1.0.0: https://github.com/LHesiquio/lamovietv/releases/download/v1.0.0/LaMovieTV-v1.0.0.apk

Install on Android TV / Android 7.0+ (sideload; the release APK is debug-signed): open the downloaded APK on the device, or run `adb install -r LaMovieTV-v1.0.0.apk`.

## Features
- **Home in the lamovie.org style**: sidebar navigation (Home, Movies, Series, Anime, Upcoming, Favorites), header with logo, search bar and Settings shortcut, hero slider with thumbnails, and section rows (Recently added movies, Recently added series, Updated series, Recently added anime, Upcoming). Each row paginates 21 items at a time as you scroll.
- **Cards** with certification, languages, TMDB badge + rating, year, title and original title. Long-press (or the MENU key) toggles favorite.
- **Movies / Series / Anime / Upcoming**: paginated grid (21 items per page).
- **Search** (min. 3 characters, paginated).
- **Detail screen** with poster, backdrop, original title, metadata (release date, genres, rating, votes, runtime, languages), overview, and seasons/episodes for series and anime.
- **Native playback** with ExoPlayer/Media3 (HLS/MP4 at the highest available quality): a hidden WebView resolves the embed stream and ExoPlayer plays it fullscreen; if no embed can be resolved, it falls back to the previous WebView player.
- **Local favorites** (SharedPreferences).
- **Bounded cache**: Coil/OkHttp image and HTTP caches have size caps, and the WebView cache is cleared when leaving the player. "Clear cache" button in Settings.
- Bundled `endpoints.json` (version 2) plus a downloadable override ("Update endpoints" button). The override is only used when its version is >= the bundled one. The "Check for app update" button opens the latest GitHub release.

## Updates (configured repository)
`app/src/main/assets/endpoints.json` points to `LHesiquio/lamovietv`:
- `endpoints_url`: `https://raw.githubusercontent.com/LHesiquio/lamovietv/main/app/src/main/assets/endpoints.json`
- `releases_url`: `https://api.github.com/repos/LHesiquio/lamovietv/releases/latest`

If you fork the project, replace `LHesiquio/lamovietv` with your own `user/repo`.

## Build / test
Requires JDK 17 + Android SDK (platform 34).

```bash
# with Android Studio: open the folder and run on an Android TV device/AVD
# or with the SDK installed:
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a real TV: enable network debugging/ADB on the TV and run `adb connect <ip>:5555`.

## License
The source code of this project is released under the **MIT License** (see [`LICENSE`](LICENSE)).

The **Work Sans** font bundled in `app/src/main/res/font/` is licensed under the **SIL Open Font License 1.1** (see [`licenses/WorkSans-OFL.txt`](licenses/WorkSans-OFL.txt)).

### Notice
Unofficial personal project, not affiliated with or endorsed by lamovie.org or the owners of its content. The name, logo, catalog, trademarks and displayed content belong to their respective owners. The API used is not public/official; if routes change, update `endpoints.json` (or the override from Settings). Embeds are provided by third parties; the app tries to resolve them automatically and uses the WebView player as a fallback. `search` requires at least 3 characters (API limitation).
