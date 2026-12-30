# PicFrame

PicFrame is a native Android slideshow for an Akimart ZN-DP1002 running Android 8.1. It plays the imported album offline and can start as Android HOME. The Windows USB uploader imports directly into the on-device album.

| Start here | File |
| --- | --- |
| Project status and next actions | [Plan](outputs/plan.md) |
| Install or upload photos | [Installation and upload](outputs/INSTALL.md), [Windows uploader](<outputs/Upload photos.cmd>) |
| App source and tests | [Android manifest](outputs/android/AndroidManifest.xml), [test instructions](outputs/android/tests/README.md) |
| Hardware, validation and recovery | [Research](outputs/RESEARCH.md), [validation](outputs/VALIDATION.md), [rollback](outputs/RECOVERY.md) |
| Network and firmware trust | [Security](outputs/SECURITY.md), [partition checksums](outputs/FIRMWARE-CHECKSUMS.md) |
| Architecture and project layout | [Architecture](outputs/ARCHITECTURE.md) |

The directory layout preserves the scripts relative paths. Run [Upload photos.cmd](<outputs/Upload photos.cmd>) with Windows PowerShell 7 and an authorized USB connection. The tested Google Platform-Tools copy is under `work/android-sdk/platform-tools`.

Build from the project root with `.\Build-PicFrame.ps1` in PowerShell 7. The local JDK, Android Build Tools, and API JAR are under `work`. The signed `local-photo-frame.apk` is produced under `outputs` during the build. Set `PICFRAME_SIGNING_DIRECTORY`, pass `-SigningDirectory`, or set `SigningDirectory` in the local `.picframe-local.psd1` to use an existing private key kept outside the source tree.

The ignore rules keep local tools, build products, signing material, and hardware evidence out of the source tree. The generated APK, signing material, and local tooling are not part of the repository.
