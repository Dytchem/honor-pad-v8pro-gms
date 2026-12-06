#!/data/data/com.termux/files/usr/bin/bash
# Harden temporary root state without killing gl_sdy (killing gl_sdy can trigger UAF kernel panic).
# Restores SELinux Enforcing and restricts TCP port 34567 to loopback only.
set -u
PORT=34567
FULL=0
[ "${1:-}" = "--full" ] && FULL=1

MSG(){ printf "\033[1;32m[*]\033[0m %s\n" "$*"; }
WARN(){ printf "\033[1;33m[!]\033[0m %s\n" "$*"; }
rsend(){ printf "%s\nexit\n" "$1" | nc -w 4 127.0.0.1 $PORT 2>/dev/null; }
rhas(){ nc -z -w 2 127.0.0.1 $PORT 2>/dev/null; }

if ! rhas; then
  WARN "No active GhostLock session on 127.0.0.1:$PORT"
  exit 0
fi

if [ $FULL -eq 1 ]; then
  MSG "Unmounting GMS systemless bind mounts..."
  rsend "umount /system/priv-app 2>/dev/null; umount /system/etc/permissions 2>/dev/null; echo UMOUNTED"
fi

MSG "Restricting TCP $PORT to loopback only (leaving gl_sdy process intact to avoid UAF panic)..."
rsend "iptables -C INPUT ! -i lo -p tcp --dport $PORT -j DROP 2>/dev/null || iptables -I INPUT ! -i lo -p tcp --dport $PORT -j DROP 2>/dev/null; ip6tables -C INPUT ! -i lo -p tcp --dport $PORT -j DROP 2>/dev/null || ip6tables -I INPUT ! -i lo -p tcp --dport $PORT -j DROP 2>/dev/null; echo FW_OK" | grep -q "FW_OK" && MSG "Firewall applied" || WARN "iptables unavailable"

MSG "Restoring SELinux Enforcing..."
rsend "setenforce 1; getenforce" | grep -qi enforcing && MSG "SELinux: Enforcing" || WARN "Check SELinux status manually"
