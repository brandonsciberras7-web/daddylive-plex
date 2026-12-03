# DaddyLive TV — Android TV website browser

Native, TV-remote-oriented Plex-inspired channel browser with website-based playback.

## Build
1. Install Android Studio (with Android SDK Platform 35 and JDK 17).
2. Open the `DaddyLiveTV` folder as a Gradle project and let Gradle sync.
3. Select **Build > Build APK(s)**, or run `gradle assembleDebug` with Gradle 8.9 installed.
4. Install `app/build/outputs/apk/debug/app-debug.apk` on Android TV using `adb install -r ...`.

## Behavior
- Loads `https://daddylive.app/channels` in a background WebView and discovers same-domain links from the page DOM.
- Uses keyword-based category guesses (Football, Basketball, Motorsport, Sports, News, Entertainment, International, Other).
- Displays a four-column channel grid and sidebar; D-pad focus highlights tiles.
- Press **OK** to open a channel page in a full-screen WebView; **Back** returns to the catalog.
- Long-press **OK** on a channel tile to toggle favorite; favorites are stored locally.
- Search uses the TV keyboard; submit to filter.
- **Open original channel directory** is a fallback if extraction fails.

## Known limitations
- Website not accessible from the authoring environment, so extraction and playback are **unverified**. Site changes, bot protection, nested iframes, DRM, pop-ups, geo restrictions or TV WebView codec limitations may prevent functionality.
- Discovery only follows HTTPS links on the specified domain; it does not bypass protections or extract hidden stream URLs.
- Channel grouping is heuristic, not verified program metadata. Some channel names may be miscategorized or absent.
- No EPG, logos, proxy, ad-blocking or stream extraction. This is not affiliated with Plex or the website.
- The target SDK is 28 for broad embedded WebView behavior; update and test against current Android and Play policy requirements before distribution.
- Use only content you are authorized to access.

## Testing checklist
- Open channel directory; check number and accuracy of discovered links.
- Navigate sidebar, tiles, and search with a physical TV remote.
- Test Back, favorites, and full-screen website playback on target device.
- Check WebView fullscreen video behavior; websites requiring a custom HTML5 fullscreen implementation may need further work.
