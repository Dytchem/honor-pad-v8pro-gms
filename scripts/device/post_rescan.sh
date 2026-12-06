#!/system/bin/sh
# Single-run framework rescan + offline Play Store restore + HAware unblock + permission grant + hardening.
# Executed as uid=0; moves itself into PID 1 root cgroups to survive `pkill -9 system_server`.
# Optional arg $1: callback Activity component to auto-relaunch when finished (e.g. com.dytchem.rodgms/.MainActivity).
#
# CRITICAL SAFETY RULES:
# 1) Do NOT `kill -9 gl_sdy` (tearing down CVE-2026-43499 UAF sockets/fds can trigger kernel panic).
# 2) Do NOT run `setenforce 1` while `/data/local/tmp/gms_sys` (`shell_data_file`) is bind-mounted
#    over `/system/priv-app` and `/system/etc/permissions`; flipping SELinux to Enforcing causes
#    immediate access denials in system_server/installd/zygote and triggers a device reboot.

export PATH=/system/bin:/system/xbin:/product/bin:/vendor/bin

echo $$ > /sys/fs/cgroup/cgroup.procs 2>/dev/null || true
for d in /dev/blkio /dev/cpuctl /dev/cpuset /dev/memcg /dev/freezer /dev/iolimit /dev/workingset; do
  [ -w "$d/cgroup.procs" ] && echo $$ > "$d/cgroup.procs" 2>/dev/null || true
done

CALLBACK_ACT="${1:-com.dytchem.rodgms/.MainActivity}"
LOG=/data/local/tmp/post_rescan.log
STATE=/data/local/tmp/gms_restore.state
LOCK=/data/local/tmp/gms_restore.lock

set_state() {
  printf "STATE=%s\nUPDATED=%s\n" "$1" "$(date +%s 2>/dev/null || echo 0)" > "$STATE" 2>/dev/null || true
  chmod 644 "$STATE" 2>/dev/null || true
}

as_shell() {
  (echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null; exec /data/local/tmp/suid 2000 2000 "$@")
}

echo "=== POST_RESCAN START $(date) (pid=$$) ===" > "$LOG"
chmod 644 "$LOG" 2>/dev/null || true
set_state "RESCANNING"

pkill -9 system_server
sleep 40

for i in $(seq 1 40); do
  if as_shell /system/bin/pm list packages -s 2>/dev/null | grep -q '^package:com\.google\.android\.gms$'; then
    echo "GMS_SYS_READY at $i" >> "$LOG"
    break
  fi
  sleep 2
done

# Allow MagicOS netpolicy / network_management / packageinstaller / deviceidle services to settle
sleep 12

# Offline restore of cached updated Play Store split APKs (avoids slow online self-update after reboot)
VUPD="/data/local/tmp/gms_sys/vending_update"
if [ -f "$VUPD/base.apk" ]; then
  set_state "INSTALLING_PLAY"
  cur_vc=$(as_shell /system/bin/dumpsys package com.android.vending 2>/dev/null | awk -F= '/versionCode=/{print $2; exit}' | awk '{print $1}')
  cached_vc=$(cat "$VUPD/.version" 2>/dev/null || echo 0)
  if [ -n "$cached_vc" ] && [ "${cur_vc:-0}" -lt "$cached_vc" ]; then
    echo "OFFLINE_VENDING_RESTORE $cur_vc -> $cached_vc" >> "$LOG"
    total_sz=0
    for apk in "$VUPD"/*.apk; do
      [ -f "$apk" ] || continue
      sz=$(wc -c < "$apk" | tr -d ' ')
      total_sz=$((total_sz + sz))
    done
    if [ "$total_sz" -gt 0 ]; then
      sess_out=$(as_shell /system/bin/pm install-create -r -g -S "$total_sz" 2>&1)
      echo "$sess_out" >> "$LOG"
      sid=$(printf "%s" "$sess_out" | sed -n 's/.*\[\([0-9]*\)\].*/\1/p')
      if [ -n "$sid" ]; then
        ok_w=1
        for apk in "$VUPD"/*.apk; do
          [ -f "$apk" ] || continue
          sz=$(wc -c < "$apk" | tr -d ' ')
          bname=$(basename "$apk")
          if ! as_shell /system/bin/pm install-write -S "$sz" "$sid" "$bname" "$apk" >> "$LOG" 2>&1; then
            ok_w=0
            break
          fi
        done
        if [ "$ok_w" -eq 1 ]; then
          as_shell /system/bin/pm install-commit "$sid" >> "$LOG" 2>&1 || true
        else
          as_shell /system/bin/pm install-abandon "$sid" >> "$LOG" 2>&1 || true
        fi
      fi
    fi
  else
    echo "VENDING_ALREADY_UP_TO_DATE ($cur_vc >= $cached_vc)" >> "$LOG"
  fi
fi

set_state "UNBLOCKING"
/system/bin/sh /data/local/tmp/unblock_gms.sh >> "$LOG" 2>&1 || true

set_state "PERMS"
as_shell /system/bin/sh /data/local/tmp/grant_perms_shell.sh >> "$LOG" 2>&1 || true

# Restrict GhostLock TCP :34567 to loopback without killing gl_sdy or toggling setenforce 1
if command -v iptables >/dev/null 2>&1; then
  iptables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null \
    || iptables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || true
  ip6tables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null \
    || ip6tables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || true
  echo "PORT_34567_LOOPBACK_ONLY" >> "$LOG"
fi

echo "SELINUX=$(getenforce 2>/dev/null)" >> "$LOG"
echo "=== POST_RESCAN_DONE $(date) ===" >> "$LOG"
set_state "DONE"
rmdir "$LOCK" 2>/dev/null || rm -rf "$LOCK" 2>/dev/null || true

as_shell /system/bin/cmd notification post -S bigtext -t "Google 服务已恢复" "rod_gms_done" "GMS 挂载、Play 商店及网络放行已完成，可直接打开使用。" >/dev/null 2>&1 || true
if [ -n "$CALLBACK_ACT" ] && [ "$CALLBACK_ACT" != "none" ]; then
  as_shell /system/bin/am start -n "$CALLBACK_ACT" --ez from_rescan true >/dev/null 2>&1 || true
fi
