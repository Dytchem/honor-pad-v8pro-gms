#!/system/bin/sh
# Grant missing runtime permissions and add GMS / Play Store / ROD GMS Helper
# to deviceidle whitelist to satisfy Android 14+ foreground-service and background stability.

for pkg in com.android.vending com.google.android.gms com.google.android.gsf; do
  dumpsys package "$pkg" 2>/dev/null \
    | sed -n '1,/Hidden system packages:/p' \
    | awk '/runtime permissions:/{in_rt=1; next} in_rt && /^[ ]*(disabledComponents:|enabledComponents:|User |install permissions:|declared permissions:)/{exit} in_rt && /granted=false/{sub(/:.*/, "", $1); print $1}' \
    | sort -u \
    | while read -r perm; do
        [ -n "$perm" ] && pm grant "$pkg" "$perm" >/dev/null 2>&1 || true
      done
done

for wl_pkg in com.android.vending com.google.android.gms com.google.android.gsf com.dytchem.rodgms; do
  dumpsys deviceidle whitelist "+$wl_pkg" >/dev/null 2>&1 || true
  cmd appops set "$wl_pkg" RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true
  cmd appops set "$wl_pkg" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
  cmd activity unfreeze --sticky "$wl_pkg" >/dev/null 2>&1 || true
done
echo SHELL_GRANT_DONE
