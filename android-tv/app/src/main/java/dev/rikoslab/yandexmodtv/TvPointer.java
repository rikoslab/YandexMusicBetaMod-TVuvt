package dev.rikoslab.yandexmodtv;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.WebView;

/** A remote-controlled cursor for sign-in forms, frames and nonstandard controls. */
@android.annotation.SuppressLint("ViewConstructor") // Requires its matching WebView.
final class TvPointer extends View {
    private final float density;
    private final WebView web;
    private float x;
    private float y;
    private boolean enabled;
    private boolean suspended;

    TvPointer(Context context, WebView target) {
        super(context);
        web = target;
        density = getResources().getDisplayMetrics().density;
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(Color.rgb(254, 212, 43));
        shape.setStroke(Math.round(2 * density), Color.BLACK);
        setBackground(shape);
        setElevation(6 * density);
        setVisibility(GONE);
        setFocusable(false);
        setClickable(false);
    }

    void enable(boolean enabled) {
        this.enabled = enabled;
        setVisibility(enabled && !suspended ? VISIBLE : GONE);
        if (enabled) {
            x = web.getWidth() / 2f;
            y = web.getHeight() / 2f;
            move(0, 0, 0);
        }
    }

    // Keep both the chosen navigation mode and the cursor position across an IME resize.
    void suspend(boolean suspend) {
        suspended = suspend;
        setVisibility(enabled && !suspended ? VISIBLE : GONE);
    }

    void move(int dx, int dy, int repeat) {
        float step = density * (repeat < 3 ? 12 : repeat < 12 ? 21 : 32);
        x = Math.max(3, Math.min(web.getWidth() - 3, x + dx * step));
        y = Math.max(3, Math.min(web.getHeight() - 3, y + dy * step));
        if ((y <= 3 && dy < 0) || (y >= web.getHeight() - 3 && dy > 0)) {
            web.scrollBy(0, Math.round(step * dy * 3));
        }
        setX(x - 9 * density);
        setY(y - 9 * density);
    }

    void click() {
        if (enabled && !suspended) tap(x, y);
    }

    void tap(float px, float py) {
        // A delayed reply from the Music page can arrive after the keyboard has opened.
        if (suspended) return;
        long now = SystemClock.uptimeMillis();
        web.requestFocus();
        for (int action : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) {
            MotionEvent e = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, px, py, 0);
            e.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
            web.dispatchTouchEvent(e);
            e.recycle();
        }
    }
}
