# Local Smart Photo Frame architecture

## Offline release

The slideshow opens a fullscreen album and cycles through photos automatically. Each change fades out the current photo and fades in the next. The app preserves aspect ratio and keeps the entire imported album on-device. The display stays on during playback. Photos can be transferred over USB and imported as private, display-sized copies. Slideshow playback and USB transfer work offline.

Unattended boot and crash recovery get their own hardware validation. The **Home Assistant** button opens a separate dashboard screen, and **Photos** returns to the album.

The Android target is the discovered Akimart ZN-DP1002 with Android 8.1 (API 27), roughly 1 GiB of RAM, and a 1280 × 800 touchscreen. A signed, standalone APK installed alongside Frameo and launched through standard USB ADB. Test the optional HOME role on this firmware before making it the default. [Device evidence](RESEARCH.md)

## Later photo management and caching

Fruitsalad hosts the photo library in Docker with persistent storage. The admin interface accepts uploads and can import from an existing host folder mounted read-only. It manages albums and generates display-sized copies. The frame syncs the selected album from a configurable local HTTP API and plays from its on-device cache.

The app stages new or changed images and verifies they are readable before switching to the new album snapshot. A failed sync or insufficient storage leaves the last complete album available. A bounded download worker and two display-sized decoded images are sufficient for the slideshow and transitions.

## Dashboard and network

The dashboard activity loads `http://192.168.0.119:8123/home-hub/home` in WebView on demand. The slideshow pauses while the dashboard is open. Returning destroys the WebView and resumes the photo sequence, while cookies and origin-scoped browser storage remain available for Home Assistant sessions. Home Assistant handles account permissions. Sign-in, touchscreen control, and WebSocket operation still need a live test on Isolated IoT.

The UniFi internet block applies to the frame. Allow the frame to reach Fruitsalad's photo API, Home Assistant, and local DNS or NTP as needed. The frame must pass the daily-use checks with its outbound internet access blocked.

## Validation order

1. Install and launch a minimal signed APK through authorized USB ADB.
2. Run the slideshow and exercise Home Assistant on the actual touchscreen.
3. Verify full-album sync, cached playback through a server outage, boot into the app, and recovery after power loss.
4. Repeat with internet access blocked for the frame. The original project requirements also include MQTT commands, device telemetry, crash recovery, and optional settings. The first-release interaction requested for Home Assistant is the corner button.
