# Offline slideshow hardware validation

Test target: Akimart ZN-DP1002, Rockchip RK3326, Android 8.1 (API 27), firmware `SSA_Frame_20260721`.

| Check | Result on the frame |
| --- | --- |
| Install and launch | Standard USB ADB installed the signed APK. The app opened fullscreen. An upgrade with the same key retained the album. |
| Manual transfer and multi-select | Four fixtures were copied into Downloads over USB and selected through Android DocumentsUI. Three valid JPEGs appeared in the library. The invalid JPEG was skipped. |
| Independence from source files | The USB staging folder was moved away from its original path. After a force-stop and relaunch, all three imported images were still available. |
| Offline operation | Android reported `wifi_on=0` and `Active default network: none`. The signed package requests no Android permissions. |
| Slideshow | The delivered APK passed direct screen sampling. The frame showed all three distinct photos, sequential advancement, and a return to the first slide. Pixel samples verified both fade directions, portrait letterboxing, and the marker in the EXIF-rotated photo. |
| Library dialog | Playback held the same image through a 10-second removal confirmation. Canceling preserved all three photos and the slideshow resumed advancing. |
| Display behavior | The fullscreen app holds the screen on while playing. A sleep-button event can still turn off the device display. The frame’s normal wake action restored playback, and the install guide includes a USB wake command. |
| Stock startup | Android HOME resolves to Frameo. Automatic startup for the new app, recovery after a power cut, Home Assistant, MQTT, and Fruitsalad management remain later project work. |

Release: **0.1.2**. APK SHA-256: `38688afd72717276a3b0802d84641d1bb5064a44e2091947dfdf595d35bd2056`.

At the end of the manual-import validation, the frame was playing the three synthetic test images offline.

## Startup update 0.1.5

- Installed over the existing app and imported the three owner-supplied photos through the USB-staged Downloads folder. The playback test cards were removed.
- Verified that Android selected the slideshow as HOME and opened the album. The touchscreen **Restore Frameo at startup** command opened Frameo and restored its HOME selection. Then the slideshow was selected again for the cold-boot test.
- Before disconnecting power, the slideshow displayed the three-photo library. Wi-Fi was off, Android reported no active default network, and the original kernel boot identity was recorded.

The owner reported successful startup. The post-test USB check found a changed kernel boot ID, `sys.boot_completed=1`, and the slideshow both selected as HOME and resumed in the foreground. Wi-Fi was still off and Android had no active default network. Startup APK SHA-256: `5b9156a25b4efef57243cc14f49062d1cbfb6003ab2ad23cba62f23e1bcc5bad`.

## Bulk USB upload 0.1.6

The signed APK builds successfully. The Windows uploader passed a simulated USB exchange for a multi-file selection, including duplicate bytes in the PC selection. Its JVM staging test passed commit-marker enforcement, rejection of mismatched bytes, retry deduplication, and shared staging cleanup.

On the actual frame, the signed APK updated in place, the Windows uploader added one test photo without touching the frame’s screen, and the app reported that a second transfer of the exact same bytes was already in the album. The displayed album count stayed at four on retry. The slideshow remained the default HOME app. Wi-Fi was off with no active default network. APK SHA-256: `d0a7eb0dd4abc992e299e5caab109605bde25c81ddf307fb295e9200bad7ac47`.

The synthetic test photo was identified on screen and removed. The final album contains the owner's three photos. During cleanup Android reported Wi-Fi enabled with no active default network. Wi-Fi was switched off and the final reading confirmed no active default network and the slideshow as HOME.

## Home Assistant dashboard 0.1.7

Built the APK in the PicFrame project on D: using its packaged JDK and Android build tools and the existing private signing key. This release targets `http://192.168.0.119:8123/home-hub/home`. APK SHA-256: `5b1f0a7f48d17559d9697fbcb3df787143ea0f80425f598ef4451015b26693e7`.

The exact APK installed safely over USB. The device displayed the **Home Assistant** button at the bottom right, opened the dashboard, and showed the expected offline message. **Photos** returned to the existing album and playback advanced. Android still reports the slideshow as HOME, Wi-Fi off, and no active default network. Live Home Assistant login, dashboard rendering, and device control are pending.

[Installation](INSTALL.md) · [Hardware test reproduction](android/tests/README.md)
