package com.reawork.tftpatcher;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class ContributorsActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(AppUi.BG);
        getWindow().setNavigationBarColor(AppUi.BG);
        LinearLayout root = AppUi.column(this);
        root.setBackgroundColor(AppUi.BG);
        root.setPadding(dp(24), dp(16), dp(24), dp(24));
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        UiIconView back = new UiIconView(this, "back", AppUi.TEXT);
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setBackground(AppUi.shape(this, AppUi.SURFACE, 0, 16));
        back.setContentDescription("返回");
        back.setOnClickListener(view -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = AppUi.text(this, "贡献人员", 24, AppUi.TEXT);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(dp(16), 0, 0, 0);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));
        String[] contributors = getResources().getStringArray(R.array.contributors);
        String[] roles = getResources().getStringArray(R.array.contributors_roles);
        TextView summary = AppUi.text(this, contributors.length + " 位伙伴，一起让调试更好用。", 13, AppUi.MUTED);
        summary.setPadding(dp(2), dp(24), 0, dp(20));
        root.addView(summary);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout people = AppUi.card(this);
        people.setPadding(dp(18), dp(4), dp(18), dp(4));
        for (int i = 0; i < contributors.length; i++) {
            if (i > 0) people.addView(AppUi.divider(this), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            String role = i < roles.length ? roles[i] : "";
            people.addView(person(contributors[i], role), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(92)));
        }
        scroll.addView(people);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }
    private LinearLayout person(String name, String role) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar = AppUi.text(this, name.isEmpty() ? "·" : name.substring(0, 1), 20, AppUi.ACCENT);
        avatar.setGravity(Gravity.CENTER);
        avatar.setTypeface(null, Typeface.BOLD);
        avatar.setBackground(AppUi.shape(this, 0xFF402329, 0, 16));
        row.addView(avatar, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout text = AppUi.column(this);
        text.setPadding(dp(16), 0, 0, 0);
        TextView personName = AppUi.text(this, name, 17, AppUi.TEXT);
        personName.setTypeface(null, Typeface.BOLD);
        text.addView(personName);
        if (role != null && !role.trim().isEmpty()) {
            TextView description = AppUi.text(this, role.trim(), 12, AppUi.MUTED);
            LinearLayout.LayoutParams roleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            roleParams.topMargin = dp(6);
            text.addView(description, roleParams);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        return row;
    }
    @Override public void finish() {
        super.finish();
        overridePendingTransition(R.anim.settings_page_back_enter, R.anim.settings_page_back_exit);
    }
    private int dp(int value) { return AppUi.dp(this, value); }
}
