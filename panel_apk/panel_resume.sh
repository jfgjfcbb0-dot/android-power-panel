#!/system/bin/sh
DIR=/sdcard/Download/panel
LISTFILE=$DIR/panel_selected.txt
STATE=$DIR/panel_state.txt
LOGDIR=$DIR/logs
mkdir -p "$LOGDIR"
TS=$(date +%Y%m%d_%H%M%S_%3N)
LOG=$LOGDIR/$TS.log

run_pm() {
  if [ "$(id -u)" = "0" ]; then pm "$@" 2>&1 < /dev/null
  else su -c "pm $*" 2>&1 < /dev/null
  fi
}

{
  echo "=== 恢复 $(date '+%Y-%m-%d %H:%M:%S') ==="
  if [ -f "$STATE" ] && [ "$(cat "$STATE")" = "armed" ]; then
    echo "上次关机处于挂起态，执行自动恢复"
  else
    echo "非挂起态关机"
  fi
} >> "$LOG"

[ -f "$LISTFILE" ] || { echo "(无选中列表文件)" >> "$LOG"; echo "clean" > "$STATE"; cat "$LOG"; exit 0; }

# 同 suspend：循环内 < /dev/null 防止吞清单
while IFS= read -r p || [ -n "$p" ]; do
  [ -z "$p" ] && continue
  case "$p" in \#*) continue;; esac
  out=""
  for i in 1 2 3; do
    out=$(run_pm unsuspend --user 0 "$p")
    echo "$out" | grep -qi "unsuspend" && break
    sleep 1
  done
  echo "已恢复: $p | $out" >> "$LOG"
done < "$LISTFILE"

echo "clean" > "$STATE"
cat "$LOG"
