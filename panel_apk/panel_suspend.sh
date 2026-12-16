#!/system/bin/sh
DIR=/sdcard/Download/panel
LISTFILE=$DIR/panel_selected.txt
STATE=$DIR/panel_state.txt
LOGDIR=$DIR/logs
mkdir -p "$LOGDIR"
TS=$(date +%Y%m%d_%H%M%S_%3N)
LOG=$LOGDIR/$TS.log

# 核心组件，任何情况下都不挂起（即使被勾选）
PROTECT="com.termux moe.shizuku.privileged.api com.example.agenthost com.android.inputmethod.latin"
# 动态加入当前桌面 launcher，防止挂起后黑屏无法操作
LAUNCHER=$(cmd package resolve-activity --brief -c android.intent.category.HOME 2>/dev/null | tail -1)
[ -n "$LAUNCHER" ] && PROTECT="$PROTECT $LAUNCHER"

run_pm() {
  if [ "$(id -u)" = "0" ]; then pm "$@" 2>&1 < /dev/null
  else su -c "pm $*" 2>&1 < /dev/null
  fi
}

{
  echo "=== 挂起 $(date '+%Y-%m-%d %H:%M:%S') ==="
  echo "清单: $LISTFILE"
} >> "$LOG"

[ -f "$LISTFILE" ] || { echo "(无选中列表文件)" >> "$LOG"; echo "clean" > "$STATE"; cat "$LOG"; exit 0; }

# 关键修复：循环内每条命令都 < /dev/null，否则 pm/su 会吞掉 stdin（整个清单文件），导致只处理第一行
while IFS= read -r p || [ -n "$p" ]; do
  [ -z "$p" ] && continue
  case "$p" in \#*) continue;; esac

  echo "$PROTECT" | tr ' ' '\n' | grep -qw "$p" && { echo "跳过(保护): $p" >> "$LOG"; continue; }

  ok=0; out=""
  for i in 1 2 3 4 5; do
    out=$(run_pm suspend --user 0 "$p")
    echo "$out" | grep -q "new suspended state: true" && { ok=1; break; }
    sleep 1
  done
  if [ "$ok" = 1 ]; then echo "已挂起: $p" >> "$LOG"
  else echo "挂起失败: $p | $out" >> "$LOG"; fi

  pids=$(pgrep -f "$p" 2>/dev/null)
  [ -n "$pids" ] && kill -9 $pids 2>/dev/null
done < "$LISTFILE"

echo "armed" > "$STATE"
cat "$LOG"
