#!/system/bin/sh
# Unblock Honor HAware / pgNetFilter single-UID network restriction for GMS & Play Store.
# Requires uid=0 root shell; switches SELinux domain to u:r:shell:s0 so servicemanager allows binder lookup.

echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null || true

export ANDROID_DATA=/data
export ANDROID_ART_ROOT=/apex/com.android.art
export ANDROID_TZDATA_ROOT=/apex/com.android.tzdata
export ANDROID_ASSETS=/system/app
export ANDROID_ROOT=/system
export ANDROID_I18N_ROOT=/apex/com.android.i18n
export ANDROID_STORAGE=/storage
export PATH=/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:/vendor/xbin

if [ -r /proc/1/environ ]; then
  _bcp=$(tr "\0" "\n" < /proc/1/environ | grep "^BOOTCLASSPATH=" | cut -d= -f2-)
  _dbcp=$(tr "\0" "\n" < /proc/1/environ | grep "^DEX2OATBOOTCLASSPATH=" | cut -d= -f2-)
  [ -n "$_bcp" ] && export BOOTCLASSPATH="$_bcp"
  [ -n "$_dbcp" ] && export DEX2OATBOOTCLASSPATH="$_dbcp"
fi
export CLASSPATH=/data/local/tmp/network-control.dex

GMS_UID=$(awk '/^com\.google\.android\.gms / {print $2; exit}' /data/system/packages.list 2>/dev/null)
PLAY_UID=$(awk '/^com\.android\.vending / {print $2; exit}' /data/system/packages.list 2>/dev/null)
GMS_UID=${GMS_UID:-10223}
PLAY_UID=${PLAY_UID:-10229}

echo "GMS_UID=$GMS_UID PLAY_UID=$PLAY_UID"
echo "=== BEFORE ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$GMS_UID"
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$PLAY_UID"

echo "=== ALLOW POLICY (UID 1000 -> netpolicy 1002) ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl allow-policy "$GMS_UID"
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl allow-policy "$PLAY_UID"

echo "=== ALLOW PACKETS (UID 0 -> network_management 1111) ==="
/system/bin/app_process /system/bin HonorNetworkControl allow-packets "$GMS_UID"
/system/bin/app_process /system/bin HonorNetworkControl allow-packets "$PLAY_UID"

echo "=== AFTER ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$GMS_UID"
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$PLAY_UID"
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl probe "$GMS_UID"
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl probe "$PLAY_UID"
