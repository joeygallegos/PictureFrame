param(
    [string] $Jdk,
    [string] $BuildTools,
    [string] $AndroidJar,
    [string] $SigningDirectory
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true

$outputRoot = Split-Path -Parent $PSScriptRoot
$workRoot = Join-Path (Split-Path -Parent $outputRoot) 'work'
if (-not $Jdk) {
    $Jdk = (Get-ChildItem -LiteralPath (Join-Path $workRoot 'jdk21') -Directory |
        Select-Object -First 1).FullName
}
if (-not $BuildTools) {
    $BuildTools = Join-Path $workRoot 'android-build/android-15'
}
if (-not $AndroidJar) {
    $AndroidJar = Join-Path $workRoot 'android-build/android-35-ext15/android.jar'
}

$Jdk = (Resolve-Path -LiteralPath $Jdk).Path
$BuildTools = (Resolve-Path -LiteralPath $BuildTools).Path
$AndroidJar = (Resolve-Path -LiteralPath $AndroidJar).Path
$previousJavaHome = $env:JAVA_HOME
$env:JAVA_HOME = $Jdk
$buildId = [guid]::NewGuid().ToString('N')
$buildRoot = Join-Path $workRoot "photo-frame-build/$buildId"
$keyRoot = Join-Path $workRoot 'photo-frame-signing'
if ($SigningDirectory) {
    # A migrated checkout can sign compatible updates with the existing local key.
    $keyRoot = (Resolve-Path -LiteralPath $SigningDirectory).Path
    if (-not (Test-Path -LiteralPath (Join-Path $keyRoot 'photo-frame.p12') -PathType Leaf) -or
        -not (Test-Path -LiteralPath (Join-Path $keyRoot 'store-password.txt') -PathType Leaf)) {
        throw 'The selected signing directory does not contain the existing key and password file.'
    }
}
$key = Join-Path $keyRoot 'photo-frame.p12'
$password = Join-Path $keyRoot 'store-password.txt'
$outputApk = Join-Path $outputRoot 'local-photo-frame.apk'
$signedApk = Join-Path $buildRoot 'signed.apk'

New-Item -ItemType Directory -Force -Path $buildRoot,$keyRoot | Out-Null
Push-Location -LiteralPath $buildRoot
try {
    New-Item -ItemType Directory -Path classes,dex,generated | Out-Null
    $manifest = Join-Path $PSScriptRoot 'AndroidManifest.xml'
    $resources = Join-Path $PSScriptRoot 'res'
    & (Join-Path $BuildTools 'aapt2.exe') compile --dir $resources -o compiled-resources.zip
    & (Join-Path $BuildTools 'aapt2.exe') link -I $AndroidJar --manifest $manifest --java generated -o base.apk compiled-resources.zip
    $sources = @(Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src') -Recurse -Filter '*.java' |
        ForEach-Object FullName)
    $rJava = Get-ChildItem -LiteralPath generated -Recurse -Filter 'R.java' | Select-Object -First 1
    if (-not $rJava) { throw 'aapt2 did not generate R.java.' }
    $sources += $rJava.FullName
    & (Join-Path $Jdk 'bin/javac.exe') --release 8 -Xlint:-options -encoding UTF-8 -classpath $AndroidJar -d classes @sources
    $classes = @(Get-ChildItem -LiteralPath classes -Recurse -Filter '*.class' | ForEach-Object FullName)
    & (Join-Path $BuildTools 'd8.bat') --release --min-api 27 --lib $AndroidJar --output dex @classes
    Push-Location -LiteralPath dex
    try {
        & (Join-Path $BuildTools 'aapt.exe') add ../base.apk classes.dex
    } finally {
        Pop-Location
    }
    & (Join-Path $BuildTools 'zipalign.exe') -f 4 base.apk aligned.apk

    if (-not (Test-Path -LiteralPath $key)) {
        if (-not (Test-Path -LiteralPath $password)) {
            [guid]::NewGuid().ToString('N') | Set-Content -LiteralPath $password -NoNewline
        }
        & (Join-Path $Jdk 'bin/keytool.exe') -genkeypair -keyalg RSA -keysize 3072 -storetype PKCS12 -validity 3650 -alias photo-frame -dname 'CN=Local Photo Frame' -keystore $key -storepass:file $password
    }
    & (Join-Path $BuildTools 'apksigner.bat') sign --ks $key --ks-key-alias photo-frame --ks-pass "file:$password" --v4-signing-enabled false --out $signedApk aligned.apk
    & (Join-Path $BuildTools 'apksigner.bat') verify --verbose --min-sdk-version 27 $signedApk
    Copy-Item -LiteralPath $signedApk -Destination $outputApk -Force
    & (Join-Path $BuildTools 'aapt.exe') dump badging $outputApk |
        Select-String '^(package|sdkVersion|targetSdkVersion|launchable-activity|uses-permission)'
} finally {
    $env:JAVA_HOME = $previousJavaHome
    Pop-Location
}
