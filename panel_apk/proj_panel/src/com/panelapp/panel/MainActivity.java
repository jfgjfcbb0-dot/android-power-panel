package com.panelapp.panel;

import android.app.ListActivity;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 功耗管理面板 v6：
 *  - 勾选状态存在数据层 Set<String> checkedPkgs，不依赖 ListView 视图复用
 *  - 一键启动 = 挂起勾选项；一键关闭 = 全部恢复
 */
public class MainActivity extends ListActivity {

    private static final String DIR = "/sdcard/Download/panel";
    private static final String LIST_FILE = DIR + "/panel_selected.txt";
    private static final String SUSPEND_SH = DIR + "/panel_suspend.sh";
    private static final String RESUME_SH = DIR + "/panel_resume.sh";

    private SharedPreferences sp;
    private final List<AppEntry> apps = new ArrayList<>();
    private final Set<String> checkedPkgs = new HashSet<>();   // 唯一可信勾选来源
    private final Set<String> pendingCheck = new HashSet<>(); // 切主题后恢复
    private TextView status;
    private boolean showSystem = false;

    /** 一键勾选预选包名：设备相关，默认留空；按需在此补充或由面板动态列出 */
    private static final Set<String> PRESET = new HashSet<>();

    static class AppEntry {
        String label;
        String pkg;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("panel", MODE_PRIVATE);
        setTheme(sp.getBoolean("dark", true)
                ? android.R.style.Theme_DeviceDefault
                : android.R.style.Theme_DeviceDefault_Light);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        // 避开屏幕边缘手势屏蔽区：左右加 padding，按钮加高
        bar.setPadding(dp(24), dp(8), dp(24), dp(8));
        Button btnOn = new Button(this);    btnOn.setText("一键启动");
        Button btnOff = new Button(this);   btnOff.setText("一键关闭");
        Button btnMode = new Button(this);   btnMode.setText(sp.getBoolean("dark", true) ? "亮色" : "暗色");
        Button btnSys = new Button(this);    btnSys.setText("系统应用");
        Button btnPreset = new Button(this); btnPreset.setText("一键勾选");
        Button btnClear = new Button(this); btnClear.setText("清空");
        Button btnLog = new Button(this);    btnLog.setText("日志");
        for (Button b : new Button[]{btnOn, btnOff, btnMode, btnSys, btnPreset, btnClear, btnLog})
            b.setMinHeight(dp(48));
        bar.addView(btnOn); bar.addView(btnOff); bar.addView(btnMode);
        bar.addView(btnSys); bar.addView(btnPreset); bar.addView(btnClear); bar.addView(btnLog);
        root.addView(bar);

        status = new TextView(this);
        status.setPadding(24, 24, 24, 24);
        root.addView(status);

        ListView lv = new ListView(this);
        lv.setId(android.R.id.list);
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);

        btnOn.setOnClickListener(v -> runSuspend());
        btnOff.setOnClickListener(v -> runResume());
        btnMode.setOnClickListener(v -> {
            pendingCheck.clear();
            pendingCheck.addAll(checkedPkgs); // 切主题前保存
            sp.edit().putBoolean("dark", !sp.getBoolean("dark", true)).apply();
            recreate();
        });
        btnSys.setOnClickListener(v -> { showSystem = !showSystem; loadApps(); });
        btnPreset.setOnClickListener(v -> {
            checkedPkgs.addAll(PRESET);
            ((ArrayAdapter<?>) getListAdapter()).notifyDataSetChanged();
            status.setText("已预选 " + PRESET.size() + " 个（仅 power_save 清单内）");
        });
        btnClear.setOnClickListener(v -> {
            checkedPkgs.clear();
            ((ArrayAdapter<?>) getListAdapter()).notifyDataSetChanged();
        });
        btnLog.setOnClickListener(v -> new Thread(() -> {
            try {
                Runtime.getRuntime().exec(new String[]{"su", "-c",
                        "cp -f $(ls -t /sdcard/Download/panel/logs/*.log 2>/dev/null | head -1) " +
                        "/sdcard/Download/panel_latest.log 2>/dev/null; " +
                        "am start -a android.intent.action.VIEW -d file:///sdcard/Download/panel/logs -t resource/folder"}).waitFor();
            } catch (Exception ignored) {
            }
            runOnUiThread(() -> Toast.makeText(this,
                    "日志已复制到 Download/panelapp_latest.log", Toast.LENGTH_LONG).show());
        }).start());

