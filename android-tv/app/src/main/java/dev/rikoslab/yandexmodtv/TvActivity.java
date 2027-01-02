package dev.rikoslab.yandexmodtv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

public final class TvActivity extends Activity implements TvMenu.Listener {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final WebKeyboard keyboard = new WebKeyboard();
    private final Rect visibleFrame = new Rect();
    private MenuView menu;
    private TvPanel panel;
    private TvMenu model;
    private String lastPage, lastQuery;
    private FrameLayout container;
    private MusicView music;
    private TextView opening;
    private final Runnable createWebView =
            () -> {
                if (opening == null || isFinishing() || isDestroyed()) return;
                removeLoadingScreen();
                try {
                    music = new MusicView(this);
                    container.addView(music, 0);
                } catch (RuntimeException unavailable) {
                    model.failure(
                            "Не удалось запустить Android System WebView. Проверьте, что этот"
                                    + " компонент установлен и включён.",
                            MusicRoutes.accountAction(lastPage));
                    return;
                }
                showMusic();
                music.open(MusicRoutes.destination(lastPage, lastQuery), lastPage);
            };
    private SharedPreferences prefs;
    private boolean inMusic, held, pressing;
    private boolean resumed;
    private final Runnable readPlayer =
            () -> {
                if (resumed && !inMusic && music != null && model.resumable) music.readPlayer();
            };

    void onPlayback(MusicView view, Playback state, Bitmap cover) {
        if (view != music || !resumed || inMusic || isDestroyed() || !model.resumable) return;
        menu.album(cover);
        model.updatePlayer(state);
        main.removeCallbacks(readPlayer);
        main.postDelayed(readPlayer, model.page == TvMenu.Page.PLAYER ? 1000 : 3000);
    }

    private void refreshPlayback(long delay) {
        main.removeCallbacks(readPlayer);
        if (resumed && !inMusic && model.resumable) main.postDelayed(readPlayer, delay);
    }

