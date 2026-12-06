# Step-by-Step Reproduction Guide (`ROD-W09`)

This guide walks through setting up native GMS and Google Play Store from scratch on a **HONOR Pad V8 Pro (`ROD-W09`)** running MagicOS 8 (Android 14 SDK 34) with kernel `5.10.66-android12-9-ge639f4185278`.

---

## 0. Prerequisites

### On your Linux / WSL build host
- `aarch64-linux-gnu-gcc` (cross-compiler for static ARM64 binary `suid`)
- Java (`java`) + `smali.jar` (to assemble `HonorNetworkControl.smali` into `network-control.dex`)
- `adb` (for initial setup)
- [`zoufish/GhostLock-ROD-W09`](https://github.com/zoufish/GhostLock-ROD-W09) (`exploit_static` built with `PROJECT=mtk-SDY-AN00_8.0.0.220` or downloaded from upstream Releases)

### On the tablet
- Install **Shizuku** (start via Wireless Debugging)
- Install **Termux**, **Termux:Widget**, and **Termux:Boot** (same signing source, e.g., F-Droid or GitHub Releases)
- Prepare Google APKs (do **not** use re-signed or debug-patched APKs):
  1. **Official Google-signed `Phonesky.apk`** (e.g., `37.6.24-21` signed with `e3ca78d8`, or latest matching official Google signature)
  2. **Official Google-signed `PrebuiltGmsCore.apk`** (`26.44.32 (190400-1015688330)` universal `nodpi` ARM64 APK from APKMirror)
  3. **Matching GSF & Login**: `GoogleServicesFramework` (`com.google.android.gsf` v12) and `GoogleLoginService` (`com.google.android.gsf.login` v7.1.2)
  4. **`privapp-permissions-google.xml`** granting `com.android.vending`, `com.google.android.gms`, and `com.google.android.gsf` privileged permissions

> [!NOTE]
> Verify APK signatures locally (`apksigner verify --print-certs`) before pushing. `PrebuiltGmsCore` `26.44.32` stores uncompressed `.so` files in the APK (`extractNativeLibs="false"`), so dropping it directly as `/data/local/tmp/gms_sys/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk` works without a separate `lib/` folder.

---

## 1. Build Device Helpers

Clone this repository and build `suid` + `network-control.dex`:

```bash
./tools/build.sh
# Outputs: dist/suid and dist/network-control.dex
```

---

## 2. Stage `/data/local/tmp` & Systemless Mirror on Tablet

Push built helpers and GhostLock binary to `/data/local/tmp`:

```bash
adb push dist/suid dist/network-control.dex /data/local/tmp/
adb push /path/to/GhostLock-ROD-W09/exploit_static /data/local/tmp/gl_sdy
adb push scripts/device/*.sh /data/local/tmp/
adb shell chmod 755 /data/local/tmp/suid /data/local/tmp/gl_sdy /data/local/tmp/*.sh
```

Create `/data/local/tmp/gms_sys` mirroring `/system/priv-app` and `/system/etc/permissions` so bind-mounting preserves all stock Honor system components alongside Google packages:

```bash
adb shell '
  mkdir -p /data/local/tmp/gms_sys/priv-app /data/local/tmp/gms_sys/permissions
  cp -a /system/priv-app/* /data/local/tmp/gms_sys/priv-app/
  cp -a /system/etc/permissions/* /data/local/tmp/gms_sys/permissions/
  mkdir -p /data/local/tmp/gms_sys/priv-app/Phonesky \
           /data/local/tmp/gms_sys/priv-app/PrebuiltGmsCore \
           /data/local/tmp/gms_sys/priv-app/GoogleServicesFramework \
           /data/local/tmp/gms_sys/priv-app/GoogleLoginService
'
```

Push the 4 Google APKs and `privapp-permissions-google.xml` into their corresponding directories under `/data/local/tmp/gms_sys/`:

```bash
adb push Phonesky.apk /data/local/tmp/gms_sys/priv-app/Phonesky/Phonesky.apk
adb push PrebuiltGmsCore.apk /data/local/tmp/gms_sys/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk
adb push GoogleServicesFramework.apk /data/local/tmp/gms_sys/priv-app/GoogleServicesFramework/GoogleServicesFramework.apk
adb push GoogleLoginService.apk /data/local/tmp/gms_sys/priv-app/GoogleLoginService/GoogleLoginService.apk
adb push privapp-permissions-google.xml /data/local/tmp/gms_sys/permissions/privapp-permissions-google.xml
```

Wait until **after** GhostLock mounts `/data/local/tmp/gms_sys` before running `system_server` rescan; fix ownership/permissions via root if needed (`chmod 644` on APKs/XML, `chmod 755` on directories).

---

## 3. Deploy Termux One-Tap & Auto-Restore Scripts

1. Configure `rish` in Termux (`~/rish` + `~/rish_shizuku.dex` exported from Shizuku -> Use Shizuku in terminal apps).
2. In Termux, create `~/gms/` and copy both `dist/` binaries, `gl_sdy`, `scripts/device/*.sh`, and `scripts/termux/{root-on.sh,root-off.sh,auto_restore.sh}` into `~/gms/`. Having copies inside `~/gms/` ensures recovery still works if `/data/local/tmp` is cleaned.
3. Install the desktop widget and boot scripts:
   ```bash
   mkdir -p ~/.shortcuts ~/.termux/boot ~/bin
   cp scripts/termux/shortcut-restore-google.sh ~/.shortcuts/恢复Google.sh
   cp scripts/termux/boot-gms-restore ~/.termux/boot/gms-restore
   cp scripts/termux/boot-sshd ~/.termux/boot/sshd
   printf '#!/data/data/com.termux/files/usr/bin/bash\nexec bash "$HOME/gms/root-on.sh" "$@"\n' > ~/bin/gms
   chmod 755 ~/gms/*.sh ~/.shortcuts/恢复Google.sh ~/.termux/boot/* ~/bin/gms
   ```
4. Add a **Termux:Widget** widget to your home screen so you see **恢复Google** directly on the desktop.

---

## 4. First Activation & Google Account Sign-In

1. Open **Shizuku** -> start via Wireless Debugging.
2. Tap **恢复Google** on the tablet home screen (or run `gms` in Termux).
3. Wait ~60–90 seconds:
   - GhostLock gains temporary root on `127.0.0.1:34567`.
   - `gms_sys/{priv-app,permissions}` is bind-mounted over `/system/{priv-app,etc/permissions}`.
   - `post_rescan.sh` moves to PID 1 cgroups, restarts `system_server`, waits for `com.google.android.gms` to appear in `pm list packages -s`, unblocks HAware (`netpolicy:1002` + `network_management:1111`), grants runtime permissions + `deviceidle` whitelist, and firewalls `:34567` to loopback (keeping `gl_sdy` intact and SELinux `Permissive` so bind-mounted APKs are not denied).
4. Open **Google Play Store** and sign into your Google account.

---

## 5. After Any Future Reboot

Because the bootloader is locked, the bind-mount and HAware unblocking reset when the tablet reboots (`deviceidle whitelist` and your Google login/app data remain intact in `/data`):

1. Unlock tablet and tap **Shizuku -> Start** (Wireless Debugging).
2. Tap **恢复Google** on your home screen (or if you started Shizuku within 2 minutes of boot, `Termux:Boot` + `auto_restore.sh` handles it automatically).
3. Play Store and GMS resume working with existing accounts and apps intact.
4. If HAware re-blocks GMS network access later without a reboot, run `gms --unblock` in Termux (unblocks in ~30s without restarting the desktop/framework).

---

## 6. Troubleshooting

| Symptom | Root Cause | Fix |
| --- | --- | --- |
| Play Store shows `"Google Play 商店正在更新，请稍候…"` (`RecoveryModeActivity`) after a reboot | Play Store had auto-updated in `/data/app` (`54.x`), which was pruned on reboot before `/system/priv-app/Phonesky` (`37.6.24`) was bind-mounted | Run `pm clear com.android.vending` and re-run `grant_perms_shell.sh` (does **not** remove your Google account) |
| Play Store opens `ErrorActivity` / `"You're offline"` | HAware blocked GMS UID after framework boot | Run `unblock_gms.sh` via root shell and verify `Before restricted=true` -> `After restricted=false` |
| Endless Google sign-in verification loop (`confirmidentifier`) | Stale half-authenticated account from a mismatched/debug Play Store signature | Settings -> Users & accounts -> Remove Google account; run `pm clear` on `com.android.vending`, `com.google.android.gsf`, `com.google.android.gms`; re-run `grant_perms_shell.sh`; trigger Checkin; sign in cleanly once |
| Play Store force-closes immediately after first sign-in or launch | Android 14 `ForegroundCoordinatorService` requires `deviceidle` exemption for `FOREGROUND_SERVICE_SYSTEM_EXEMPTED` | Run `dumpsys deviceidle whitelist +com.android.vending +com.google.android.gms` |
| Reboot drops GMS back to `23.x` | Modern GMS (`26.44.32`) only lived in `/data/app` while base `PrebuiltGmsCore` wasn't mounted yet at boot | Place `26.44.32` APK directly in `/data/local/tmp/gms_sys/priv-app/PrebuiltGmsCore/PrebuiltGmsCore.apk` |
| Tablet reboots immediately when running `root-off.sh` or finishing `post_rescan.sh` | Running `kill -9` on `gl_sdy` tears down UAF kernel state, OR running `setenforce 1` while `gms_sys` (`shell_data_file`) is bind-mounted over `/system/priv-app` breaks system services | Use the updated `post_rescan.sh` / `root-off.sh` in this repo (only `iptables` `:34567` loopback drop; never `kill -9 gl_sdy` and never `setenforce 1` while mounted) |
