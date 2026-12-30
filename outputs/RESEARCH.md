# Local Smart Photo Frame research

## Confirmed on this frame

Observed over USB ADB on December 29, 2026. The retail identity is owner-reported as Akimart ZN-DP1002. Android reports manufacturer `rockchip` and model `Frame`.

| Area | Device evidence |
| --- | --- |
| SoC and board | `ro.board.platform=rk3326`. Device tree reports `Rockchip rk3326 S101 LCD101 board` and compatible strings `rockchip,rk3326-863-lp3-v10` and `rockchip,rk3326`. This identifies the firmware's board family. The printed PCB revision has not been inspected. |
| Android | Android **8.1.0**, API **27**, security patch **2020-06-05**, build **SSA_Frame_20260721**. |
| Firmware fingerprint | `rockchip/rk3326_go/rk3326_go:8.1.0/OC/031508:user/release-keys` |
| CPU and memory | Four ARMv8 CPU entries, kernel reports `armv8l`, and Android advertises 32-bit `armeabi-v7a,armeabi`. The kernel reports `MemTotal: 976904 kB`, about 954 MiB usable. |
| Storage | `rknand0` has 30,277,632 KiB (about 28.9 GiB) exposed to the OS. At discovery, `/data` had about 25.2 GiB total and 24.8 GiB available. |
| Frameo | System APK `/system/priv-app/Frameo/Frameo.apk`, version `v1.31.18` (74520), package `net.frameo.frame`. |
| ADB transport | Windows enumerated Rockchip USB `2207:0006` with its WinUSB driver. Frameo's ADB Access toggle and the owner's RSA approval gave a working shell. Platform-Tools 37.0.3 intermittently lost the listing on its default Windows USB backend. Its legacy USB backend succeeded after approval. Network ADB was not enabled or tested. [Frameo USB ADB instructions](https://support.frameo.com/hc/en-us/articles/6126183308434--How-to-Enable-ADB-on-Your-Frame) |
| Shell and root | The ADB shell reports UID 2000 and `u:r:shell:s0`. The shipped `/system/xbin/su` returned UID 0 for `su 0 id`, still in `u:r:shell:s0`. SELinux reports permissive. |
| Installation policy | The legacy `install_non_market_apps` setting reports `1`. A user-policy query also surfaced `no_install_unknown_sources`. These signals do not establish whether a signed APK can be installed over ADB. |
| Boot and HOME | Android reports boot complete. HOME resolves to `net.frameo.frame/.ui.activities.AWaitForDeferredInitCompleted`. The only other enumerated HOME is Android Settings' `.FallbackHome`. Frameo declares `BOOT_COMPLETED` receivers. Bootloader properties report verified boot `orange` and `ro.boot.flash.locked=0`. Bootloader or recovery entry was not tested. |
| Display and input | Physical resolution **1280 × 800** at **160 dpi**. Brightness was **255** in manual mode, and the screen timeout setting was **2147483647 ms**. Android reports a direct touchscreen input mapper and distinct multitouch. |
| WebView | Active provider `com.android.webview` **106.0.5249.126**, with multiprocess mode enabled. The actual Home Assistant dashboard has yet to be exercised in it. |
| Backup evidence | The live partition inventory exposed 16 NAND partitions and named aliases, including `boot` → `rknand0p6` (32 MiB) and `recovery` → `rknand0p7` (128 MiB). No firmware image or restore has been validated. |

The read-only capture queried properties and services and ran an identity-only check through the shipped `su`. The raw discovery transcripts are in `work/frame-discovery.txt` and `work/frame-discovery-followup.txt`.

## Signed APK installation probe

On December 29, 2026, standard USB `adb install` accepted the signed `local.smartframe.installprobe` APK (minimum API 27). `am start -W` reported `Status: ok` and Android listed its activity as resumed. After installation, HOME still resolved to `net.frameo.frame/.ui.activities.AWaitForDeferredInitCompleted`. The APK is an isolated launch test with no requested permissions. The transcript is in `work/install-probe/device-test.txt`.

## Findings reported on other units

- The community device index lists Akimart ZN-DP1002 units with **RK3326 / Android 8.1** and **RK3126 / Android 6.0.1**. It also documents a ZN-DP1002-labelled Runxion RK3126 unit with a different storage layout. Match the fingerprint, board identifiers and storage layout before relying on model-specific procedures. [Community device index](https://github.com/wesbos/photo-frame-dashboard/blob/main/docs/devices.md)
- The community RK3326 report describes USB ADB, WebView 106, a kiosk configured as HOME and a logical NAND backup on specific builds. It also reports Frameo v1.31.18 on a unit with firmware `SSA_Frame_20260721`, so an app-version match alone cannot establish this unit’s firmware or board revision. Backup restoration on the documented RK3326 build remains untested. [Akimart ZN-DP1002 research](https://github.com/wesbos/photo-frame-dashboard/blob/main/docs/akimart-zn-dp1002.md)
- The community unit with the same build ID reports losing USB ADB at boot after Frameo and the vendor updaters were disabled. Our frame reports a similar mixed value in `persist.sys.usb.config`. Whether our unit retains ADB across reboot is untested. Keep Frameo enabled through the APK smoke test and verify USB access before relying on ADB to restore HOME. [Same-build USB ADB report](https://github.com/wesbos/photo-frame-dashboard/blob/main/docs/akimart-zn-dp1002.md)

## Repeating the read-only capture

1. With the frame powered, record the rear model label and all firmware or build fields shown under **Settings → About**. Omit serial numbers, pairing codes and MAC addresses when sharing.
2. Connect the frame's data port to the computer with a USB-A-to-frame data cable, and keep the frame on its normal power supply. On this Windows host, the [Google SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) copy is available in `work\android-sdk\platform-tools` under the project directory. Open PowerShell in that directory if running the commands yourself.
3. Run `.\adb.exe devices -l`. If the list is empty, check whether **ADB Access** is already enabled. To enable it if needed, follow the Frameo About menu path above, then rerun the command. Enabling ADB and accepting the trusted computer's RSA prompt are reversible settings changes. Keep the frame off the public internet during discovery. If the menu requires a cloud connection to proceed, report what the screen says. If ADB reports `unauthorized`, accept the prompt on the frame and run the command again. If no entry appears, reseat the cable, try a known data cable and check Device Manager for a newly enumerated or unrecognized device. On macOS or Linux, use `./adb devices -l` from the corresponding Platform-Tools release.
4. Once the frame is listed as `device`, run this PowerShell block from the same directory. It asks for the frame's serial locally to select the correct device. The device commands query the current Android state.

```powershell
$frameSerial = Read-Host 'Enter the frame serial from adb devices -l'
$frameState = & .\adb.exe -s $frameSerial get-state
if ($LASTEXITCODE -ne 0 -or $frameState -ne 'device') {
    throw 'The selected frame needs an authorized ADB connection.'
}

& {
    '== Android build, board, ABI, boot and ADB properties =='
    $properties = @(
        'ro.product.manufacturer', 'ro.product.model', 'ro.product.device',
        'ro.product.board', 'ro.board.platform', 'ro.hardware',
        'ro.boot.hardware', 'ro.boot.hardware.sku', 'ro.soc.model',
        'ro.build.display.id', 'ro.build.fingerprint', 'ro.build.version.release',
        'ro.build.version.sdk', 'ro.build.version.security_patch',
        'ro.product.cpu.abi', 'ro.product.cpu.abilist', 'ro.build.type',
        'ro.debuggable', 'ro.secure', 'ro.adb.secure', 'sys.usb.state',
        'persist.sys.usb.config', 'service.adb.tcp.port', 'sys.boot_completed',
        'ro.boot.bootdevice', 'ro.boot.verifiedbootstate', 'ro.boot.flash.locked'
    )
    foreach ($property in $properties) {
        $value = & .\adb.exe -s $frameSerial shell getprop $property
        "$property = $value"
    }

    '== Kernel architecture and board evidence =='
    .\adb.exe -s $frameSerial shell uname -m
    .\adb.exe -s $frameSerial shell cat /proc/cpuinfo |
        Select-String '^(Hardware|Revision|model name|Processor|CPU architecture|CPU part)\s*:'
    .\adb.exe -s $frameSerial shell 'for f in /proc/device-tree/model /proc/device-tree/compatible; do if [ -r "$f" ]; then echo "$f"; tr "\000" "\n" < "$f"; fi; done'

    '== RAM, storage and partition inventory =='
    .\adb.exe -s $frameSerial shell cat /proc/meminfo | Select-String '^MemTotal:'
    .\adb.exe -s $frameSerial shell df /data /system /sdcard
    .\adb.exe -s $frameSerial shell cat /proc/partitions
    .\adb.exe -s $frameSerial shell 'ls -l /dev/block/by-name /dev/block/bootdevice/by-name /dev/block/platform/*/by-name'

    '== Shell privileges and package policy indicators =='
    .\adb.exe -s $frameSerial shell id
    .\adb.exe -s $frameSerial shell getenforce
    .\adb.exe -s $frameSerial shell 'command -v su'
    .\adb.exe -s $frameSerial shell settings get secure install_non_market_apps
    .\adb.exe -s $frameSerial shell pm path net.frameo.frame
    .\adb.exe -s $frameSerial shell dumpsys package net.frameo.frame |
        Select-String 'versionName=|versionCode=|BOOT_COMPLETED|LOCKED_BOOT_COMPLETED'

    '== HOME resolution and available launcher activities =='
    .\adb.exe -s $frameSerial shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
    .\adb.exe -s $frameSerial shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME

    '== Display, brightness and input features =='
    .\adb.exe -s $frameSerial shell wm size
    .\adb.exe -s $frameSerial shell wm density
    .\adb.exe -s $frameSerial shell settings get system screen_brightness
    .\adb.exe -s $frameSerial shell settings get system screen_brightness_mode
    .\adb.exe -s $frameSerial shell settings get system screen_off_timeout
    .\adb.exe -s $frameSerial shell pm list features | Select-String 'touchscreen|faketouch'

    '== WebView provider and installed version =='
    .\adb.exe -s $frameSerial shell dumpsys webviewupdate
    .\adb.exe -s $frameSerial shell pm list packages webview
    .\adb.exe -s $frameSerial shell dumpsys package com.android.webview |
        Select-String 'versionName=|versionCode='
    .\adb.exe -s $frameSerial shell dumpsys package com.google.android.webview |
        Select-String 'versionName=|versionCode='
} | Tee-Object -FilePath .\frame-discovery.txt
```

Older firmware may return empty properties, unavailable services or permission errors. Include those results. If the frame never appears as `device`, share the About details, the ADB menu state and the redacted result of `.\adb.exe devices -l` instead.

## Validation gates

| Area | Evidence still needed |
| --- | --- |
| Identity | Board family, firmware, ABI, RAM and storage were verified through ADB. The printed PCB revision and a firmware hash comparison would require separate evidence if board-specific recovery is needed. |
| ADB, root and installation | Authorized USB ADB, shipped `su`, and standard installation and launch of a small signed test APK were verified. The production APK still needs an installation test. |
| Boot and kiosk | Record current HOME, then test fullscreen, an alternate HOME if supported, restart behavior and rollback while Frameo remains installed. Verify reboot, crash recovery and a true power cycle independently. |
| Display and touchscreen | Confirm dimensions, density, touch interaction, brightness and sleep behavior on-device, including whether sleeping affects Wi-Fi and MQTT reachability. |
| Home Assistant | Check the active WebView provider and test the actual local dashboard for rendering, touch, certificate trust, authentication, WebSocket updates and reconnection. |
| Backup and recovery | Confirm the authoritative firmware source, partition map, safe backup access and recovery options for the exact revision. A partition list or APK copy does not establish firmware recoverability. |

The signed installation probe establishes the standalone APK path. The first application release also passed on-frame manual import and offline slideshow validation. Unattended startup and the LAN integrations are later project work. [Application validation](VALIDATION.md)