        loadApps();
    }

    private void loadApps() {
        status.setText("正在读取应用列表…");
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> installed = pm.getInstalledApplications(0);
            List<AppEntry> out = new ArrayList<>();
            for (ApplicationInfo ai : installed) {
                boolean sys = (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
                if (sys != showSystem) continue;
                AppEntry e = new AppEntry();
                e.label = pm.getApplicationLabel(ai).toString();
                e.pkg = ai.packageName;
                out.add(e);
            }
            out.sort((a, b) -> a.label.compareToIgnoreCase(b.label));

            Set<String> suspended = new HashSet<>();
            try {
                Process sp = Runtime.getRuntime().exec(new String[]{"su", "-c",
                        "dumpsys package | awk '/Package \\[/{p=$2; gsub(/[\\[\\]]/,\"\",p)} /suspended=true/{print p}' | sort -u"});
                BufferedReader bsp = new BufferedReader(new InputStreamReader(sp.getInputStream()));
                String l;
                while ((l = bsp.readLine()) != null)
                    if (!l.trim().isEmpty()) suspended.add(l.trim());
                sp.waitFor();
            } catch (Exception ignored) {}
            final Set<String> suspendedFinal = suspended;

            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(out);
                List<String> names = new ArrayList<>();
                for (AppEntry e : apps)
                    names.add((suspendedFinal.contains(e.pkg) ? "[挂起] " : "") + e.label + "  (" + e.pkg + ")");

                checkedPkgs.addAll(pendingCheck); // 恢复切主题前的勾选
                pendingCheck.clear();

                ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                        android.R.layout.simple_list_item_multiple_choice, names) {
                    @Override
                    public View getView(int position, View cv, ViewGroup parent) {
                        View v = super.getView(position, cv, parent);
                        CheckedTextView ctv = (CheckedTextView) v.findViewById(android.R.id.text1);
                        ctv.setChecked(checkedPkgs.contains(apps.get(position).pkg));
                        return v;
                    }
                };
                setListAdapter(adapter);
                getListView().setOnItemClickListener((parent, v, pos, id) -> {
                    String pkg = apps.get(pos).pkg;
                    if (checkedPkgs.contains(pkg)) checkedPkgs.remove(pkg);
                    else checkedPkgs.add(pkg);
                    adapter.notifyDataSetChanged();
                });
                status.setText((showSystem ? "系统" : "用户") + "应用 " + apps.size()
                        + " 个；已挂起 " + suspendedFinal.size() + "；已选 " + checkedPkgs.size());
            });
        }).start();
    }

    private void runSuspend() {
        StringBuilder sb = new StringBuilder();
        for (String p : checkedPkgs) sb.append(p).append("\n");
        writeFile(LIST_FILE, sb.toString());
        execScript(SUSPEND_SH, "已按勾选挂起（" + checkedPkgs.size() + " 个）");
    }

    private void runResume() {
        execScript(RESUME_SH, "已全部恢复");
    }

    private void writeFile(String path, String content) {
        try {
            // 先写 app 私有目录，再 su cp 到 /sdcard，绕过 Android 11 scoped storage 限制
            String tmp = getCacheDir() + "/selected.tmp";
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(content.getBytes());
            fos.close();
            Runtime.getRuntime().exec(new String[]{"su", "-c", "cp -f " + tmp + " " + path}).waitFor();
        } catch (Exception e) {
            status.setText("写文件失败: " + e);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void execScript(String script, String okMsg) {
        status.setText("正在执行…");
        new Thread(() -> {
            StringBuilder out = new StringBuilder();
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "sh " + script + " < /dev/null"});
                BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
                String line;
                while ((line = br.readLine()) != null) out.append(line).append("\n");
                p.waitFor();
            } catch (Exception e) {
                out.append("ERR: ").append(e);
            }
            final String res = out.toString();
            runOnUiThread(() -> {
                status.setText(okMsg + "\n" + res);
                Toast.makeText(this, okMsg, Toast.LENGTH_SHORT).show();
                loadApps(); // 刷新挂起状态
            });
        }).start();
    }
}
