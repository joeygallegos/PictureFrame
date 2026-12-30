# Local Smart Photo Frame plan

## Phase 1 — offline slideshow

- **Photos** — Cycle through the selected album automatically with fade-out and fade-in transitions. Preserve image aspect ratios, keep the entire selection available offline, and leave the display running continuously.
- **Library** — Transfer photos manually over USB and import them using the Android picker. Keep optimized, aspect-preserving copies in the app’s private storage.
- **Network** — Keep the frame offline while building and testing playback.

## Later phases

- Host the photo library on Fruitsalad, with uploads, folder imports, and a local synchronization API.
- Validate the **Home Assistant** dashboard and sign-in after the frame joins Isolated IoT. Keep internet access blocked in UniFi.

## Implementation and verification

| Order | Status | Work and completion check |
| --- | --- | --- |
| 1 | Done | Confirm the exact SoC, board family, Android API, firmware, and USB ADB connection. See [RESEARCH.md](RESEARCH.md). |
| 2 | Done | The signed, permission-free test APK installed through standard USB ADB and reached the resumed activity. Android still resolves HOME to Frameo. |
| 3 | Done | Built a manual on-device library and a one-click Windows bulk USB uploader. Hardware tests verified direct import and skipped an identical repeat without changing the album size. |
| 4 | Done | Verified full-screen playback, fades, aspect preservation, and looping through all three imported images with Wi-Fi disabled and the USB source files moved. [Hardware validation](VALIDATION.md) |
| 5 | Live test pending | Added **Home Assistant** at the bottom right, opening **Home Hub → Home**, and **Photos** to return. Verify local sign-in and operating an allowed entity on Isolated IoT. |
| 6 | Startup verified | Verified temporary Frameo access and touchscreen restoration. After the owner’s power-cycle test, USB confirmed a new boot ID, the slideshow in the foreground, and the frame offline. Crash-recovery testing is pending. |
| 7 | Pending | Apply the frame-only UniFi internet block. Verify local content, dashboard controls, cached playback, and reboot with the block in effect. |
| 8 | Pending | Complete the remaining project requirements and verify MQTT commands and availability, version and storage reporting, slideshow settings, dashboard idle return, and optional brightness and sleep settings. Keep continuous display as the default. |
| 9 | Pending | Deliver the Android source and APK, Docker Compose, Home Assistant and MQTT examples, security and recovery notes, and installation, validation, and test instructions. |
| Later | Pending | Build the Docker photo library, authenticated local admin interface, folder imports, and photo sync API. Verify cached playback during a Fruitsalad outage. |

## Decisions at deployment

Use the local Home Assistant dashboard URL, the frame account's access, and the Fruitsalad import folder once their values are available. Slide timing and dashboard idle return are configurable. A dedicated kiosk access policy can wait until the daily-use interaction is working.

Keep the stock Android installation and Frameo through validation. Require explicit approval for destructive changes. Keep a reversible HOME change and document how to restore Frameo before testing unattended startup. [Architecture](ARCHITECTURE.md)
