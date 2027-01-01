package dev.rikoslab.yandexmodtv;

import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.http.SslError;
import android.util.Base64;
import android.view.Gravity;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

/** The official service runs separately from the offline launcher, with no JS bridge. */
@SuppressLint("ViewConstructor") // Constructed with a live TvActivity, never inflated from XML.
final class MusicView extends FrameLayout {
    private final TvActivity host;
    private final WebView web;
    private final FrameLayout surface, viewport;
    private final AccountNavigation account = new AccountNavigation();
    private final AccountBar bar;
    private final ProgressBar progress;
    private final TextView hint;
    private final TvPointer dot;
    private final RemoteBar tools;
    private Bitmap artwork;
    private int documentId;
    private final String adapter;
    private String pending;
    private boolean pointer, typing, musicPage, loaded, failed, closed, newRoot;
    private int historyStart;
    private final Runnable timeout =
            () -> fail("Сайт не ответил. Проверьте подключение к интернету и повторите попытку.");

    @SuppressLint("SetJavaScriptEnabled")
    MusicView(TvActivity activity) {
        super(activity);
        host = activity;
        setClickable(true);
        surface = new FrameLayout(activity);
        surface.setClipToOutline(true);
        addView(surface, new LayoutParams(-1, -1, Gravity.CENTER));
        bar = new AccountBar(activity, this::returnToMusic, host::cancelAccount);
        surface.addView(bar, new LayoutParams(-1, dp(50), Gravity.TOP));
        viewport = new FrameLayout(activity);
        surface.addView(viewport, new LayoutParams(-1, -1));
        adapter = asset("music.js");
        web = new WebView(activity);
        web.setSaveEnabled(false);
        web.setBackgroundColor(Color.rgb(13, 13, 17));
        viewport.addView(web, new LayoutParams(-1, -1));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setSupportZoom(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        // User-initiated target=_blank links stay in this same WebView and cookie jar.
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);
        web.setWebViewClient(new PageClient());
        progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        viewport.addView(progress, new LayoutParams(-1, dp(4), Gravity.TOP));
        web.setWebChromeClient(
                new WebChromeClient() {
                    @Override
                    public void onProgressChanged(WebView v, int percent) {
                        progress.setProgress(percent);
                        progress.setVisibility(percent < 100 ? VISIBLE : GONE);
                    }
                });
        hint = new TextView(activity);
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(Color.rgb(222, 222, 233));
        hint.setTextSize(13);
        hint.setSingleLine();
        surface.addView(hint, new LayoutParams(-1, dp(32), Gravity.BOTTOM));
        dot = new TvPointer(activity, web);
        viewport.addView(dot, new LayoutParams(dp(18), dp(18)));
        tools = new RemoteBar(activity, this::selectTool);
        surface.addView(tools, new LayoutParams(-1, dp(86), Gravity.BOTTOM));
        layoutPanel();
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        // Size the centered panel before measuring its WebView, including the first frame.
        LayoutParams panel = (LayoutParams) surface.getLayoutParams();
        panel.width = inAccount() ? Math.round(MeasureSpec.getSize(widthMeasureSpec) * .75f) : -1;
        panel.height = inAccount() ? Math.round(MeasureSpec.getSize(heightMeasureSpec) * .90f) : -1;
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void layoutPanel() {
        boolean mini = account.isOpen();
        setBackgroundColor(mini ? 0xbd08080e : 0xff0d0d11);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(mini ? 0xff1b1b23 : 0xff0d0d11);
        panel.setCornerRadius(mini ? dp(18) : 0);
        surface.setBackground(panel);
        bar.setVisibility(mini ? VISIBLE : GONE);
        LayoutParams body = new LayoutParams(-1, -1);
        body.topMargin = mini ? dp(50) : 0;
        body.bottomMargin = dp(32);
        viewport.setLayoutParams(body);
        hint.setTextSize(mini ? 12 : 13);
    }

    boolean inAccount() {
        return account.isOpen();
    }

    String accountEntry() {
        return account.retryAction();
    }

    private void navigationStarted(String url) {
        dismissTools();
        boolean alreadyOpen = inAccount();
        account.start(url, pending);
        if (!inAccount()) return;
        if (!alreadyOpen) {
            host.accountVisibility(true);
            layoutPanel();
        }
        bar.origin(URI.create(url).getHost());
        bar.select(-1);
        web.getSettings().setTextZoom(100);
    }

    private void committedUrl(WebView v, String url) {
        // A chain of HTTP redirects can commit at a different origin from onPageStarted.
        if (closed || failed || !MusicRoutes.allowed(url) || !url.equals(v.getUrl())) return;
        if (!inAccount() && !MusicRoutes.music(url)) navigationStarted(url);
        else if (inAccount()) {
            account.start(url, pending);
            bar.origin(URI.create(url).getHost());
        }
        if (account.finish(url, v.getUrl())) {
            // Preserve the same WebView session, but never go back into a password form.
            CookieManager.getInstance().flush();
            v.clearHistory();
            newRoot = true;
            bar.select(-1);
            layoutPanel();
            host.accountVisibility(false);
            focusPage();
        } else if (inAccount() && !loaded) {
            // Let the viewer use a visible form while secondary resources are still loading.
            // Waiting for a second factor must not count toward the connection timeout.
            removeCallbacks(timeout);
            musicPage = false;
            loaded = true;
            pointer = true;
            if (bar.selected()) updateHint();
            else usePointer(true);
        }
    }

    private void returnToMusic() {
        if (!inAccount() || closed || failed) return;
        CookieManager.getInstance().flush();
        open(MusicRoutes.destination("collection", null), "collection");
        focusPage();
    }

    void toggleBar() {
        if (typing || !inAccount()) return;
        boolean show = !bar.selected();
        bar.select(show ? 0 : -1);
        dot.enable(!show && ready());
        updateHint();
        if (!show) focusPage();
    }

    void keyboardChanged(boolean visible) {
        typing = visible;
        if (visible) dismissTools();
        dot.suspend(visible);
        updateHint();
    }

    private void updateHint() {
        if (typing) hint.setText(R.string.keyboard_hint);
        else if (inAccount() && bar.selected()) hint.setText(R.string.account_tools);
        else if (!ready()) hint.setText(inAccount() ? R.string.account_loading : R.string.loading);
        else if (!musicPage) hint.setText(R.string.signin_hint);
        else hint.setText(pointer ? R.string.cursor_hint : R.string.nav_hint);
    }

    private String asset(String name) {
        try (InputStream input = host.getAssets().open(name);
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) > 0) output.write(buffer, 0, count);
            return output.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            throw new IllegalStateException("Missing packaged TV controls", e);
        }
    }

    void open(String url, String action) {
        if (!MusicRoutes.allowed(url)) return;
        if (ready() && url.equals(web.getUrl())) {
            perform(action);
            return;
        }
        pending = action;
        newRoot = true;
        failed = loaded = false;
        web.stopLoading();
        navigationStarted(url);
        web.loadUrl(url);
        beginLoad();
    }

    private void perform(String action) {
        if ("vibe".equals(action)) command("wave()");
        if ("likes".equals(action)) command("likes()");
    }

    void focusPage() {
        web.requestFocus();
    }

    boolean ready() {
        return loaded && !failed && !closed;
    }

    private void beginLoad() {
        documentId++;
        artwork = null;
        loaded = false;
        updateHint();
        dot.enable(false);
        removeCallbacks(timeout);
        postDelayed(timeout, inAccount() ? 90000 : 45000);
    }

    private void fail(String message) {
        if (closed || failed) return;
        failed = true;
        loaded = false;
        removeCallbacks(timeout);
        web.stopLoading();
        host.pageFailed(this, message);
    }

    private final class PageClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            return r.isForMainFrame() && reject(r.getUrl().toString());
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, String url) {
            return reject(url);
        }

        private boolean reject(String url) {
            if (MusicRoutes.allowed(url)) return false;
            Toast.makeText(host, "Эта ссылка ведёт за пределы Яндекс Музыки", Toast.LENGTH_SHORT)
                    .show();
            return true;
        }

        @Override
        public void onPageStarted(WebView v, String url, Bitmap favicon) {
            if (closed || failed) return;
            if (!MusicRoutes.allowed(url)) {
                fail("Этот адрес не входит в список разрешённых страниц Яндекса.");
                return;
            }
            navigationStarted(url);
            beginLoad();
            musicPage = MusicRoutes.music(url);
            applyAppearance();
        }

        @Override
        public void onPageCommitVisible(WebView v, String url) {
            committedUrl(v, url);
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            if (closed || failed || !MusicRoutes.allowed(url) || !url.equals(v.getUrl())) return;
            committedUrl(v, url);
            removeCallbacks(timeout);
            if (newRoot) {
                historyStart = v.copyBackForwardList().getCurrentIndex();
                newRoot = false;
            }
            musicPage = !inAccount() && MusicRoutes.music(url);
            loaded = true;
            if (musicPage) {
                v.evaluateJavascript(adapter, null);
                applyAppearance();
                usePointer(false);
                perform(pending);
            }
            pending = null;
            CookieManager.getInstance().flush();
        }

        @Override
        public boolean onRenderProcessGone(
                WebView v, android.webkit.RenderProcessGoneDetail detail) {
            if (!closed) {
                closed = true;
                removeCallbacks(timeout);
                viewport.removeView(v);
                v.destroy();
                host.lostRenderer(MusicView.this);
            }
            return true;
        }

        @Override
        public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
            if (req.isForMainFrame())
                fail(
                        "Не удалось открыть страницу Яндекса. Проверьте сеть, дату и время на"
                                + " телевизоре.");
        }

        @Override
        public void onReceivedSslError(WebView v, SslErrorHandler handler, SslError err) {
            handler.cancel();
            if (err.getUrl() != null && err.getUrl().equals(v.getUrl()))
                fail(
                        "Не удалось проверить защищённое соединение. Проверьте дату и время на"
                                + " телевизоре.");
        }
    }

    private String invoke(String js) {
        return "location.origin==='https://music.yandex.ru' && window.__yanTv && window.__yanTv."
                + js;
    }

    private void command(String js) {
        if (!inAccount() && ready() && musicPage && MusicRoutes.music(web.getUrl()))
            web.evaluateJavascript(invoke(js), null);
    }

    void applyAppearance() {
        JSONObject settings = host.preferences();
        int scale = Math.min(135, Math.max(80, settings.optInt("scale", 100)));
        web.getSettings().setTextZoom(musicPage && !inAccount() ? scale : 100);
        command("configure(" + settings + ")");
    }

    private void usePointer(boolean enabled) {
        pointer = enabled;
        dot.enable(pointer);
        if (musicPage && !typing) command(pointer ? "command('pointer')" : "command('arrows')");
        updateHint();
    }

    boolean dismissTools() {
        if (!tools.open()) return false;
        tools.setVisibility(GONE);
        dot.suspend(typing);
        return true;
    }

    private void selectTool(String name) {
        dismissTools();
        if (inAccount() || !ready()) return;
        if (name.equals("input")) usePointer(!pointer);
        else host.leavePage(name);
    }

    void toggleTools() {
        if (typing) return;
        if (inAccount()) {
            toggleBar();
            return;
        }
        if (!ready()) return;
        if (dismissTools()) return;
        dot.suspend(true);
        tools.show(pointer);
    }

    void move(String key, int repeat) {
        if (typing) return;
        if (tools.open()) {
            if (key.equals("up") || key.equals("down")) dismissTools();
            else tools.move(key.equals("left") ? -1 : 1);
            return;
        }
        if (inAccount() && bar.selected()) {
            if ("down".equals(key)) toggleBar();
            else if ("left".equals(key)) bar.select(0);
            else if ("right".equals(key)) bar.select(1);
            return;
        }
        if (!ready()) return;
        if (pointer)
            dot.move(
                    key.equals("left") ? -1 : key.equals("right") ? 1 : 0,
                    key.equals("up") ? -1 : key.equals("down") ? 1 : 0,
                    repeat);
        else command("command('" + key + "')");
    }

    void enter() {
        if (typing) return;
        if (tools.open()) {
            tools.activate();
            return;
        }
        if (inAccount() && bar.selected()) {
            bar.activate();
            return;
        }
        if (!ready()) return;
        if (pointer) {
            dot.click();
            return;
        }
        if (!musicPage || !MusicRoutes.music(web.getUrl())) return;
        web.evaluateJavascript(
                invoke("command('enter')"),
                result -> {
                    if (!ready()
                            || !MusicRoutes.music(web.getUrl())
                            || result == null
                            || !result.startsWith("[")) return;
                    try {
                        JSONArray point = new JSONArray(result);
                        int x = point.getInt(0), y = point.getInt(1);
                        if (x >= 0 && x <= 10000 && y >= 0 && y <= 10000)
                            dot.tap(x * web.getWidth() / 10000f, y * web.getHeight() / 10000f);
                    } catch (JSONException ignored) {
                    }
                });
    }

    void transport(String key) {
        command("command('" + key + "')");
    }

    /** Query only the known Music origin while the native menu covers it. */
    void readPlayer() {
        if (!ready() || !musicPage || inAccount() || !MusicRoutes.music(web.getUrl())) return;
        int id = documentId;
        web.evaluateJavascript(
                invoke("snapshot()"),
                result -> {
                    if (id != documentId
                            || !ready()
                            || inAccount()
                            || !MusicRoutes.music(web.getUrl())) return;
                    Playback state = Playback.EMPTY;
                    if (result != null && result.startsWith("{") && result.length() < 280000) {
                        try {
                            JSONObject p = new JSONObject(result);
                            state =
                                    new Playback(
                                            p.optString("title"),
                                            p.optString("artist"),
                                            p.optBoolean("playing"),
                                            p.optBoolean("toggle"),
                                            p.optBoolean("previous"),
                                            p.optBoolean("next"),
                                            p.optInt("position"),
                                            p.optInt("duration"));
                            if (p.has("artwork")) artwork = decodeCover(p.optString("artwork"));
                        } catch (JSONException | IllegalArgumentException ignored) {
                            artwork = null;
                        }
                    } else artwork = null;
                    host.onPlayback(this, state, artwork);
                });
    }

    private static Bitmap decodeCover(String data) {
        if (data.isEmpty() || data.length() > 262144) return null;
        byte[] bytes = Base64.decode(data, Base64.DEFAULT);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth != 384
                || bounds.outHeight != 384
                || !"image/jpeg".equals(bounds.outMimeType)) return null;
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    boolean back() {
        if (dismissTools()) return true;
        if (pointer && musicPage && ready()) {
            usePointer(false);
            return true;
        }
        if (ready()
                && web.canGoBack()
                && web.copyBackForwardList().getCurrentIndex() > historyStart) {
            web.goBack();
            return true;
        }
        if (!ready()) {
            failed = true;
            removeCallbacks(timeout);
            web.stopLoading();
        }
        return false;
    }

    void pause() {
        transport("pause");
        web.onPause();
    }

    void resume() {
        web.onResume();
    }

    void release(boolean clear) {
        if (closed) return;
        closed = true;
        removeCallbacks(timeout);
        removeAllViews();
        viewport.removeView(web);
        web.stopLoading();
        if (clear) {
            web.clearCache(true);
            web.clearHistory();
            web.clearFormData();
        }
        web.destroy();
    }
}
