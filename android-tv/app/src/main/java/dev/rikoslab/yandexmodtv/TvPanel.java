package dev.rikoslab.yandexmodtv;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.Uri;
import android.view.KeyEvent;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebMessage;
import android.webkit.WebMessagePort;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** A local-only document. Never attach this channel to MusicView or a sign-in page. */
@SuppressLint("ViewConstructor") // Programmatic overlay owned by TvActivity, never inflated from XML.
final class TvPanel extends WebView {
    private static final Uri ORIGIN = Uri.parse("https://panel.invalid");
    private final TvActivity host;
    private WebMessagePort channel;
    private boolean ready, released;
    private final Runnable fallback = () -> fallbackToNative();

    @SuppressLint("SetJavaScriptEnabled")
    TvPanel(TvActivity host) {
        super(host);
        this.host = host;
        // Keep the native settings visible until React has actually drawn its first frame.
        setAlpha(0f);
        setBackgroundColor(Color.rgb(11, 15, 25));
        getSettings().setAllowFileAccess(false);
        getSettings().setAllowContentAccess(false);
        getSettings().setBlockNetworkLoads(true);
        getSettings().setJavaScriptEnabled(true);
        setWebViewClient(new WebViewClient() {
            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (channel != null || released || !(ORIGIN + "/").equals(url)) return;
                WebMessagePort[] pair = createWebMessageChannel();
                channel = pair[0];
                channel.setWebMessageCallback(new WebMessagePort.WebMessageCallback() {
                    @Override
                    public void onMessage(WebMessagePort source, WebMessage event) {
                        if (source != channel || released) return;
                        String command = event.getData();
                        if (command == null || command.length() > 16) return;
                        if ("ready".equals(command)) {
                            host.refreshPanel();
                        } else if ("painted".equals(command)) {
                            ready = true;
                            removeCallbacks(fallback);
                            setAlpha(1f);
                        } else if (ready) host.panelCommand(command);
                    }
                });
                postWebMessage(new WebMessage("tv-panel", new WebMessagePort[] {pair[1]}), ORIGIN);
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                fallbackToNative();
                return true;
            }
        });
    }

    void start() throws IOException {
        try (InputStream input = getContext().getAssets().open("tv-menu.html");
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] block = new byte[8192];
            int length;
            while ((length = input.read(block)) != -1) bytes.write(block, 0, length);
            loadDataWithBaseURL(ORIGIN + "/", new String(bytes.toByteArray(), StandardCharsets.UTF_8),
                    "text/html", "UTF-8", null);
        }
        postDelayed(fallback, 20000);
    }

    private void fallbackToNative() {
        if (!released) host.panelCommand("classic");
    }

    void send(String message) {
        if (channel != null && !released) channel.postMessage(new WebMessage(message));
    }

    void back() {
        if (ready) send("BrowserBack");
        else host.panelCommand("close");
    }

    boolean key(KeyEvent event) {
        int code = event.getKeyCode();
        boolean first = event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0;
        String key;
        switch (code) {
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                if (first) back();
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_SETTINGS:
                if (first) host.panelCommand("close");
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (first) send("Select");
                return true;
            case KeyEvent.KEYCODE_DPAD_UP: key = "ArrowUp"; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: key = "ArrowDown"; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: key = "ArrowLeft"; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: key = "ArrowRight"; break;
            default: return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) send(key);
        return true;
    }

    void release() {
        released = true;
        removeCallbacks(fallback);
        if (channel != null) channel.close();
        destroy();
    }
}
