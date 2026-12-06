#!/system/bin/sh
# Grant missing runtime permissions and add GMS / Play Store to deviceidle whitelist
# to satisfy Android 14+ FOREGROUND_SERVICE_SYSTEM_EXEMPTED requirements.

for pkg in com.android.vending com.google.android.gms com.google.android.gsf; do
  dumpsys package "$pkg" 2>/dev/null \
    | sed -n '/runtime permissions:/,/^[ ]*disabledComponents:/p' \
    | grep 'granted=false' \
    | awk '{print $1}' \
    | sed 's/://g' \
    | while read -r perm; do
        pm grant "$pkg" "$perm" >/dev/null 2>&1 || true
      done
done

dumpsys deviceidle whitelist +com.android.vending >/dev/null 2>&1 || true
dumpsys deviceidle whitelist +com.google.android.gms >/dev/null 2>&1 || true
echo SHELL_GRANT_DONE
