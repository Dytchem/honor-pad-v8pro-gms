#!/system/bin/sh
# Single-run framework rescan + HAware unblock + permission grant + port hardening script.
# Executed as uid=0; moves itself into PID 1 root cgroups to survive `pkill -9 system_server`.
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

LOG=/data/local/tmp/post_rescan.log
echo "=== POST_RESCAN START $(date) (pid=$$) ===" > "$LOG"
chmod 644 "$LOG" 2>/dev/null || true

pkill -9 system_server
sleep 40

for i in $(seq 1 40); do
  if (echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null; exec /data/local/tmp/suid 2000 2000 /system/bin/pm list packages -s 2>/dev/null) | grep -q '^package:com\.google\.android\.gms$'; then
    echo "GMS_SYS_READY at $i" >> "$LOG"
    break
  fi
  sleep 2
done

# Allow MagicOS netpolicy / network_management / deviceidle services to finish initializing
sleep 15

/system/bin/sh /data/local/tmp/unblock_gms.sh >> "$LOG" 2>&1 || true
(echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null; exec /data/local/tmp/suid 2000 2000 /system/bin/sh /data/local/tmp/grant_perms_shell.sh) >> "$LOG" 2>&1 || true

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
