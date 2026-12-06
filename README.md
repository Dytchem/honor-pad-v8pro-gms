<p align="center">
  <img src="assets/banner.svg" alt="HONOR Pad V8 Pro (ROD-W09) Native GMS Banner" width="100%"/>
</p>

<p align="center">
  <img src="assets/logo.svg" alt="ROD-W09 GMS Logo" width="84" align="middle"/>
  &nbsp;&nbsp;
  <img src="https://img.shields.io/badge/Device-HONOR%20Pad%20V8%20Pro%20(ROD--W09)-0F172A?style=for-the-badge&logo=android&logoColor=34D399" alt="Device ROD-W09"/>
  <img src="https://img.shields.io/badge/OS-MagicOS%208%20%2F%20Android%2014-1E293B?style=for-the-badge&logo=googleplay&logoColor=60A5FA" alt="MagicOS 8 Android 14"/>
  <img src="https://img.shields.io/badge/Kernel-5.10.66--ge639f4185278-111827?style=for-the-badge&logo=linux&logoColor=FBBF24" alt="Kernel 5.10.66"/>
  <img src="https://img.shields.io/badge/License-Apache--2.0-065F46?style=for-the-badge" alt="Apache-2.0 License"/>
</p>

# HONOR Pad V8 Pro (`ROD-W09`) Native GMS & Google Play Guide

Reproducible workflow and helper tooling to install and run **native Google Mobile Services (GMS)** and **Google Play Store** (`com.android.vending`) directly on **HONOR Pad V8 Pro (`ROD-W09`, China ROM, locked bootloader)** — without virtual machines or containers (such as GBox / GSpace).

