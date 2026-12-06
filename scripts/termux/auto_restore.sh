#!/data/data/com.termux/files/usr/bin/bash
LOG="$HOME/gms/auto_restore.log"
{
  echo "=== $(date) boot auto-restore start ==="
  bash "$HOME/gms/root-on.sh" --boot
  rc=$?
  if [ $rc -ne 0 ] && command -v termux-notification >/dev/null 2>&1; then
    termux-notification --id gms-restore \
      --title "Google 框架待恢复" \
      --content "请先在 Shizuku 点击「启动」，再点击桌面【恢复Google】" >/dev/null 2>&1 || true
  fi
  echo "=== $(date) boot auto-restore end (rc=$rc) ==="
} >> "$LOG" 2>&1
