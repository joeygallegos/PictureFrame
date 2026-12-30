# Install and use the offline photo frame

This release is for the Akimart frame running Android 8.1 (API 27). USB uploads, slideshow playback, and installation work offline. The Home Assistant button uses the isolated network.

## Install and open the album

Keep the frame powered and connected with a USB data cable. Enable **ADB Access** in Frameo's **Settings → About**, and approve the computer on the frame if the USB debugging prompt appears.

Wake the display before opening the slideshow. If the frame is asleep, use its power button or run the USB wake command shown below.

On this Windows workspace, open PowerShell in the `outputs` directory and run the following. Substitute your Platform-Tools path if using a different copy. Enter the frame's serial from the device list.

```powershell
$frameAdb = (Resolve-Path '..\work\android-sdk\platform-tools\adb.exe').Path
& $frameAdb devices -l
$frameSerial = Read-Host 'Frame serial'
& $frameAdb -s $frameSerial install -r '.\local-photo-frame.apk'
& $frameAdb -s $frameSerial shell input keyevent KEYCODE_WAKEUP
& $frameAdb -s $frameSerial shell am start -n local.smartframe.photo/.SlideshowActivity
```

On the tested host, the legacy Windows USB backend was more reliable. If a direct ADB connection keeps dropping, use an isolated local ADB server. Set the following environment variables in the same PowerShell window before running `adb devices -l` again.

```powershell
$env:ADB_USB_LEGACY = '1'
$env:ADB_SERVER_SOCKET = 'tcp:localhost:5038'
```

## Bulk USB upload

Install the signed APK version 0.1.6 or later once. With the frame attached by USB and debugging authorized, double-click **Upload photos.cmd** in the output folder. Select one or more JPEG, PNG, WebP, or BMP photos on the PC and click **Open**. The uploader transfers and imports the batch, then reports the imported, existing, and failed counts. The frame can stay offline and the Android picker is unnecessary for this method.

To upload a whole folder of photos at once from PowerShell 7:

```powershell
.\Upload-Photos.ps1 -Folder 'C:\Photos\FrameAlbum'
```

The folder option takes photos in that folder only. Images are limited to 64 MiB each and 500 selected files per batch. Repeating a USB upload of the exact same original bytes skips the existing USB copy. Copies from the older Android picker are independent of USB deduplication.

## Add photos with the Android picker

1. Put the JPEGs and PNGs in a folder on your PC. Copy the whole folder to the frame’s Downloads in one USB transfer. Edit the source folder path first.

   ```powershell
   & $frameAdb -s $frameSerial push 'C:\Photos\FrameAlbum' '/sdcard/Download/'
   ```

2. On the frame, tap **Library → Add photos**. Open the picker menu, select **Downloads**, then open **FrameAlbum** or the folder name you copied.
3. Tap a single photo, or touch and hold the first photo, tap the rest, and choose **Open**. The app reports how many were imported and whether any could not be read.
4. The album runs on its own. Each photo stays visible for about eight seconds and fades into the next. If you want to remove a copy, use **Library → Remove photo**. This preserves the original.

The app keeps an optimized copy of each accepted still photo in private storage. Photos remain available if the staged files are moved or the frame has no network. Keep the originals elsewhere for backup. Reinstalling with `install -r` and the same signing key preserves photos. Uninstalling or clearing app data removes the local album.

## Open Home Assistant

Tap **Home Assistant** at the bottom right of the slideshow. It opens the **Home Hub → Home** dashboard at `http://192.168.0.119:8123/home-hub/home`. The numeric address works on Isolated IoT without DNS. Tap **Photos** to return to playback or **Reload** to retry a failed page.

Create a dedicated Home Assistant user under **Settings → People → Users**. Leave **Administrator** off, enable **Local access only**, and use a unique password. Sign in directly on the frame after it joins Isolated IoT. This address uses LAN HTTP, which leaves the sign-in and session traffic unencrypted. [Home Assistant user configuration](https://www.home-assistant.io/docs/configuration/user-configuration/)

## Build from source

Use PowerShell 7, JDK 21, the Android 35 SDK platform, and Build Tools 35.0.1. With the SDK and JDK already prepared in the project workspace, run `.\android\build.ps1` from `outputs`. You can also pass `-Jdk`, `-BuildTools`, and `-AndroidJar` with absolute paths.

The build writes `local-photo-frame.apk`. Its local signing key and password stay in `work/photo-frame-signing`. Retain and protect them for future upgrades.

## Start automatically

On the slideshow, tap **Startup → Choose startup app** to make the slideshow available as Android HOME. If Android shows a Home app picker, select **Local Photo Frame**. You can also select and open it over USB after tapping **Choose startup app**.

```powershell
& $frameAdb -s $frameSerial shell cmd package set-home-activity --user 0 local.smartframe.photo/.SlideshowHome
& $frameAdb -s $frameSerial shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
```

The **Startup** menu also opens Frameo temporarily or restores it as the default. [Recovery instructions](RECOVERY.md)
