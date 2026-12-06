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

# /proc/1/environ on MagicOS 8 does not hold BOOTCLASSPATH; read from zygote64/system_server (uid=0) with static fallback.
_bcp=""
_dbcp=""
for _proc in $(pidof zygote64 2>/dev/null) $(pidof system_server 2>/dev/null) 1; do
  [ -r "/proc/$_proc/environ" ] || continue
  [ -z "$_bcp" ] && _bcp=$(tr "\0" "\n" < "/proc/$_proc/environ" 2>/dev/null | grep "^BOOTCLASSPATH=" | cut -d= -f2-)
  [ -z "$_dbcp" ] && _dbcp=$(tr "\0" "\n" < "/proc/$_proc/environ" 2>/dev/null | grep "^DEX2OATBOOTCLASSPATH=" | cut -d= -f2-)
  [ -n "$_bcp" ] && [ -n "$_dbcp" ] && break
done

export BOOTCLASSPATH="${_bcp:-/apex/com.android.art/javalib/core-oj.jar:/apex/com.android.art/javalib/core-libart.jar:/apex/com.android.art/javalib/okhttp.jar:/apex/com.android.art/javalib/bouncycastle.jar:/apex/com.android.art/javalib/apache-xml.jar:/system/framework/framework.jar:/system/framework/framework-graphics.jar:/system/framework/ext.jar:/system/framework/telephony-common.jar:/system/framework/voip-common.jar:/system/framework/ims-common.jar:/system/framework/framework-magic.jar:/system/framework/hnTelephony-common.jar:/system/framework/hnIms-common.jar:/system/framework/emui-addon.jar:/system/framework/com.hihonor.nfc.jar:/system/framework/org.ifaa.android.manager.jar:/system/framework/hwperf.jar:/system/framework/hncustmagic.jar:/system/framework/hncustframework.jar:/system/framework/servicehost.jar:/system/framework/hwcustIms-common.jar:/system/framework/hwcustTelephony-common.jar:/system/framework/hwIAwareAL.jar:/apex/com.android.i18n/javalib/core-icu4j.jar:/apex/com.android.adservices/javalib/framework-adservices.jar:/apex/com.android.adservices/javalib/framework-sdksandbox.jar:/apex/com.android.appsearch/javalib/framework-appsearch.jar:/apex/com.android.btservices/javalib/framework-bluetooth.jar:/apex/com.android.configinfrastructure/javalib/framework-configinfrastructure.jar:/apex/com.android.conscrypt/javalib/conscrypt.jar:/apex/com.android.devicelock/javalib/framework-devicelock.jar:/apex/com.android.healthfitness/javalib/framework-healthfitness.jar:/apex/com.android.ipsec/javalib/android.net.ipsec.ike.jar:/apex/com.android.media/javalib/updatable-media.jar:/apex/com.android.mediaprovider/javalib/framework-mediaprovider.jar:/apex/com.android.mediaprovider/javalib/framework-pdf.jar:/apex/com.android.ondevicepersonalization/javalib/framework-ondevicepersonalization.jar:/apex/com.android.os.statsd/javalib/framework-statsd.jar:/apex/com.android.permission/javalib/framework-permission.jar:/apex/com.android.permission/javalib/framework-permission-s.jar:/apex/com.android.scheduling/javalib/framework-scheduling.jar:/apex/com.android.sdkext/javalib/framework-sdkextensions.jar:/apex/com.android.tethering/javalib/framework-connectivity.jar:/apex/com.android.tethering/javalib/framework-connectivity-t.jar:/apex/com.android.tethering/javalib/framework-tethering.jar:/apex/com.android.uwb/javalib/framework-uwb.jar:/apex/com.android.virt/javalib/framework-virtualization.jar:/apex/com.android.wifi/javalib/framework-wifi.jar:/apex/com.hihonor.hnextservices/javalib/framework-hnextservices.jar}"
export DEX2OATBOOTCLASSPATH="${_dbcp:-/apex/com.android.art/javalib/core-oj.jar:/apex/com.android.art/javalib/core-libart.jar:/apex/com.android.art/javalib/okhttp.jar:/apex/com.android.art/javalib/bouncycastle.jar:/apex/com.android.art/javalib/apache-xml.jar:/system/framework/framework.jar:/system/framework/framework-graphics.jar:/system/framework/ext.jar:/system/framework/telephony-common.jar:/system/framework/voip-common.jar:/system/framework/ims-common.jar:/system/framework/framework-magic.jar:/system/framework/hnTelephony-common.jar:/system/framework/hnIms-common.jar:/system/framework/emui-addon.jar:/system/framework/com.hihonor.nfc.jar:/system/framework/org.ifaa.android.manager.jar:/system/framework/hwperf.jar:/system/framework/hncustmagic.jar:/system/framework/hncustframework.jar:/system/framework/servicehost.jar:/system/framework/hwcustIms-common.jar:/system/framework/hwcustTelephony-common.jar:/system/framework/hwIAwareAL.jar:/apex/com.android.i18n/javalib/core-icu4j.jar}"
export CLASSPATH=/data/local/tmp/network-control.dex

GMS_UID=$(awk '/^com\.google\.android\.gms / {print $2; exit}' /data/system/packages.list 2>/dev/null)
PLAY_UID=$(awk '/^com\.android\.vending / {print $2; exit}' /data/system/packages.list 2>/dev/null)
GMS_UID=${GMS_UID:-10223}
PLAY_UID=${PLAY_UID:-10229}

echo "GMS_UID=$GMS_UID PLAY_UID=$PLAY_UID"
echo "=== BEFORE ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$GMS_UID" 2>&1
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$PLAY_UID" 2>&1

echo "=== ALLOW POLICY (UID 1000 -> netpolicy 1002) ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl allow-policy "$GMS_UID" 2>&1
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl allow-policy "$PLAY_UID" 2>&1

echo "=== ALLOW PACKETS (UID 0 -> network_management 1111) ==="
/system/bin/app_process /system/bin HonorNetworkControl allow-packets "$GMS_UID" 2>&1
/system/bin/app_process /system/bin HonorNetworkControl allow-packets "$PLAY_UID" 2>&1

echo "=== AFTER ==="
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$GMS_UID" 2>&1
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl inspect "$PLAY_UID" 2>&1
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl probe "$GMS_UID" 2>&1
/data/local/tmp/suid 1000 1000 /system/bin/app_process /system/bin HonorNetworkControl probe "$PLAY_UID" 2>&1
