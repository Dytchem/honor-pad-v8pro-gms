#!/system/bin/sh
# Single-run framework rescan + HAware unblock + permission grant + harden script.
# Executed as uid=0; moves itself into PID 1 root cgroups to survive `pkill -9 system_server`.
# NOTE: Do NOT kill -9 gl_sdy (CVE-2026-43499 process); tearing down its UAF socket/fd state
# can trigger CONFIG_PANIC_ON_OOPS=y kernel panic. Instead, restore SELinux Enforcing and block
# non-loopback traffic to TCP port 34567.

echo $$ > /sys/fs/cgroup/cgroup.procs 2>/dev/null || true
for d in /dev/blkio /dev/cpuctl /dev/cpuset /dev/memcg /dev/freezer /dev/iolimit /dev/workingset; do
  [ -w "$d/cgroup.procs" ] && echo $$ > "$d/cgroup.procs" 2>/dev/null || true
done

KEEP_SELINUX_PERMISSIVE="${1:-0}"
LOG=/data/local/tmp/post_rescan.log
echo "=== POST_RESCAN START $(date) (pid=$$) ===" > "$LOG"
chmod 644 "$LOG" 2>/dev/null || true

pkill -9 system_server
sleep 40

for i in $(seq 1 40); do
  if (echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null; exec /data/local/tmp/suid 2000 2000 /system/bin/pm list packages -s 2>/dev/null) | grep -q com.google.android.gms; then
    echo "GMS_SYS_READY at $i" >> "$LOG"
    break
  fi
  sleep 2
done

# Allow MagicOS netpolicy / network_management / deviceidle services to finish initializing
sleep 15

/system/bin/sh /data/local/tmp/unblock_gms.sh >> "$LOG" 2>&1 || true
(echo u:r:shell:s0 > /proc/self/attr/current 2>/dev/null; exec /data/local/tmp/suid 2000 2000 /system/bin/sh /data/local/tmp/grant_perms_shell.sh) >> "$LOG" 2>&1 || true

if [ "$KEEP_SELINUX_PERMISSIVE" != "1" ]; then
  setenforce 1 2>/dev/null || true
  echo "SELINUX=$(getenforce 2>/dev/null)" >> "$LOG"
  if command -v iptables >/dev/null 2>&1; then
    iptables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null \
      || iptables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || true
    ip6tables -C INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null \
      || ip6tables -I INPUT ! -i lo -p tcp --dport 34567 -j DROP 2>/dev/null || true
    echo "PORT_34567_LOOPBACK_ONLY" >> "$LOG"
  fi
fi

echo "=== POST_RESCAN_DONE $(date) ===" >> "$LOG"
