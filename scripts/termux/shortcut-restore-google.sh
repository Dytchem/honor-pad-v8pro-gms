#!/data/data/com.termux/files/usr/bin/bash
bash "$HOME/gms/root-on.sh"
echo ""
echo "5 秒后自动关闭窗口（或按回车立即关闭）..."
read -r -t 5 _ || true
