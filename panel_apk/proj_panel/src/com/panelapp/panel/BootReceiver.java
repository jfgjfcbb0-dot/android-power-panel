package com.panelapp.panel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 开机自启：
 *  - 重启后自动运行恢复脚本，把挂起的应用恢复（不论上次是否正常关机）。
 *  - 脚本内会读 panel_state.txt 判断"关机时是否处于挂起态"。
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        new Thread(() -> {
            try {
                Process p = Runtime.getRuntime().exec(
                        new String[]{"su", "-c", "sh /sdcard/Download/panel/panel_resume.sh"});
                p.waitFor();
            } catch (Exception ignored) {
            }
        }).start();
    }
}
