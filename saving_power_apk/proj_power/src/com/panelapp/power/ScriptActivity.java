package com.panelapp.power;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;

/**
 * 通用脚本执行 Activity：
 * 用 su -c "sh <scriptPath()>" 执行 /sdcard 上的脚本，
 * 读 stdout + stderr，waitFor 后把结果 post 回主线程显示，
 * 最后再读与脚本同名的 .log 尾部追加显示。
 *
 * 子类只需覆写 scriptPath() / titleText()。
 */
public class ScriptActivity extends Activity {

    /** 要执行的脚本绝对路径（子类覆写）。 */
    protected String scriptPath() {
        return "/sdcard/Download/panel/power_save.sh";
    }

    /** 界面标题（子类覆写）。 */
    protected String titleText() {
        return "节省功耗\n（挂起后台应用 · 不启动 AI）";
    }

    /** 与脚本同名的日志文件（.sh -> .log）。 */
    protected String logPath() {
        String s = scriptPath();
        if (s.endsWith(".sh")) {
            return s.substring(0, s.length() - 3) + ".log";
        }
        return s + ".log";
    }

    private TextView output;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = new ScrollView(this);
        output = new TextView(this);
        output.setBackgroundColor(Color.parseColor("#101418"));
        output.setTextColor(Color.parseColor("#e6e6e6"));
        output.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        output.setGravity(Gravity.START);
        output.setPadding(dp(12), dp(12), dp(12), dp(12));
        scrollView.addView(output);
        setContentView(scrollView);

        output.setText(titleText() + "\n\n正在执行，请稍候…\n");

        final String path = scriptPath();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String result = runScript(path);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        output.setText(result);
                    }
                });
            }
        }).start();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    /** 执行脚本并收集输出，最后追加日志尾部。 */
    private String runScript(String path) {
        StringBuilder sb = new StringBuilder(titleText()).append("\n\n");
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", "sh " + path});

            // 并行读 stdout / stderr，避免管道缓冲写满造成死锁
            StringBuilder outSb = new StringBuilder();
            StringBuilder errSb = new StringBuilder();
            Thread t1 = new Thread(new Runnable() {
                @Override public void run() { drain(p.getInputStream(), outSb); }
            });
            Thread t2 = new Thread(new Runnable() {
                @Override public void run() { drain(p.getErrorStream(), errSb); }
            });
            t1.start();
            t2.start();
            p.waitFor();
            t1.join();
            t2.join();

            sb.append(outSb);
            if (errSb.length() > 0) {
                sb.append("\n[stderr]\n").append(errSb);
            }
        } catch (Exception e) {
            sb.append("ERROR: ").append(e).append("\n");
        } finally {
            if (p != null) p.destroy();
        }

        sb.append("\n===== 日志尾部 =====").append("\n");
        sb.append(readLogTail(logPath()));
        return sb.toString();
    }

    private void drain(InputStream is, StringBuilder sb) {
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append("\n");
            }
        } catch (Exception ignored) {
            // 忽略流关闭/中断异常
        }
    }

    /** 读取日志文件尾部最多 2500 字节。 */
    private String readLogTail(String path) {
        File f = new File(path);
        if (!f.exists()) {
            return "(日志文件不存在: " + path + ")\n";
        }
        FileInputStream fis = null;
        try {
            fis = new FileInputStream(f);
            long skip = f.length() - 2500;
            if (skip > 0) fis.skip(skip);
            byte[] buf = new byte[2500];
            int n = fis.read(buf);
            return new String(buf, 0, n > 0 ? n : 0, "UTF-8");
        } catch (Exception e) {
            return "ERROR reading log: " + e + "\n";
        } finally {
            if (fis != null) {
                try { fis.close(); } catch (Exception ignored) {}
            }
        }
    }
}
