package com.reawork.tftpatcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Compact slider with an app-owned track and thumb. */
final class UiSlider extends View {
    interface OnValueChangedListener { void onValueChanged(float value); }
    private final Paint paint = new Paint(3);
    private float minimum, maximum = 100, value = 50;
    private OnValueChangedListener listener;
    UiSlider(Context context) { super(context); setFocusable(true); setClickable(true); }
    void setRange(float low, float high) { minimum = low; maximum = Math.max(low + 1, high); setValue(value); }
    void setValue(float next) { value = Math.max(minimum, Math.min(maximum, next)); invalidate(); setContentDescription(Math.round(value) + ""); }
    float getValue() { return value; }
    void setOnValueChangedListener(OnValueChangedListener listener) { this.listener = listener; }
    @Override protected void onMeasure(int width, int height) { setMeasuredDimension(resolveSize(AppUi.dp(getContext(), 220), width), resolveSize(AppUi.dp(getContext(), 48), height)); }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas); float inset = AppUi.dp(getContext(), 12), middle = getHeight()/2f;
        float end = getWidth() - inset, point = inset + (end - inset)*(value - minimum)/(maximum - minimum);
        paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeWidth(AppUi.dp(getContext(), 5)); paint.setColor(AppUi.BORDER);
        canvas.drawLine(inset, middle, end, middle, paint);
        paint.setColor(isEnabled()?AppUi.ACCENT:AppUi.MUTED); canvas.drawLine(inset, middle, point, middle, paint);
        canvas.drawCircle(point, middle, AppUi.dp(getContext(), 9), paint);
        paint.setColor(AppUi.INK); canvas.drawCircle(point, middle, AppUi.dp(getContext(), 3), paint);
    }
    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
            float inset = AppUi.dp(getContext(), 12);
            setValue(minimum + Math.max(0, Math.min(1, (event.getX() - inset)/Math.max(1, getWidth() - 2*inset)))*(maximum - minimum));
            if (listener != null) listener.onValueChanged(value);
            if (action == MotionEvent.ACTION_UP) { getParent().requestDisallowInterceptTouchEvent(false); performClick(); }
            return true;
        }
        if (action == MotionEvent.ACTION_CANCEL) getParent().requestDisallowInterceptTouchEvent(false);
        return true;
    }
    @Override public boolean performClick() { super.performClick(); return true; }
}
