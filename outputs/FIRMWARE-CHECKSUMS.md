# Frame firmware SHA-256 baseline

Measured on the actual Akimart ZN-DP1002 over **USB ADB on December 29, 2026**. The frame reported Wi-Fi disabled and no active default network. The frame’s existing `su 0` read and hashed each complete named logical NAND partition. Partition sizes came from the kernel’s block device sector counts. Userdata was excluded.

| Field | Observed value |
| --- | --- |
| Android | 8.1.0, API 27 |
| Build | `SSA_Frame_20260721` |
| Build fingerprint | `rockchip/rk3326_go/rk3326_go:8.1.0/OC/031508:user/release-keys` |
| Android security patch | 2020-06-05 |
| Active WebView | `com.android.webview` `106.0.5249.126` |
| Verified Boot and flash lock | `orange`, `ro.boot.flash.locked=0` |
| SELinux | Permissive |

| Partition | Logical NAND node | Bytes hashed | SHA-256 |
| --- | --- | ---: | --- |
| Boot | `rknand0p6` | 33,554,432 | `4ed777af252fcd537195fcda0cb8a4a59ffb3f88d543d210f04163d1045a891b` |
| Kernel | `rknand0p5` | 33,554,432 | `67d63df5ead1bf659618594fb3ae08379af7ce909df7ffd0af0140297bedd92d` |
| Recovery | `rknand0p7` | 134,217,728 | `8cb662fb3a221d3bf85377f6417706a1b233055eedd597e62f7ecc936543bc05` |
| System | `rknand0p11` | 2,013,265,920 | `6779de7c36f0e0242fe09e53d112ea0e32efdcccc4dcc527c6df360a26b0f39e` |
| Vendor | `rknand0p13` | 402,653,184 | `5439601204aaaa7571adda8802f43a16f72d32f6280a4bfce113f5f005efa51c` |

The complete 32 MiB boot partition matches the SHA-256 published by the community project. Its report describes the same hash on a second unit running `SSA_Frame_20260721`. No matching manufacturer-signed image or manufacturer checksum reference was identified. The boot match corroborates one partition and the table provides a baseline for repeat measurements. Manufacturer authenticity of the running Android image remains unverified. [Community firmware report](https://github.com/wesbos/photo-frame-dashboard/blob/main/docs/akimart-zn-dp1002.md) · [AOSP Verified Boot](https://source.android.com/docs/security/features/verifiedboot/boot-flow)

[Network access recommendation and repeat commands](SECURITY.md)
