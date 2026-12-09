package com.reawork.tftpatcher;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Application-owned notice sheet. The close action stays locked for five seconds. */
final class StartupNoticeDialog extends Dialog {
    private final TextView closeButton;
    private final long unlockAt;
    private final Runnable onAcknowledged;
    private boolean acknowledged;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long seconds = StartupNotice.secondsRemaining(unlockAt, SystemClock.elapsedRealtime());
            closeButton.setEnabled(seconds == 0);
            closeButton.setText(seconds == 0 ? "我已看到，继续使用" : "请帮忙留意 · " + seconds + " 秒后可关闭");
            setCancelable(seconds == 0);
            if (seconds > 0 && isShowing()) closeButton.postDelayed(this, 100L);
        }
    };

    StartupNoticeDialog(Context context, StartupNotice notice, long unlockAt, Runnable onAcknowledged) {
        super(context);
        this.unlockAt = unlockAt;
        this.onAcknowledged = onAcknowledged;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCancelable(false);
        setCanceledOnTouchOutside(false);

        LinearLayout root = new LinearLayout(context) {
            @Override protected void onMeasure(int widthSpec, int heightSpec) {
                int limit = getResources().getDisplayMetrics().heightPixels - dp(48);
                if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED) {
                    limit = Math.min(limit, MeasureSpec.getSize(heightSpec));
                }
                super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(Math.max(1, limit), MeasureSpec.AT_MOST));
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(18));
        root.setBackground(AppUi.shape(context, AppUi.SURFACE, 0, 26));
        TextView badge = AppUi.text(context, "寻犬求助 · 请帮忙留意", 12, AppUi.ACCENT);
        badge.setTypeface(null, Typeface.BOLD);
        root.addView(badge);
        root.addView(AppUi.space(context, 12));
        TextView title = AppUi.text(context, notice.title.isEmpty() ? "洪山区寻犬启事" : notice.title, 23, AppUi.TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setLineSpacing(dp(3), 1f);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        root.addView(AppUi.space(context, 16));

        ScrollView scroll = new ScrollView(context);
        scroll.setFillViewport(false);
        LinearLayout body = AppUi.column(context);
        if (!notice.contact.isEmpty()) {
            TextView contact = AppUi.text(context, "联系：" + notice.contact, 16, AppUi.ACCENT);
            contact.setTypeface(null, Typeface.BOLD);
            contact.setTextIsSelectable(true);
            body.addView(contact, new LinearLayout.LayoutParams(-1, -2));
            body.addView(AppUi.space(context, 14));
        }
        ImageView photo = new NoticePhotoView(context);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 2;
        photo.setImageBitmap(BitmapFactory.decodeResource(context.getResources(), R.drawable.lost_dog, options));
        photo.setContentDescription("走失的黑色老年泰迪，患白内障");
        photo.setBackground(AppUi.shape(context, AppUi.SURFACE_ALT, 0, 16));
        photo.setClipToOutline(true);
        body.addView(photo, new LinearLayout.LayoutParams(-1, dp(200)));
        body.addView(AppUi.space(context, 18));
        TextView message = AppUi.text(context, highlightRewards(notice.content), 16, AppUi.TEXT);
        message.setLineSpacing(dp(6), 1f);
        message.setTextIsSelectable(true);
        body.addView(message, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(body, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1f));
        root.addView(AppUi.space(context, 18));
        closeButton = AppUi.button(context, "请帮忙留意 · 5 秒后可关闭", true);
        closeButton.setEnabled(false);
        closeButton.setOnClickListener(view -> acknowledge());
        root.addView(closeButton, new LinearLayout.LayoutParams(-1, -2));
        setOnCancelListener(dialog -> acknowledge());
        setContentView(root);
    }

    private void acknowledge() {
        if (acknowledged || StartupNotice.secondsRemaining(unlockAt, SystemClock.elapsedRealtime()) > 0) return;
        acknowledged = true;
        dismiss();
        onAcknowledged.run();
    }

    @Override public void show() {
        Window window = getWindow();
        if (window != null) window.setWindowAnimations(R.style.AppSheetAnimation);
        super.show();
        window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            window.setLayout(Math.min(getContext().getResources().getDisplayMetrics().widthPixels - dp(28), dp(520)), -2);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams params = window.getAttributes();
            params.dimAmount = .72f;
            window.setAttributes(params);
        }
        tick.run();
    }

    @Override public void dismiss() {
        closeButton.removeCallbacks(tick);
        super.dismiss();
    }

    private static CharSequence highlightRewards(String value) {
        SpannableString text = new SpannableString(value);
        Matcher matcher = Pattern.compile("(?:1[,.]?000|800)\\s*元").matcher(value);
        while (matcher.find()) {
            text.setSpan(new ForegroundColorSpan(AppUi.ACCENT), matcher.start(), matcher.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            text.setSpan(new StyleSpan(Typeface.BOLD), matcher.start(), matcher.end(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return text;
    }

    /** The dog is in the lower part of the supplied portrait; keep its face in view. */
    private static final class NoticePhotoView extends ImageView {
        NoticePhotoView(Context context) {
            super(context);
            setScaleType(ScaleType.MATRIX);
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            if (getDrawable() == null) return;
            int sourceWidth = getDrawable().getIntrinsicWidth();
            int sourceHeight = getDrawable().getIntrinsicHeight();
            if (sourceWidth <= 0 || sourceHeight <= 0) return;
            float scale = Math.max(width / (float) sourceWidth, height / (float) sourceHeight);
            Matrix matrix = new Matrix();
            matrix.setScale(scale, scale);
            matrix.postTranslate((width - sourceWidth * scale) * .5f, (height - sourceHeight * scale) * .8f);
            setImageMatrix(matrix);
        }
    }

    private int dp(float value) { return AppUi.dp(getContext(), value); }
}