> [!WARNING]
> **Read before proceeding**:
> - This workflow relies on a temporary kernel privilege escalation exploit ([`zoufish/GhostLock-ROD-W09`](https://github.com/zoufish/GhostLock-ROD-W09), `CVE-2026-43499`). Because the bootloader is locked and the kernel enables `CONFIG_PANIC_ON_OOPS=y`, a failed exploit attempt triggers an immediate reboot, and **all mounts and root privileges vanish on reboot**.
> - Only run the exploit on an **exact matching kernel build** (`5.10.66-android12-9-ge639f4185278`).
> - This repository does **not** redistribute proprietary Google APKs or compiled exploit binaries; see [Reproducible Setup Guide](docs/REPRODUCE.md).

---

## Verified Baseline Environment

| Item | Verified Value |
| --- | --- |
| Device | HONOR Pad V8 Pro / 荣耀平板 V8 Pro (`ROD-W09`) |
| SoC | MediaTek Dimensity 8100 (`MT6895`) |
| Firmware | MagicOS `8.0.0.188` (Android 14, SDK 34) |
| Kernel | `5.10.66-android12-9-ge639f4185278` (`#1 SMP PREEMPT Wed Oct 29 10:08:49 UTC 2025`) |
| Google Play Store | Official Google-signed APK (`37.6.24-21` base `e3ca78d8`, auto-updated to `54.7.11-34` `98deb0ca`) |
| GMS Core (`PrebuiltGmsCore`) | `26.44.32 (190400-1015688330)` (`264432029`, universal `nodpi` arm64-v8a) |
| GSF / Account Manager | `com.google.android.gsf` (`12-7567768`), `com.google.android.gsf.login` (`7.1.2`) |

---

## Why Standard Sideloading Fails on `ROD-W09` (and How This Solves It)

1. **Missing Privileged Permissions**: Installing GMS/Play as user apps fails with `SecurityException` (`MANAGE_USERS`, `INSTALL_PACKAGES`, `OBSERVE_GRANT_REVOKE_PERMISSIONS`). Solution: stage the Google APKs and `privapp-permissions-google.xml` via `mount --bind` over `/system/priv-app` and `/system/etc/permissions`, then restart `system_server` once.
2. **MagicOS HAware Single-UID Network Block (`You're offline`)**: MagicOS `services-magic.jar` actively drops network packets and policy access specifically for `com.google.android.gms` (`ConnectivityService: HAware Block uid: <gms_uid>`), while leaving `com.android.vending` unblocked. Solution: switch SELinux domain to `u:r:shell:s0`, clear `netpolicy` transaction `1002` as `uid=1000`, and clear `network_management` (`pgNetFilterSetRule`) transaction `1111` as `uid=0`.
3. **Debug-Signed Play Store Auth Failure (`UnregisteredOnApiConsole`)**: Patched/re-signed Play Store APKs fail Google OAuth token issuance with `BadAuthentication` / `UnregisteredOnApiConsole`. Solution: use the **unmodified Google-signed** `Phonesky.apk`.
4. **Android 14 Foreground Service Crash (`FGS_SYSTEM_EXEMPTED`)**: Official Play Store (`targetSdk >= 34`) crashes unless allowed `FOREGROUND_SERVICE_SYSTEM_EXEMPTED`. Solution: `dumpsys deviceidle whitelist +com.android.vending +com.google.android.gms` (persists across reboots in `/data/system/deviceidle.xml`).

See [Technical Notes](docs/TECHNICAL_NOTES.md) for the exact Binder interfaces and Android 14 behaviors.

---

## Verified Screenshots (Real Device `ROD-W09`)

<table>
  <tr>
    <td align="center" width="50%">
      <img src="assets/screenshots/play-store-home.png" alt="Native Google Play Store Home on ROD-W09" width="380"/><br/>
      <sub><b>Google Play Store Home</b> — Signed-in native store catalog (<code>54.7.11-34</code>, avatar masked)</sub>
    </td>
    <td align="center" width="50%">
      <img src="assets/screenshots/play-store-install.png" alt="Google Play App Listing on ROD-W09" width="380"/><br/>
      <sub><b>App Listing &amp; Install Ready</b> — Direct native install without VM/container wrappers</sub>
    </td>
  </tr>
</table>

---

## Architecture Overview

<p align="center">
  <img src="assets/architecture.svg" alt="ROD-W09 Native GMS Recovery Architecture" width="100%"/>
</p>

---

## Repository Layout

```text
.
├── AGENTS.md                        # Agent-oriented invariants, safety rules, and verification commands
├── README.md
├── LICENSE                          # Apache-2.0
├── app/                             # Standalone Android manager app (`ROD GMS 助手`, native Shizuku UserService)
│   ├── AndroidManifest.xml
│   ├── aidl/com/dytchem/rodgms/
│   ├── src/com/dytchem/rodgms/
│   └── build.sh                     # Compiles & signs dist/RODGmsHelper.apk via aapt2 + javac + d8
├── assets/
│   ├── banner.svg                   # Repository hero banner
│   ├── logo.svg                     # Project emblem
│   ├── architecture.svg             # Boot-to-Play recovery pipeline diagram
│   └── screenshots/                 # Sanitized real-device verification screenshots
├── docs/
│   ├── REPRODUCE.md                 # End-to-end step-by-step reproduction guide
│   └── TECHNICAL_NOTES.md           # MagicOS 8 HAware, SELinux, signature, and FGS deep dive
├── tools/
│   ├── suid.c                       # Static uid/gid privilege dropper for app_process (uid 1000 / 2000)
│   ├── HonorNetworkControl.java     # Readable Java reference for HAware Binder control
│   ├── HonorNetworkControl.smali    # Ready-to-assemble Smali source (works directly with smali.jar)
│   └── build.sh                     # Compiles ARM64 `suid` and `network-control.dex`
└── scripts/
    ├── device/                      # Scripts synced to /data/local/tmp/ (uid=0 / uid=2000)
    │   ├── unblock_gms.sh
    │   ├── grant_perms_shell.sh
    │   └── post_rescan.sh
    └── termux/                      # Optional Termux CLI fallback scripts (if not using the APK)
```

---

## Quick Start

1. Build device helpers and the standalone manager APK on a Linux host (requires `aarch64-linux-gnu-gcc`, `smali.jar`, OpenJDK 17, and Android SDK 34 build-tools):
   ```bash
   ./tools/build.sh
   ./app/build.sh
   # Outputs: dist/suid, dist/network-control.dex, dist/RODGmsHelper.apk
   ```
2. Build or obtain `exploit_static` from [`zoufish/GhostLock-ROD-W09`](https://github.com/zoufish/GhostLock-ROD-W09) (`PROJECT=mtk-SDY-AN00_8.0.0.220`) and deploy it as `/data/local/tmp/gl_sdy`.
3. Follow [docs/REPRODUCE.md](docs/REPRODUCE.md) to stage `/data/local/tmp/gms_sys`, install `dist/RODGmsHelper.apk`, and perform initial sign-in.

## Daily Usage After Reboot

Because the bootloader is locked, the bind-mount and HAware unblocking reset on every reboot (your Google account, installed apps, cached Play Store split APKs, and `deviceidle` whitelist stay intact):

1. Open **ROD GMS 助手** (`com.dytchem.rodgms`) on the tablet.
   - If **Shizuku** is not running yet, tap **「打开 Shizuku」** -> start Wireless Debugging -> return to **ROD GMS 助手**.
2. Tap **「一键恢复 Google 服务」**:
   - Acquires an exclusive lock (prevents double reloads), runs GhostLock once, mounts `gms_sys`, reloads `system_server` **once** (~45s), restores any cached Play Store `54.x` split update offline in ~2s (`pm install-create` / `install-commit`), unblocks HAware, grants permissions + `deviceidle` whitelist, and firewalls `:34567`.
   - **Auto-return**: when finished, the app automatically pops back to the foreground showing **「打开 Google Play 商店」**.
3. If HAware re-blocks network access later without a reboot, tap **「仅放行网络（不重载）」** inside the app (no desktop reload).

---

## Critical Operational Caveats

- **Never `kill -9` the running `gl_sdy` exploit process**: `gl_sdy` holds reclaimed kernel `rtmutex` UAF state from `CVE-2026-43499`. Force-killing `gl_sdy` tears down its file descriptors/tasks and can trigger an immediate kernel panic reboot (`CONFIG_PANIC_ON_OOPS=y`).
- **Do not run `setenforce 1` while `gms_sys` (`shell_data_file`) is bind-mounted over `/system/*`**: Flipping SELinux back to `Enforcing` while system binaries/APKs under `/system/priv-app` carry `u:object_r:shell_data_file:s0` causes system service denials (`system_server`/`installd`/`zygote`) and triggers a reboot. Instead, harden externally by filtering non-loopback ingress to TCP `:34567` (`scripts/termux/root-off.sh`). Only run `setenforce 1` after unmounting (`root-off.sh --full`).
- **Avoid redundant GhostLock runs in the same boot**: [`scripts/termux/root-on.sh`](scripts/termux/root-on.sh) verifies both `/system/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk` and `pm list packages -s` via stdout markers (since Shizuku `rish` swallows exit codes) and skips `gl_sdy` if GMS is already mounted unless `--unblock` is explicitly requested.
- **Keep a clean account state**: If you previously tried logging in with a debug-signed Play Store APK and hit verification loops, remove the broken Google account in Android Settings, `pm clear` Play Store / GSF / GMS, confirm `gservices.db` gets a fresh `android_id`, and sign in cleanly once.

---

## Credits & Upstream References

- **Temporary Root Exploit (`CVE-2026-43499`)**: [`zoufish/GhostLock-ROD-W09`](https://github.com/zoufish/GhostLock-ROD-W09) — kernel offsets and runtime parameters (`mtk-SDY-AN00_8.0.0.220`, `SLIDE_MCAST_SHIFT=15`, `SLIDE_MCAST_OPT=44`) for `ROD-W09`.
- **MagicOS HAware Network Unblock Method**: [`smr518/honor-v8-gms`](https://github.com/smr518/honor-v8-gms) — original discovery and Java reference for MagicOS `netpolicy` (`1002`/`1003`/`1004`) and `network_management` (`1111`) single-UID unblock.
