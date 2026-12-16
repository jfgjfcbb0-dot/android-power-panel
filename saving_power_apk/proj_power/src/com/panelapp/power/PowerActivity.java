package com.panelapp.power;

public class PowerActivity extends ScriptActivity {

    @Override
    protected String scriptPath() {
        return "/sdcard/Download/panel/power_save.sh";
    }

    @Override
    protected String titleText() {
        return "节省功耗\n（挂起后台应用 · 不启动 AI）";
    }
}
