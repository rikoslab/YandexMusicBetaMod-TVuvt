package dev.rikoslab.yandexmodtv;

import android.view.KeyEvent;

/** Decide who owns a remote press without inspecting a WebView's form or its contents. */
final class WebKeyboard {
    enum Route {
        TV,
        EDITOR,
        HIDE,
        IGNORE
    }

    private boolean visible;
    private long hiddenAt = -1;

    boolean visible() {
        return visible;
    }

    boolean update(boolean shown, long now) {
        if (shown == visible) return false;
        visible = shown;
        if (!shown) hiddenAt = now;
        return true;
    }

    // Before API 30 only the part of the window above the keyboard is reported as visible.
    static boolean obscured(int height, int bottom, int inset, int stable, float density) {
        if (height <= 0 || bottom <= 0) return false;
        int covered = Math.max(height - bottom, inset) - stable;
        return covered > Math.round(64 * density);
    }

    Route route(int key, int flags, long downTime) {
        boolean back = key == KeyEvent.KEYCODE_BACK || key == KeyEvent.KEYCODE_ESCAPE;
        if (visible && back) return Route.HIDE;
        // Some IMEs send Done/Next as Enter after the keyboard has already disappeared.
        if (visible || (flags & (KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_EDITOR_ACTION)) != 0)
            return Route.EDITOR;
        // An arrow held on the keyboard can repeat after dismissal. A fresh press is safe.
        if (downTime <= hiddenAt
                && (back
                        || key == KeyEvent.KEYCODE_DPAD_LEFT
                        || key == KeyEvent.KEYCODE_DPAD_RIGHT
                        || key == KeyEvent.KEYCODE_DPAD_UP
                        || key == KeyEvent.KEYCODE_DPAD_DOWN
                        || key == KeyEvent.KEYCODE_DPAD_CENTER
                        || key == KeyEvent.KEYCODE_ENTER
                        || key == KeyEvent.KEYCODE_NUMPAD_ENTER
                        || key == KeyEvent.KEYCODE_BUTTON_A)) return Route.IGNORE;
        return Route.TV;
    }
}
