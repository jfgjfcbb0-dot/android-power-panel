#!/system/bin/sh
# ============================================================
#  节省功耗  power_save.sh
#  挂起"未被保护、也未被用户跳过"的后台应用，省电省内存。
#  本脚本不启动任何 AI，也绝不挂起保护名单中的应用。
#  日志写入与脚本同名的 .log（APK 读取其尾部显示）。
# ============================================================

# ---------- 1. 绝对保护名单（任何情况下都不得挂起）----------
# 按自己的设备补充：输入法、浏览器、Termux/Shizuku、宿主助手等。
PROTECT="com.example.agenthost com.termux moe.shizuku.privileged.api com.android.inputmethod.latin"

# ---------- 2. 用户可跳过列表（每行一个包名，# 开头为注释）----------
SKIPFILE=/sdcard/Download/panel/power_save_skip.txt

# ---------- 3. 候选挂起列表 ----------
# 示例：把需要挂起的后台包名写在这里；实际名单建议由面板按已安装应用动态勾选。
# 每行/每空格一个包名，例如：
# LIST="com.example.app1 com.example.app2"
LIST=""

LOG=/sdcard/Download/panel/power_save.log

# ---------- 开始 ----------
: > "$LOG"
echo "===== 节省功耗：开始 =====" >> "$LOG"
date >> "$LOG"
echo "候选包数: $(echo "$LIST" | wc -w)" >> "$LOG"

for p in $LIST; do
  # 1) 保护名单 → 直接跳过
  echo "$PROTECT" | grep -qw "$p" && {
    echo "跳过(保护名单): $p" >> "$LOG"
    continue
  }

  # 2) 用户勾选跳过 → 直接跳过
  if [ -f "$SKIPFILE" ] && grep -qw "$p" "$SKIPFILE"; then
    echo "跳过(用户勾选): $p" >> "$LOG"
    continue
  fi

  # 3) 尝试挂起，最多 3 次
  for i in 1 2 3; do
    if su -c "pm suspend --user 0 $p" 2>/dev/null | grep -q "new suspended state: true"; then
      echo "已挂起: $p" >> "$LOG"
      break
    fi
    sleep 1
  done

  # 4) 强杀残留进程
  su -c "for pid in \$(pgrep -f $p); do kill -9 \$pid 2>/dev/null; done" 2>/dev/null
done

# ---------- 5. 执行后自检 ----------
echo "" >> "$LOG"
echo "===== 自检 =====" >> "$LOG"
echo "MemAvailable: $(grep MemAvailable /proc/meminfo 2>/dev/null)" >> "$LOG"
echo "===== 节省功耗：完成 =====" >> "$LOG"

# 日志打到 stdout，APK 一并显示
cat "$LOG"
