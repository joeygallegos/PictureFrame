# Offline photo frame security

The manual picker works with local documents, and the bulk USB importer is guarded by Android’s `DUMP` permission for the ADB shell. The host transfers a batch over authorized USB ADB. The app checks each file’s SHA-256 while copying the staged bytes into private temporary storage, then decodes that verified copy and saves a display-sized JPEG to private storage. Android app backup is disabled for its album.

The dashboard uses Android’s `INTERNET` permission. The app permits cleartext only to the Home Assistant host and checks the dashboard’s exact origin in its WebView callbacks. WebView callbacks do not cover every network path. UniFi enforces WAN denial and the single permitted Home Assistant host and port. Local dashboard traffic currently uses HTTP. A dedicated local non-admin login limits the impact of exposing a frame session. [Android WebView request handling](https://developer.android.com/reference/android/webkit/WebViewClient#shouldInterceptRequest(android.webkit.WebView,%20android.webkit.WebResourceRequest))

Bulk transfers use a temporary folder on Android’s shared storage. A completed batch removes its staged files. A failed or interrupted transfer may leave copies there. On Android 8.1, apps with broad shared-storage access may be able to read that area. Keep original photos on the computer and use a trusted USB host.

## Phase 1 network

| Connection | Requirement |
| --- | --- |
| Frame → Home Assistant | IPv4 TCP `192.168.0.119:8123` from Isolated IoT. Photos and USB uploads can run with Wi-Fi off. |
| PC → frame | Authorized USB ADB for APK installation, file staging, and testing. |
| ADB TCP 5038 | When using the alternate Windows backend, this is a PC loopback connection to the local ADB server. The frame uses USB. |

ADB authorization grants a computer broad control over this Android build. Use a trusted computer and disable ADB when maintenance is complete if the frame can be started without it. The firmware has a 2020 Android security patch level and includes a working root utility. The slideshow runs as an ordinary Android application.

The current signing key and password are generated locally and excluded from the APK and source deliverables. Keep the files under `work/photo-frame-signing` private and backed up. Future APK upgrades need the same key to retain the album.

## Android firmware and network access

The frame previously reported Android **8.1.0** (API **27**), build **SSA_Frame_20260721**, platform security patch **2020-06-05** and WebView **106.0.5249.126**. It also reported Verified Boot **orange**, flash lock **0**, SELinux **permissive**, and a shipped `su` that returned UID 0. Android defines orange as the unlocked boot state. Frameo maintains its application on a separate lifecycle from the manufacturer's Android firmware. [Observed device properties](RESEARCH.md) · [AOSP Verified Boot](https://source.android.com/docs/security/features/verifiedboot/boot-flow) · [Frameo security update scope](https://support.frameo.com/hc/en-us/articles/23433637149842-Minimum-Security-Update-Periods)

Keep this build away from direct Internet access and the trusted LAN. For later local integrations, put the frame on a dedicated UniFi IoT VLAN or zone, deny Internet access across IPv4 and IPv6, and allow only the local Home Assistant and photo-service destinations and ports it needs. Allow DNS and time service only to designated local servers if needed. Apply and verify those rules before joining the network. USB photo uploads work with Wi-Fi disabled. [UniFi zone firewall guidance](https://help.ui.com/hc/en-us/articles/115003173168-Zone-Based-Firewalls-in-UniFi)

## Firmware checksums

SHA-256 can identify whether a measured partition later returns the same bytes. A hash read through this frame’s running Android build is a local baseline. Stronger provenance requires a trusted manufacturer-signed artifact for the exact board and build, compared at the same scope. An archive or sparse image can legitimately hash differently from the corresponding raw NAND partition. The measured boot partition matches a community value for this firmware. Manufacturer authenticity remains unverified. [Measured checksums](FIRMWARE-CHECKSUMS.md) · [Community partition report](https://github.com/wesbos/photo-frame-dashboard/blob/main/docs/akimart-zn-dp1002.md) · [AOSP Verified Boot](https://source.android.com/docs/security/features/verifiedboot/boot-flow)

Over an authorized USB connection, the existing root utility can read and hash the following logical partitions. These commands do not read user photos or write firmware.

```powershell
foreach ($partition in 'boot', 'kernel', 'recovery', 'system', 'vendor') {
    & $frameAdb -s $frameSerial shell su 0 sha256sum "/dev/block/by-name/$partition"
}
```
