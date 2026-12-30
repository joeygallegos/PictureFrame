param(
    [string[]] $Photos,
    [string] $Folder,
    [string] $Adb,
    [string] $Serial,
    [ValidateRange(15, 1800)]
    [int] $TimeoutSeconds = 300
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$extensions = '.jpg', '.jpeg', '.png', '.webp', '.bmp'

if ($Photos -and $Folder) {
    throw 'Choose either photo paths or one folder.'
}
if ($Folder) {
    $Photos = @(Get-ChildItem -LiteralPath $Folder -File |
        Where-Object { $_.Extension -in $extensions } | ForEach-Object FullName)
} elseif (-not $Photos) {
    Add-Type -AssemblyName System.Windows.Forms
    $picker = [System.Windows.Forms.OpenFileDialog]::new()
    try {
        $picker.Title = 'Choose photos for the offline frame'
        $picker.Filter = 'Photos|*.jpg;*.jpeg;*.png;*.webp;*.bmp'
        $picker.Multiselect = $true
        if ($picker.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK) {
            return
        }
        $Photos = $picker.FileNames
    } finally {
        $picker.Dispose()
    }
}
if (-not $Photos -or $Photos.Count -gt 500) {
    throw 'Choose between 1 and 500 photos for one upload.'
}

$prepared = [ordered]@{}
foreach ($photo in $Photos) {
    $file = Get-Item -ErrorAction Stop -LiteralPath $photo
    if ($file -isnot [System.IO.FileInfo] -or $file.Extension -notin $extensions -or
        $file.Length -eq 0 -or $file.Length -gt 64MB) {
        throw 'Every selection must be a supported photo under 64 MiB.'
    }
    $sha = (Get-FileHash -LiteralPath $file.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    if (-not $prepared.Contains($sha)) {
        $prepared[$sha] = $file.FullName
    }
}

if (-not $Adb) {
    $workspaceAdb = Join-Path (Split-Path -Parent $PSScriptRoot) 'work/android-sdk/platform-tools/adb.exe'
    if (Test-Path -LiteralPath $workspaceAdb -PathType Leaf) {
        $Adb = $workspaceAdb
    } else {
        $Adb = (Get-Command adb.exe -CommandType Application -ErrorAction Stop).Source
    }
}
$Adb = (Resolve-Path -LiteralPath $Adb).Path
$oldBackend = $env:ADB_USB_LEGACY
$oldSocket = $env:ADB_SERVER_SOCKET
$env:ADB_USB_LEGACY = '1'
$env:ADB_SERVER_SOCKET = 'tcp:localhost:5038'

try {
    $deviceLines = @(& $Adb devices -l)
    if (-not $Serial) {
        $frames = @($deviceLines | Where-Object { $_ -match '^\S+\s+device\s+.*product:Frame\b' })
        if ($frames.Count -ne 1) {
            throw 'Connect one authorized photo frame over USB, or specify its ADB serial.'
        }
        $Serial = ($frames[0] -split '\s+')[0]
    }
    if ((& $Adb -s $Serial shell getprop ro.build.display.id).Trim() -ne 'SSA_Frame_20260721') {
        throw 'The selected device does not match this frame firmware.'
    }
    $app = 'local.smartframe.photo'
    $package = & $Adb -s $Serial shell dumpsys package $app
    $version = @($package | Select-String '^\s+versionCode=(\d+)')
    if (-not $version -or [int] $version[0].Matches[0].Groups[1].Value -lt 7) {
        throw 'Install Local Photo Frame 0.1.6 or later before uploading.'
    }
    $inbox = "/sdcard/Android/data/$app/files/usb-inbox"
    $batch = [guid]::NewGuid().ToString('N')
    $remote = "$inbox/$batch"
    & $Adb -s $Serial shell input keyevent KEYCODE_WAKEUP
    & $Adb -s $Serial shell am start -n "$app/.SlideshowActivity" | Out-Null
    & $Adb -s $Serial shell mkdir -p $remote

    $index = 0
    foreach ($entry in $prepared.GetEnumerator()) {
        $index++
        Write-Host "Transferring photo $index of $($prepared.Count)…"
        $stem = "$remote/$($entry.Key)"
        & $Adb -s $Serial push $entry.Value "$stem.part" 2>&1 | Out-Null
        & $Adb -s $Serial shell mv "$stem.part" "$stem.source"
    }
    & $Adb -s $Serial shell touch "$remote/READY"
    $launch = & $Adb -s $Serial shell am start -n "$app/.UsbImportActivity" --es "$app.USB_BATCH" $batch
    if ($launch -match 'Error:|Permission Denial|SecurityException') {
        throw 'Android did not allow the USB importer to start.'
    }

    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        $line = @(& $Adb -s $Serial logcat -d -s 'PhotoFrameUSB:I' |
            Where-Object { $_ -match "batch=$batch status=" }) | Select-Object -Last 1
        if ($line -match 'status=done imported=(\d+) existing=(\d+) failed=(\d+)') {
            $imported = [int] $Matches[1]
            $already = [int] $Matches[2]
            $failed = [int] $Matches[3]
            "Imported: $imported. Already in the album: $already. Failed: $failed."
            if ($failed -or $imported + $already -ne $prepared.Count) {
                throw 'The frame did not confirm import of the entire selection.'
            }
            return
        }
        if ($line -match 'status=(busy|error)') {
            throw 'The frame could not finish this batch. Reconnect and run the upload again.'
        }
        Start-Sleep -Milliseconds 800
    } while ((Get-Date) -lt $deadline)
    throw 'USB transfer finished, but the frame did not confirm import before the timeout.'
} finally {
    $env:ADB_USB_LEGACY = $oldBackend
    $env:ADB_SERVER_SOCKET = $oldSocket
}
