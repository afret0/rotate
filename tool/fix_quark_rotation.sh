#!/bin/bash
ADB="$HOME/Library/Android/sdk/platform-tools/adb"
PKG="com.quark.browser"
CHANGE=310816437
ACTION="${1:-enable}"

echo "== 夸克自转修复（免 Shizuku，一次性）=="
echo "动作: $ACTION（enable=修复 / disable=还原）"
"$ADB" start-server >/dev/null 2>&1
echo "等待平板连接（USB 已授权，或无线调试已 connect）..."
DEV=""
for i in $(seq 1 90); do
    DEV=$("$ADB" devices | awk 'NR>1 && $2=="device" && $1 !~ /^emulator-/ {print $1; exit}')
    [ -n "$DEV" ] && break
    if "$ADB" devices | awk 'NR>1' | grep -q unauthorized; then
        echo "检测到未授权设备：请在平板上点「允许 USB 调试」"
    fi
    sleep 2
done
if [ -z "$DEV" ]; then
    echo "未检测到已授权设备。请连 USB 并在平板弹窗点允许（需开发者选项+USB调试），再双击本脚本。"
    read -r -p "回车退出"
    exit 1
fi
echo "设备: $DEV"

if ! "$ADB" -s "$DEV" shell pm list packages 2>/dev/null | grep -q "package:$PKG"; then
    echo "设备上没有夸克（$PKG），中止。"
    read -r -p "回车退出"
    exit 1
fi

if ! "$ADB" -s "$DEV" shell am compat "$ACTION" "$CHANGE" "$PKG"; then
    echo "命令执行失败（am compat 不可用？把报错发回）。"
    read -r -p "回车退出"
    exit 1
fi

echo "验证 override 状态："
OVERRIDE=$("$ADB" -s "$DEV" shell dumpsys platform_compat 2>/dev/null | grep -A 60 "$PKG" | grep -m1 "$CHANGE")
if [ -n "$OVERRIDE" ]; then
    echo "  $OVERRIDE"
else
    echo "  （dumpsys 未直接找到该条目，格式可能因系统版本不同；以实际播放表现为准）"
fi

echo "重启夸克进程使开关生效（会中断当前播放）..."
"$ADB" -s "$DEV" shell am force-stop "$PKG"
echo "完成。锁定横/竖屏后夸克全屏不再自转；切回自动不受影响；重启平板不丢。"
echo "还原：bash $0 disable"
read -r -p "回车退出"