# Offline photo frame recovery

Frameo stays installed beside **Local Photo Frame**. Startup is controlled through Android's normal HOME selection. The app keeps optimized playback copies in private storage. Keep the original photos in your own library.

## Return to Frameo

Tap **Startup → Open Frameo** to open Frameo for the current session. Tap **Startup → Restore Frameo at startup**, then confirm, to restore Frameo as Android HOME and open it immediately.

If you need to restore Frameo over USB, run these commands in an authorized ADB session:

```powershell
& $frameAdb -s $frameSerial shell cmd package set-home-activity --user 0 net.frameo.frame/.ui.activities.AWaitForDeferredInitCompleted
& $frameAdb -s $frameSerial shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
```

If USB debugging is unavailable, use the slideshow's **Startup** menu, or check the ADB Access toggle and USB cable from Frameo. Some builds may need the toggle cycled after boot. To turn slideshow startup back on, open the slideshow and repeat **Choose startup app**. [Device research](RESEARCH.md) · [Startup instructions](INSTALL.md)

## Recover the local slideshow

If playback stops, relaunch the activity:

```powershell
& $frameAdb -s $frameSerial shell am start -n local.smartframe.photo/.SlideshowActivity
```

Reinstalling an APK signed with the same key using `adb install -r` preserves the album. Removing the app or clearing its app data removes the entire local album. To recover after either operation, install the APK and import the original photos again. [Installation and import instructions](INSTALL.md)

## Firmware recovery

The named partitions and firmware fingerprint are recorded in [RESEARCH.md](RESEARCH.md). A restorable firmware backup has yet to be validated. Firmware recovery is outside the manual-import workflow.
