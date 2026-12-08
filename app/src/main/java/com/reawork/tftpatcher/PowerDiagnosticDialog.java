package com.reawork.tftpatcher;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Custom diagnostic panel. Packet age is distinct from unknown vehicle source age. */
final class PowerDiagnosticDialog extends Dialog {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final PowerDiagnosticPoller<PowerDiagnosticProtocol.Sample> poller;
    private final TextView value;
    private final TextView state;
    private final TextView detail;
    private final TextView timing;
    private final TextView toggle;
    private long lastSuccessAt;
    private String lastSuccessWall = "尚无回执";
    private boolean dismissed;
    private boolean latestFailed;
    private PowerDiagnosticProtocol.Sample latest;

    private final Runnable ageRefresh = new Runnable() {
        @Override public void run() {
            if (dismissed) return;
            renderAge();
            handler.postDelayed(this, 250);
        }
    };

    PowerDiagnosticDialog(Context context, PowerDiagnosticPoller.Reader<PowerDiagnosticProtocol.Sample> reader) {
        super(context);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = column();
        root.setPadding(dp(22), dp(10), dp(22), dp(18));
        root.setBackgroundColor(AppUi.BG);
        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        UiIconView back = new UiIconView(context, "back", AppUi.TEXT);
        back.setContentDescription("返回车辆页面");
        back.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        back.setOnClickListener(v -> dismiss());
        titleRow.addView(back, new LinearLayout.LayoutParams(dp(44), dp(52)));
        TextView title = text("功率诊断", 21, AppUi.TEXT);
        title.setTypeface(null, Typeface.BOLD);
        title.setPadding(dp(8), 0, 0, 0);
        title.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, dp(52), 1));
        root.addView(titleRow);
        ScrollView scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = column();
        body.setPadding(0, dp(24), 0, dp(20));
        LinearLayout live = column();
        live.setPadding(dp(22), dp(24), dp(22), dp(22));
        live.setBackground(AppUi.shape(context, AppUi.SURFACE, 0, 22));
        live.addView(text("当前 raw", 13, AppUi.MUTED));
        value = text("—", 52, AppUi.ACCENT);
        value.setTypeface(null, Typeface.BOLD);
        value.setPadding(0, dp(12), 0, dp(12));
        live.addView(value);
        state = text("尚未开始", 13, AppUi.TEXT);
        live.addView(state);
        timing = text("", 11, AppUi.MUTED);
        timing.setPadding(0, dp(10), 0, 0);
        live.addView(timing);
        body.addView(live);
        TextView note = text("原始数值，未标定为瓦数。", 11, AppUi.MUTED);
        note.setPadding(dp(2), dp(12), 0, dp(26));
        body.addView(note);
        LinearLayout details = column();
        details.setVisibility(View.GONE);
        TextView more = button("详细数据");
        body.addView(more, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        more.setOnClickListener(v -> {
            boolean open = AppMotion.toggleExpansion(details);
            more.setText(open ? "收起数据" : "详细数据");
        });
        detail = text("车速字段：—\n功率 / 车速比值：—", 13, AppUi.MUTED);
        detail.setTypeface(Typeface.MONOSPACE);
        detail.setPadding(dp(16), dp(18), dp(16), dp(18));
        detail.setLineSpacing(dp(8), 1f);
        detail.setTextIsSelectable(true);
        details.addView(detail);
        body.addView(details);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        toggle = AppUi.button(context, "开始读取", true);
        root.addView(toggle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        setContentView(root);
        setCanceledOnTouchOutside(false);
        poller = new PowerDiagnosticPoller<>((action, delay) -> {
            handler.postDelayed(action, delay);
            return () -> handler.removeCallbacks(action);
        }, reader, new PowerDiagnosticPoller.Listener<PowerDiagnosticProtocol.Sample>() {
            @Override public void onSample(PowerDiagnosticProtocol.Sample sample) { receive(sample); }
            @Override public void onError(Throwable error) { failed(error); }
            @Override public void onRunningChanged(boolean running) {
                toggle.setText(running ? "暂停读取" : "继续读取");
                if (!running) { value.setText("—"); state.setText("已暂停"); renderDetail(true); }
                else state.setText("正在读取…");
                renderAge();
            }
        });
        toggle.setOnClickListener(v -> { if (poller.isRunning()) poller.pause(); else poller.start(); });
    }

    @Override public void show() {
        Window window = getWindow();
        if (window != null) window.setWindowAnimations(R.style.AppPageDialogAnimation);
        super.show();
        window = getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setStatusBarColor(AppUi.BG);
            window.setNavigationBarColor(AppUi.BG);
        }
        handler.post(ageRefresh);
    }

    @Override public void dismiss() {
        if (!dismissed) {
            dismissed = true;
            poller.close();
            handler.removeCallbacksAndMessages(null);
        }
        super.dismiss();
    }

    void connectionStopped(String reason) {
        if (dismissed) return;
        poller.pause();
        toggle.setEnabled(false);
        toggle.setAlpha(.45f);
        toggle.setText("已断开");
        value.setText("—");
        state.setText("已停止：" + reason);
        renderDetail(true);
    }

    private void receive(PowerDiagnosticProtocol.Sample sample) {
        latest = sample;
        latestFailed = false;
        lastSuccessAt = SystemClock.elapsedRealtime();
        lastSuccessWall = new SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(new Date());
        value.setText(sample.rawValid() ? sample.rawText() : "—");
        state.setText(sample.rawValid() ? "已更新" : "功率 raw 不可用");
        renderDetail(false);
        renderAge();
    }

    private void failed(Throwable error) {
        latestFailed = true;
        while (error.getCause() != null) error = error.getCause();
        value.setText("—");
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        state.setText("读取失败：" + message);
        renderDetail(true);
        renderAge();
    }

    private void renderAge() {
        if (timing == null || poller == null) return;
        long age = lastSuccessAt == 0 ? -1 : SystemClock.elapsedRealtime() - lastSuccessAt;
        timing.setText("上次回执 " + lastSuccessWall + (age < 0 ? "" : String.format(Locale.getDefault(), " · %.1f 秒前", age / 1000.0)));
        if (poller.isRunning() && age > 2500 && !latestFailed && latest != null) {
            value.setText("—");
            state.setText("等待更新");
            renderDetail(true);
        }
    }

    private void renderDetail(boolean historical) {
        if (latest == null) return;
        detail.setText((historical ? "上次数值\n" : "")
                + "车速字段：" + latest.divisorText() + "\n功率 / 车速比值：" + latest.normalizedText());
    }

    private LinearLayout column() { LinearLayout result = new LinearLayout(getContext()); result.setOrientation(LinearLayout.VERTICAL); return result; }
    private TextView text(String content, int size, int color) { TextView view = new TextView(getContext()); view.setText(content); view.setTextSize(size); view.setTextColor(color); return view; }
    private TextView button(String content) { return AppUi.button(getContext(), content, false); }
    private int dp(int value) { return Math.round(value * getContext().getResources().getDisplayMetrics().density); }
}
