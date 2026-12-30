package com.morainet.mcos.android.demo.screen;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

/** Isolated synthetic content for real screen projection tests. Only in the test APK. */
public final class ScreenFixtureActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView page = new TextView(this);
        page.setBackgroundColor(0xfff3f6ff);
        page.setTextColor(0xff18285f);
        page.setTextSize(23);
        page.setGravity(Gravity.CENTER);
        page.setText("MCOS  ·  屏幕识别测试\n\n\nMCOS 测试 · 春季读书会\n\n2027 年 4 月 18 日  14:30–16:00\n\n湖畔书屋  302 室\n\n编号  QF-728\n\n\n仅供测试");
        setContentView(page);
    }
}