    private final Runnable longOk =
            () -> {
                if (inMusic && pressing && !keyboard.visible()) {
                    held = true;
                    music.toggleTools();
                }
            };

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        prefs = getSharedPreferences("tv", MODE_PRIVATE);
        container = new FrameLayout(this);
        container.setBackgroundColor(Color.rgb(13, 13, 17));
        setContentView(container);
        if (Build.VERSION.SDK_INT >= 30) {
            container.setOnApplyWindowInsetsListener(
                    (view, insets) -> {
                        keyboardChanged(insets.isVisible(WindowInsets.Type.ime()));
                        return view.onApplyWindowInsets(insets);
                    });
        } else {
            container.getViewTreeObserver().addOnGlobalLayoutListener(this::checkKeyboard);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, this::back);
        }
        model = new TvMenu(this);
        restoreSettings();
        menu = new MenuView(this, model);
        container.addView(menu);
        fullscreen();
    }

    @SuppressWarnings("deprecation")
    private void fullscreen() {
        getWindow()
                .getDecorView()
                .setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            fullscreen();
            checkKeyboard();
        } else cancelPress();
    }

    @SuppressWarnings("deprecation")
    private void checkKeyboard() {
        if (!inMusic) return;
        WindowInsets insets = container.getRootWindowInsets();
        if (insets == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            keyboardChanged(insets.isVisible(WindowInsets.Type.ime()));
        } else {
            View root = container.getRootView();
            root.getWindowVisibleDisplayFrame(visibleFrame);
            keyboardChanged(
                    WebKeyboard.obscured(
                            root.getHeight(),
                            visibleFrame.bottom,
                            insets.getSystemWindowInsetBottom(),
                            insets.getStableInsetBottom(),
                            getResources().getDisplayMetrics().density));
        }
    }

    private void keyboardChanged(boolean visible) {
        if (!inMusic || !keyboard.update(visible, SystemClock.uptimeMillis())) return;
        cancelPress();
        music.keyboardChanged(visible);
    }

    private void restoreSettings() {
        model.accent = Math.min(5, Math.max(0, prefs.getInt("accent", 0)));
        model.scale = Math.min(135, Math.max(80, prefs.getInt("scale", 100)));
        model.font = Math.min(2, Math.max(0, prefs.getInt("font", 0)));
        model.motion = prefs.getBoolean("motion", true);
        model.paint = prefs.getBoolean("paint", true);
        for (int i = 2; i < model.shown.length; i++)
            model.shown[i] = prefs.getBoolean(TvMenu.SECTIONS[i], true);
        model.screen(TvMenu.Page.HOME, "vibe");
    }

    JSONObject preferences() {
        JSONObject p = new JSONObject();
        try {
            p.put("accent", model.accent).put("font", model.font).put("scale", model.scale);
            p.put("motion", model.motion).put("paint", model.paint);
            for (int i = 2; i < model.shown.length; i++) p.put(TvMenu.SECTIONS[i], model.shown[i]);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return p;
    }

    @Override
    public void changed(boolean rebuild) {
        if (menu != null) menu.changed(rebuild);
        if (panel != null) refreshPanel();
    }

    @Override
    public void openPanel() {
        if (panel != null || inMusic || isDestroyed()) return;
        try {
            panel = new TvPanel(this);
            container.addView(panel);
            menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            panel.requestFocus();
            panel.start();
        } catch (java.io.IOException | RuntimeException unavailable) {
            // The underlying native screen stays usable on TVs without a WebView provider.
            closePanel();
        }
    }

    private void closePanel() {
        if (panel == null) return;
        TvPanel old = panel;
        panel = null;
        container.removeView(old);
        old.release();
        menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        menu.requestFocus();
        cancelPress();
    }

    void refreshPanel() {
        if (panel == null) return;
        Playback play = model.playback;
        try {
            JSONObject controls = new JSONObject().put("title", play.title).put("artist", play.artist)
                    .put("playing", play.playing).put("toggle", play.canToggle)
                    .put("next", play.next).put("previous", play.previous);
            panel.send(preferences().put("version", BuildConfig.VERSION_NAME)
                    .put("player", controls).toString());
        } catch (JSONException invalid) {
            closePanel();
        }
    }

    void panelCommand(String command) {
        if (panel == null || model.page != TvMenu.Page.SETTINGS) return;
        switch (command) {
            case "classic":
                closePanel();
                break;
            case "close":
                closePanel();
                model.key("back");
                break;
            case "toggle": case "previous": case "next":
                action(command, "");
                break;
            case "player": case "search": case "account": case "logout":
                closePanel();
                model.activate(command);
                break;
            case "vibe": case "collection": case "chart": case "likes":
                closePanel();
                model.key("back");
                action(command, "");
                break;
            default:
                model.panelSetting(command);
        }
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void action(String action, String value) {
        switch (action) {
            case "preferences":
                SharedPreferences.Editor editor =
                        prefs.edit()
                                .putInt("accent", model.accent)
                                .putInt("scale", model.scale)
                                .putInt("font", model.font)
                                .putBoolean("paint", model.paint)
                                .putBoolean("motion", model.motion);
                for (int i = 2; i < model.shown.length; i++)
                    editor.putBoolean(TvMenu.SECTIONS[i], model.shown[i]);
                editor.apply();
                if (music != null) music.applyAppearance();
                break;
            case "browser":
                if (lastPage != null) {
                    // Rebuild the public route. Do not forward a WebView redirect, session or
                    // cookies.
                    String url = MusicRoutes.browserDestination(lastPage, lastQuery);
                    if (url == null) break;
                    try {
                        startActivity(
                                new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        .addCategory(Intent.CATEGORY_BROWSABLE));
                    } catch (ActivityNotFoundException | SecurityException e) {
                        message("Не найдено приложение для открытия ссылки");
                    }
                }
                break;
            case "notice":
                message(value);
                break;
            case "exit":
                finish();
                break;
            case "toggle":
            case "next":
            case "previous":
                if (music != null && music.ready()) {
                    music.transport(action);
                    refreshPlayback(250);
                }
                break;
            case "resume":
                if (music != null) showMusic();
                break;
            case "retry":
                if (lastPage != null) open(lastPage, lastQuery);
                break;
            case "forget":
                try {
                    clearAccount();
                } catch (RuntimeException e) {
                    message(
                            "WebView недоступен. Очистите данные приложения в настройках Android"
                                    + " TV.");
                }
                break;
            default:
                open(action, value);
                break;
        }
    }

    private void clearAccount() {
        if (music != null) {
            container.removeView(music);
            music.release(true);
            music = null;
        } else {
            // A previous session may have left HTTP cache on disk.
            WebView temp = new WebView(this);
            temp.clearCache(true);
            temp.destroy();
        }
        main.removeCallbacks(readPlayer);
        menu.album(null);
        model.query = "";
        model.returned(false);
        lastPage = lastQuery = null;
        WebStorage.getInstance().deleteAllData();
        CookieManager.getInstance()
                .removeAllCookies(
                        done -> {
                            CookieManager.getInstance().flush();
                            if (!isDestroyed()) message("Данные сайта удалены");
                        });
    }

    private void open(String target, String query) {
        String url = MusicRoutes.destination(target, query);
        if (url == null) return;
        lastPage = target;
        lastQuery = query;
        if (music != null) {
            showMusic();
            music.open(url, target);
            return;
        }
        // Finish dispatching OK before the system initializes its WebView provider.
        // On cold starts its constructor can occupy the main thread for several seconds.
        if (opening != null) return;
        opening = new TextView(this);
        opening.setGravity(Gravity.CENTER);
        opening.setText(
                MusicRoutes.accountAction(target) ? R.string.account_loading : R.string.loading);
        opening.setTextSize(20);
        opening.setTextColor(Color.WHITE);
        opening.setBackgroundColor(Color.rgb(13, 13, 17));
        container.addView(opening);
        opening.postOnAnimation(
                () -> {
                    if (opening != null) main.postDelayed(createWebView, 100);
                });
    }

    private void removeLoadingScreen() {
        main.removeCallbacks(createWebView);
        if (opening != null) {
            container.removeView(opening);
            opening = null;
        }
    }

    void accountVisibility(boolean visible) {
        if (!inMusic) return;
        cancelPress();
        if (visible) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            menu.setVisibility(View.VISIBLE);
            music.bringToFront();
        } else {
            if (MusicRoutes.accountAction(lastPage)) {
                lastPage = "collection";
                lastQuery = null;
            }
            menu.setVisibility(View.GONE);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            hideKeyboard();
        }
    }

    void cancelAccount() {
        if (music == null || !music.inAccount()) return;
        MusicView view = music;
        music = null;
        container.removeView(view);
        view.release(false);
        lastPage = lastQuery = null;
        showMenu(null);
    }

    private void rememberAccountEntry(MusicView view) {
        if (view.inAccount()) {
            lastPage = view.accountEntry();
            lastQuery = null;
        }
    }

    void pageFailed(MusicView view, String reason) {
        if (isDestroyed() || view != music) return;
        rememberAccountEntry(view);
        // A retry gets a fresh WebView. Keep the app's CookieManager session.
        container.removeView(view);
        music = null;
        main.post(() -> view.release(false));
        showMenu(reason);
    }

    void lostRenderer(MusicView view) {
        if (isDestroyed() || view != music) return;
        rememberAccountEntry(view);
        container.removeView(view);
        music = null;
        showMenu(
                "Веб-движок остановился. Повторите попытку или обновите Android System WebView на"
                        + " телевизоре.");
    }

    private void showMusic() {
        main.removeCallbacks(readPlayer);
        inMusic = true;
        if (music.inAccount()) accountVisibility(true);
        else menu.setVisibility(View.GONE);
        music.focusPage();
        checkKeyboard();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void hideKeyboard() {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        manager.hideSoftInputFromWindow(container.getWindowToken(), 0);
    }

    void leavePage(String name) {
        showMenu(null);
        model.activate(name);
    }

    private void showMenu(String failure) {
        closePanel();
        cancelPress();
        if (keyboard.update(false, SystemClock.uptimeMillis()) && music != null)
            music.keyboardChanged(false);
        inMusic = false;
        getWindow()
                .clearFlags(
                        WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                                | WindowManager.LayoutParams.FLAG_SECURE);
        hideKeyboard();
        menu.bringToFront();
        menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        menu.setVisibility(View.VISIBLE);
        if (music != null) music.dismissTools();
        if (failure != null || music == null || !music.ready()) menu.album(null);
        if (failure == null) model.returned(music != null && music.ready());
        else model.failure(failure, MusicRoutes.accountAction(lastPage));
        refreshPlayback(0);
    }

    private void back() {
        if (panel != null) {
            panel.back();
            return;
        }
        if (opening != null) {
            removeLoadingScreen();
            return;
        }
        if (inMusic) {
            if (keyboard.visible()) hideKeyboard();
            else if (music.inAccount()) cancelAccount();
            else if (!music.back()) showMenu(null);
        } else model.key("back");
    }

    @Override
    public void onBackPressed() {
        back();
    }

    private void cancelPress() {
        main.removeCallbacks(longOk);
        pressing = held = false;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (panel != null) {
            if (panel.key(event)) return true;
            if (event.getKeyCode() == KeyEvent.KEYCODE_SEARCH) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) panelCommand("search");
                return true;
            }
            // Media buttons still use the live player's existing transport.
            switch (event.getKeyCode()) {
                case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                case KeyEvent.KEYCODE_MEDIA_PLAY:
                case KeyEvent.KEYCODE_MEDIA_PAUSE:
                case KeyEvent.KEYCODE_MEDIA_NEXT:
                case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    if (music == null || !music.ready()) return true;
                    break;
                default:
                    return super.dispatchKeyEvent(event);
            }
        }
        int code = event.getKeyCode();
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        boolean first = down && event.getRepeatCount() == 0;
        if (opening != null) {
            if (first
                    && (code == KeyEvent.KEYCODE_BACK
                            || code == KeyEvent.KEYCODE_ESCAPE
                            || code == KeyEvent.KEYCODE_MENU)) removeLoadingScreen();
            return true;
        }
        if (inMusic) {
            // The IME gets first refusal. Leave unconsumed keys to the focused editor, not
            // the pointer, account toolbar, or spatial navigation on the page.
            switch (keyboard.route(code, event.getFlags(), event.getDownTime())) {
                case HIDE:
                    if (first) hideKeyboard();
                    return true;
                case EDITOR:
                    return super.dispatchKeyEvent(event);
                case IGNORE:
                    return true;
                case TV:
                    break;
            }
        }
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) {
            if (first) back();
            return true;
        }
        if (code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_SETTINGS) {
            if (first) {
                if (inMusic && (music.ready() || music.inAccount())) music.toggleTools();
                else if (inMusic) back();
                else model.key("menu");
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_SEARCH) {
            if (inMusic && music.inAccount()) return true;
            if (first) {
                if (inMusic) showMenu(null);
                model.key("search");
            }
            return true;
        }
        String key;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                key = "left";
                break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                key = "right";
                break;
            case KeyEvent.KEYCODE_DPAD_UP:
                key = "up";
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                key = "down";
                break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                key = "enter";
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                key = "toggle";
                break;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                key = "play";
                break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                key = "pause";
                break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                key = "next";
                break;
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                key = "previous";
                break;
            default:
                if (!inMusic && model.page == TvMenu.Page.SEARCH && down) {
                    if (code == KeyEvent.KEYCODE_DEL) {
                        model.key("delete");
                        return true;
                    }
                    int ch = event.getUnicodeChar();
                    if (ch >= 32 && Character.isValidCodePoint(ch)) {
                        model.input(new String(Character.toChars(ch)));
                        return true;
                    }
                }
                return super.dispatchKeyEvent(event);
        }
        if (key.equals("play")
                || key.equals("toggle")
                || key.equals("pause")
                || key.equals("next")
                || key.equals("previous")) {
            if (inMusic && music.inAccount()) return true;
            if (first) {
                if (music != null && music.ready()) {
                    music.transport(key);
                    refreshPlayback(250);
                } else if (key.equals("play") || key.equals("toggle")) open("vibe", null);
            }
            return true;
        }
        if (!inMusic) {
            if (key.equals("enter")) {
                if (first) pressing = true;
                else if (!down) {
                    boolean activate = pressing && !event.isCanceled();
                    cancelPress();
                    if (activate) model.key(key);
                }
            } else if (down) model.key(key);
            return true;
        }
        if (key.equals("enter")) {
            if (first) {
                pressing = true;
                held = false;
                main.postDelayed(longOk, 600);
            } else if (!down) {
                if (pressing && !held && !event.isCanceled()) music.enter();
                cancelPress();
            }
        } else if (down) music.move(key, event.getRepeatCount());
        return true;
    }

    @Override
    protected void onPause() {
        resumed = false;
        main.removeCallbacks(readPlayer);
        cancelPress();
        removeLoadingScreen();
        if (music != null) {
            music.pause();
            CookieManager.getInstance().flush();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (music != null) music.resume();
        refreshPlayback(0);
    }

    @Override
    protected void onDestroy() {
        closePanel();
        main.removeCallbacksAndMessages(null);
        container.removeAllViews();
        if (music != null) music.release(false);
        menu = null;
        super.onDestroy();
    }
}
