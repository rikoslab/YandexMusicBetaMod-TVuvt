package dev.rikoslab.yandexmodtv;

import static dev.rikoslab.yandexmodtv.TvMenu.Page;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextClock;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/** Native TV launcher. All controls share a 1280x720 design grid with overscan margins. */
@SuppressLint("ViewConstructor")
final class MenuView extends FrameLayout {
    private static final int WHITE = 0xfffafafc,
            INK = 0xff111115,
            SOFT = 0xffb9b9c7,
            PANEL = 0xff24242d,
            BG = 0xff0d0d11;
    private final TvMenu model;
    private final Typeface manrope;
    private final Bitmap[] icons = new Bitmap[18];
    private final Bitmap wave;
    private final Bitmap[] tiles = new Bitmap[6];
    private Bitmap currentArt;
    private ImageView albumArt, toggle;
    private TextView track, artist, status, position, duration, now;
    private View rail, elapsed;
    private final Map<String, View> controls = new LinkedHashMap<>();
    private Typeface face;
    private float scale;
    private int padX, padY, accent;
    private View ring;
    private TextView input;
    private ImageView cover;

    MenuView(Context context, TvMenu model) {
        super(context);
        this.model = model;
        setBackgroundColor(BG);
        setClipChildren(false);
        manrope = Typeface.createFromAsset(getResources().getAssets(), "Manrope-Bold.ttf");
        Bitmap atlas = BitmapFactory.decodeResource(getResources(), R.drawable.atlas);
        for (int i = 0; i < icons.length; i++)
            icons[i] = Bitmap.createBitmap(atlas, (i % 4) * 192, (i / 4) * 192, 192, 192);
        Bitmap covers = BitmapFactory.decodeResource(getResources(), R.drawable.covers);
        int side = covers.getWidth() / 3;
        for (int i = 0; i < tiles.length; i++)
            tiles[i] =
                    Bitmap.createBitmap(
                            covers, i % 3 * side + 2, i / 3 * side + 2, side - 4, side - 4);
        wave = BitmapFactory.decodeResource(getResources(), R.drawable.wave);
    }

    private int u(float n) {
        return Math.round(n * scale);
    }

    private <T extends View> T place(T v, float x, float y, float width, float height) {
        LayoutParams lp = new LayoutParams(u(width), u(height));
        lp.leftMargin = padX + u(x);
        lp.topMargin = padY + u(y);
        addView(v, lp);
        return v;
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(u(radius));
        return d;
    }

    private View block(int x, int y, int w, int h, int color, int radius) {
        View v = place(new View(getContext()), x, y, w, h);
        v.setBackground(shape(color, radius));
        return v;
    }

    private TextView text(String title, int x, int y, int w, int h, float size, int color) {
        TextView v = place(new TextView(getContext()), x, y, w, h);
        v.setSingleLine(true);
        v.setIncludeFontPadding(false);
        v.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setTextColor(color);
        v.setTypeface(face);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, u(size));
        v.setText(title);
        return v;
    }

    private void image(int i, int x, int y, int size, int tint) {
        ImageView view = place(new ImageView(getContext()), x, y, size, size);
        view.setImageBitmap(icons[i]);
        if (tint != 0) view.setColorFilter(tint);
    }

    private void control(View v, String id, String label, int radius) {
        controls.put(id, v);
        v.setTag(radius);
        v.setFocusable(true);
        v.setContentDescription(label);
        if (Build.VERSION.SDK_INT >= 26) v.setDefaultFocusHighlightEnabled(false);
        v.setOnClickListener(pressed -> model.activate(id));
    }

    private TextView button(
            String id,
            String label,
            int x,
            int y,
            int w,
            int h,
            int fill,
            int color,
            int radius,
            int size,
            int icon) {
        TextView v = text(label, x, y, w, h, size, color);
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(fill, radius));
        control(v, id, label, radius);
        if (icon >= 0) {
            int s = u(size + 4);
            Drawable d = new BitmapDrawable(getResources(), icons[icon]).mutate();
            d.setBounds(0, 0, s, s);
            d.setTint(color);
            v.setCompoundDrawables(d, null, null, null);
            v.setCompoundDrawablePadding(u(9));
            int side =
                    Math.max(
                            0,
                            Math.round((u(w) - s - u(9) - v.getPaint().measureText(label)) / 2f));
            v.setPadding(side, 0, Math.max(0, side - u(4)), 0);
        }
        return v;
    }

    private int primaryInk() {
        return model.accent == 3 || model.accent == 4 ? Color.WHITE : INK;
    }

    private void header() {
        ImageView brand = place(new ImageView(getContext()), 63, 35, 50, 50);
        brand.setImageResource(R.drawable.yaicon);
        brand.setBackground(shape(Color.BLACK, 25));
        brand.setClipToOutline(true);
        TextView wordmark = text("YandexMod", 120, 33, 170, 54, 26, WHITE);
        wordmark.setTypeface(manrope);
        wordmark.setLetterSpacing(-.045f);
        TextView tv = text("TV", 264, 34, 40, 52, 18, accent);
        tv.setTypeface(manrope);
        String[] labels = {"Главная", "Поиск", "Коллекция", "Плеер"};
        int[] x = {317, 478, 618, 804}, width = {152, 131, 177, 136};
        int[] symbols = {1, 2, 3, 11};
        for (int i = 0; i < labels.length; i++) {
            boolean selected =
                    (i == 0 && model.page == Page.HOME)
                            || (i == 1 && model.page == Page.SEARCH)
                            || (i == 3 && model.page == Page.PLAYER);
            TextView v =
                    button(
                            TvMenu.NAV[i],
                            labels[i],
                            x[i],
                            35,
                            width[i],
                            50,
                            selected ? 0xff29292f : Color.TRANSPARENT,
                            selected ? WHITE : SOFT,
                            25,
                            19,
                            symbols[i]);
            if (selected || (i == 3 && model.playback.playing))
                v.getCompoundDrawables()[0].setTint(accent);
        }
        for (int i = 0; i < 2; i++) {
            View c = block(993 + i * 61, 37, 46, 46, PANEL, 23);
            control(c, TvMenu.NAV[4 + i], i == 0 ? "Настройки" : "Яндекс ID", 23);
            image(
                    4 + i,
                    1004 + i * 61,
                    48,
                    24,
                    model.page == (i == 0 ? Page.SETTINGS : Page.ACCOUNT) ? accent : WHITE);
        }
        TextClock clock = place(new TextClock(getContext()), 1119, 34, 97, 52);
        clock.setTextColor(WHITE);
        clock.setTypeface(face);
        clock.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        clock.setFormat12Hour("HH:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, u(23));
    }

    private void gradient(
            int x, int y, int w, int h, GradientDrawable.Orientation direction, int... colors) {
        View v = place(new View(getContext()), x, y, w, h);
        v.setBackground(new GradientDrawable(direction, colors));
    }

    private void hero() {
        cover = place(new ImageView(getContext()), 0, 0, 1280, 427);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setImageBitmap(wave);
        gradient(
                0,
                0,
                1280,
                427,
                GradientDrawable.Orientation.LEFT_RIGHT,
                BG,
                0xdd0d0d11,
                0x360d0d11,
                0x000d0d11);
        gradient(
                0,
                0,
                1280,
                154,
                GradientDrawable.Orientation.TOP_BOTTOM,
                BG,
                0xce0d0d11,
                0x000d0d11);
        gradient(
                0,
                285,
                1280,
                149,
                GradientDrawable.Orientation.BOTTOM_TOP,
                BG,
                0xbf0d0d11,
                0x000d0d11);
    }

    private void home() {
        text("Моя волна", 61, 124, 635, 94, 74, WHITE).setLetterSpacing(-.055f);
        text("Музыка по вашему вкусу", 66, 213, 600, 46, 24, 0xffdedce6)
                .setTypeface(Typeface.DEFAULT);
        button("vibe", "Слушать", 70, 284, 202, 59, accent, primaryInk(), 30, 22, 6);
        text("Быстрый доступ", 64, 367, 560, 55, 27, WHITE).setLetterSpacing(-.03f);
        int n = 0;
        for (boolean show : model.shown) if (show) n++;
        int index = 0;
        int[] tones = {0xff500b25, 0xff692209, 0xff0d235a, 0xff04443f, 0xff361057};
        for (int i = 0; i < model.shown.length; i++) {
            if (!model.shown[i]) continue;
            int x = 64 + Math.round(1170f * index / n),
                    w = Math.round(1170f * (index + 1) / n) + 64 - x - 18;
            index++;
            int y = 433, h = 201;
            FrameLayout tile = place(new FrameLayout(getContext()), x, y, w, h);
            tile.setBackground(shape(tones[i], 20));
            tile.setClipToOutline(true);
            control(tile, TvMenu.SECTIONS[i], TvMenu.TITLES[i], 20);
            ImageView art = new ImageView(getContext());
            art.setScaleType(ImageView.ScaleType.CENTER_CROP);
            art.setImageBitmap(tiles[i]);
            // Keep objects square when optional sections are hidden.
            tile.addView(art, new LayoutParams(u(Math.min(w, 222)), u(h), Gravity.END));
            if (w > 222) {
                View fade = new View(getContext());
                fade.setBackground(
                        new GradientDrawable(
                                GradientDrawable.Orientation.LEFT_RIGHT,
                                new int[] {tones[i], tones[i] & 0x00ffffff}));
                LayoutParams params = new LayoutParams(u(222) - u(89), -1, Gravity.END);
                params.rightMargin = u(89);
                tile.addView(fade, params);
            }
            // Shade the whole tile after blending the artwork into the background.
            View shadow = new View(getContext());
            shadow.setBackground(
                    new GradientDrawable(
                            GradientDrawable.Orientation.BOTTOM_TOP,
                            new int[] {0xe609070e, 0x9909070e, 0x0009070e}));
            tile.addView(shadow, new LayoutParams(-1, u(92), Gravity.BOTTOM));
            TextView title = text(TvMenu.TITLES[i], x + 17, 579, w - 24, 44, 22, WHITE);
            title.setLetterSpacing(-.025f);
            title.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
    }

    private void sheetBackground() {
        FrameLayout clip = place(new FrameLayout(getContext()), 64, 111, 1152, 522);
        clip.setBackground(shape(0xff251d36, 27));
        clip.setClipToOutline(true);
        ImageView bg = new ImageView(getContext());
        bg.setImageBitmap(wave);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        clip.addView(bg, new LayoutParams(-1, -1));
        View shade = new View(getContext());
        shade.setBackground(
                new GradientDrawable(
                        GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[] {0xff181521, 0xf2201927, 0x55131020}));
        clip.addView(shade, new LayoutParams(-1, -1));
    }

    private ImageView transport(
            String id, String label, int icon, int x, int size, boolean enabled) {
        boolean center = id.equals("toggle");
        ImageView v = place(new ImageView(getContext()), x, 504 - size / 2, size, size);
        v.setBackground(shape(center ? accent : PANEL, size / 2));
        v.setImageResource(icon);
        v.setColorFilter(center ? primaryInk() : WHITE);
        int padding = u(size * .27f);
        v.setPadding(padding, padding, padding, padding);
        if (enabled) control(v, id, label, size / 2);
        else v.setAlpha(.36f);
        return v;
    }

    private void player() {
        Playback state = model.playback;
        ImageView record = place(new ImageView(getContext()), 85, 167, 418, 418);
        record.setBackground(shape(PANEL, 26));
        record.setClipToOutline(true);
        record.setScaleType(ImageView.ScaleType.CENTER_CROP);
        record.setImageBitmap(tiles[5]);
        albumArt = record;
        image(0, 577, 202, 29, accent);
        status = text("", 620, 193, 555, 46, 20, accent);
        track = text("", 572, 244, 640, 74, 47, WHITE);
        track.setLetterSpacing(-.04f);
        artist = text("", 576, 317, 640, 47, 25, SOFT);
        artist.setTypeface(Typeface.DEFAULT);
        if (!state.available()) {
            button("vibe", "Моя волна", 578, 418, 220, 62, accent, primaryInk(), 31, 22, 6);
            button("find", "Найти музыку", 821, 418, 245, 62, PANEL, WHITE, 31, 21, 2);
            return;
        }
        rail = block(578, 396, 602, 6, 0xff383842, 3);
        elapsed = block(578, 396, 602, 6, accent, 3);
        elapsed.setPivotX(0);
        position = text("", 579, 405, 200, 40, 17, SOFT);
        duration = text("", 980, 405, 200, 40, 17, SOFT);
        duration.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        transport("previous", "Предыдущий трек", R.drawable.previous, 735, 68, state.previous);
        toggle = transport("toggle", "Воспроизведение", R.drawable.play, 836, 86, state.canToggle);
        transport("next", "Следующий трек", R.drawable.next, 955, 68, state.next);
    }

    void album(Bitmap art) {
        currentArt = art;
    }

    private void updatePlayback() {
        Playback state = model.playback;
        if (now != null) {
            now.setText(
                    !state.available()
                            ? ""
                            : state.heading()
                                    + (state.artist.isEmpty() ? "" : "  ·  " + state.artist));
        }
        if (track == null) return;
        albumArt.setImageBitmap(currentArt != null && state.available() ? currentArt : tiles[5]);
        status.setText(!state.available() ? "Плеер" : state.playing ? "Сейчас играет" : "На паузе");
        track.setText(state.heading());
        artist.setText(state.available() ? state.artist : "Запустите «Мою волну» или найдите трек");
        if (toggle == null) return;
        toggle.setContentDescription(state.playing ? "Пауза" : "Продолжить");
        toggle.setImageResource(state.playing ? R.drawable.pause : R.drawable.play);
        boolean clock = state.duration > 0;
        rail.setVisibility(clock ? VISIBLE : INVISIBLE);
        elapsed.setVisibility(clock ? VISIBLE : INVISIBLE);
        elapsed.setScaleX(clock ? (float) state.position / state.duration : 0);
        position.setText(clock ? Playback.time(state.position) : "");
        duration.setText(clock ? Playback.time(state.duration) : "");
    }

    private void heading(String title) {
        text(title, 64, 110, 900, 61, 41, WHITE).setLetterSpacing(-.025f);
    }

    private void search() {
        heading("Поиск");
        block(64, 186, 1152, 73, 0xff1f1f27, 17);
        image(2, 87, 207, 31, accent);
        input = text("", 136, 186, 1047, 73, 28, WHITE);
        input.setEllipsize(TextUtils.TruncateAt.START);
        String layout = TvMenu.KEYBOARDS[model.keyboard];
        for (int i = 0; i < 44; i++) {
            int x = 64 + 106 * (i % 11), y = 282 + 70 * (i / 11);
            button(
                    "key" + i,
                    layout.substring(i, i + 1),
                    x,
                    y,
                    92,
                    55,
                    i < 11 ? 0xff1b1b23 : PANEL,
                    i < 11 ? SOFT : WHITE,
                    13,
                    24,
                    -1);
        }
        String[] labels = {
            model.keyboard == 0 ? "ABC" : "АБВ", "Пробел", "Стереть", "Очистить", "Найти"
        };
        int[] xs = {64, 226, 549, 780, 987, 1231};
        for (int i = 0; i < labels.length; i++)
            button(
                    TvMenu.TOOLS[i],
                    labels[i],
                    xs[i],
                    572,
                    xs[i + 1] - xs[i] - 15,
                    58,
                    i == 4 ? accent : PANEL,
                    i == 4 ? primaryInk() : WHITE,
                    14,
                    20,
                    i == 2 ? 7 : i == 4 ? 2 : -1);
    }

    private void option(String key, String label, String state, int col, int line) {
        int x = 64 + col * 596, y = 248 + line * 79;
        View area = block(x, y, 556, 64, PANEL, 14);
        control(area, key, label + " " + state, 14);
        text(label, x + 22, y, 335, 64, 20, WHITE);
        text(state, x + 333, y, 200, 64, 18, accent)
                .setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    }

    private void prefs() {
        heading("Настройки");
        text("Интерфейс и тема", 64, 180, 525, 50, 22, SOFT);
        text("Разделы на главной", 660, 180, 525, 50, 22, SOFT);
        for (int i = 0; i < 6; i++) {
            int x = 70 + i * 97;
            control(
                    block(x, 251, 57, 57, TvMenu.PALETTE[i], 30),
                    "color" + i,
                    TvMenu.COLOR_NAMES[i],
                    30);
            if (model.accent == i) image(10, x + 11, 262, 35, primaryInk());
        }
        option("font", "Шрифт", TvMenu.FONTS[model.font], 0, 1);
        option("scale", "Размер текста на сайте", model.scale + " %", 0, 2);
        option("paint", "Цвет плеера", model.paint ? "Цвет темы" : "С обложки", 0, 3);
        option("motion", "Анимация волны", model.motion ? "Вкл" : "Выкл", 0, 4);
        for (int i = 2; i < 5; i++)
            option("show" + i, TvMenu.TITLES[i], model.shown[i] ? "Видно" : "Скрыто", 1, i - 2);
        button("reset", "Сбросить оформление", 660, 485, 556, 64, PANEL, WHITE, 14, 20, 8);
        button(
                "logout",
                "Очистить вход и данные сайта",
                660,
                564,
                556,
                64,
                PANEL,
                WHITE,
                14,
                20,
                17);
    }

    private void sheet() {
        sheetBackground();
        boolean account = model.page == Page.ACCOUNT, confirm = model.page == Page.CONFIRM;
        String title =
                account
                        ? "Яндекс ID"
                        : confirm
                                ? "Очистить данные сайта?"
                                : model.accountError
                                        ? "Не удалось открыть Яндекс ID"
                                        : "Не удалось открыть Музыку";
        String info =
                account
                        ? "Войдите в свой аккаунт или создайте новый. Страница Яндекса откроется"
                                + " прямо здесь. После входа вы вернётесь в Музыку."
                        : confirm
                                ? "На этом телевизоре потребуется заново войти в Яндекс Музыку."
                                        + " Оформление YandexMod TV сохранится."
                                : model.error;
        text(title, 128, 207, 990, 74, 41, WHITE);
        TextView p = text(info, 130, 291, 702, 128, 23, 0xffdad5e6);
        p.setTypeface(Typeface.DEFAULT);
        p.setSingleLine(false);
        p.setMaxLines(4);
        p.setLineSpacing(u(4), 1);
        p.setGravity(Gravity.TOP);
        button(
                account ? "login" : confirm ? "cancel" : "retry",
                account ? "Войти" : confirm ? "Отмена" : "Повторить",
                132,
                456,
                270,
                61,
                accent,
                primaryInk(),
                32,
                21,
                -1);
        if (account) {
            button("register", "Создать аккаунт", 427, 456, 257, 61, PANEL, WHITE, 32, 21, -1);
            button("dismiss", "Назад", 709, 456, 157, 61, PANEL, WHITE, 32, 21, -1);
        } else if (confirm) {
            button("remove", "Очистить", 427, 456, 208, 61, PANEL, WHITE, 32, 21, -1);
        } else if (model.accountError) {
            button("profile", "К профилю", 427, 456, 208, 61, PANEL, WHITE, 32, 21, -1);
            button("toHome", "На главную", 660, 456, 211, 61, PANEL, WHITE, 32, 21, -1);
        } else {
            button("toHome", "На главную", 427, 456, 208, 61, PANEL, WHITE, 32, 21, -1);
            button("browser", "В браузере", 660, 456, 211, 61, PANEL, WHITE, 32, 21, -1);
            button("login", "Войти", 896, 456, 170, 61, PANEL, WHITE, 32, 21, -1);
        }
    }

    private void footer() {
        int muted = 0xffa4a4b3;
        GradientDrawable border = shape(Color.TRANSPARENT, 7);
        border.setStroke(Math.max(1, u(1)), 0xff79798b);
        TextView ok = text("OK", 64, 664, 34, 23, 14, 0xffdedee7);
        ok.setBackground(border);
        ok.setGravity(Gravity.CENTER);
        text("Выбрать", 108, 655, 105, 41, 17, muted);
        image(9, 216, 664, 23, 0xffdedee7);
        text("Назад", 248, 655, 90, 41, 17, muted);
        if (model.resumable && model.page != Page.CONFIRM) {
            if (model.page != Page.PLAYER) now = text("", 331, 652, 596, 46, 18, WHITE);
            button("resume", "Вернуться в Музыку", 956, 650, 260, 46, PANEL, accent, 23, 17, 11);
        } else
            text("Меню  ·  Настройки", 865, 654, 351, 42, 17, muted)
                    .setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        scale = Math.min(w / 1280f, h / 720f);
        padX = (w - u(1280)) / 2;
        padY = (h - u(720)) / 2;
        post(() -> changed(true));
    }

    private void breathe(boolean expand) {
        if (cover == null
                || !model.motion
                || model.page != Page.HOME
                || !isShown()
                || !hasWindowFocus()) return;
        float zoom = expand ? 1.028f : 1f;
        cover.animate()
                .scaleX(zoom)
                .scaleY(zoom)
                .setDuration(11500)
                .withEndAction(() -> breathe(!expand))
                .start();
    }

    @Override
    public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (cover == null) return;
        cover.animate().cancel();
        if (focused) breathe(true);
    }

    private void rebuild() {
        if (cover != null) cover.animate().cancel();
        removeAllViews();
        controls.clear();
        input = null;
        ring = null;
        cover = null;
        albumArt = toggle = null;
        track = artist = status = position = duration = now = null;
        rail = elapsed = null;
        accent = TvMenu.PALETTE[model.accent];
        face =
                model.font == 1
                        ? Typeface.DEFAULT_BOLD
                        : model.font == 2 ? Typeface.create("serif", Typeface.BOLD) : manrope;
        if (model.page == Page.HOME) hero();
        header();
        switch (model.page) {
            case HOME:
                home();
                break;
            case PLAYER:
                player();
                break;
            case SEARCH:
                search();
                break;
            case SETTINGS:
                prefs();
                break;
            default:
                sheet();
                break;
        }
        footer();
        breathe(true);
    }

    void changed(boolean layout) {
        if (scale <= 0) return;
        if (layout) rebuild();
        updatePlayback();
        if (input != null) {
            input.setTextColor(model.query.isEmpty() ? SOFT : WHITE);
            input.setText(model.query.isEmpty() ? "Трек, исполнитель или альбом" : model.query);
        }
        View v = controls.get(model.active);
        if (v == null) return;
        if (ring != null && ring.getTag() == v) return;
        if (ring != null) removeView(ring);
        int gap = u(6);
        LayoutParams lp = (LayoutParams) v.getLayoutParams();
        LayoutParams focus = new LayoutParams(lp.width + 2 * gap, lp.height + 2 * gap);
        focus.leftMargin = lp.leftMargin - gap;
        focus.topMargin = lp.topMargin - gap;
        ring = new View(getContext());
        ring.setTag(v);
        GradientDrawable stroke = shape(Color.TRANSPARENT, (int) v.getTag() + 6);
        stroke.setStroke(Math.max(2, u(3.5f)), Color.WHITE);
        ring.setBackground(stroke);
        addView(ring, focus);
        v.requestFocus();
    }
}
