package dev.rikoslab.yandexmodtv;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Hold OK to reach TV controls even on a remote with no Menu or media keys. */
@SuppressLint("ViewConstructor")
final class RemoteBar extends LinearLayout {
    interface Listener {
        void accept(String name);
    }

    private static final String[] ITEMS = {"player", "home", "search", "input"};
    private final TextView[] buttons = new TextView[ITEMS.length];
    private int selected;

    RemoteBar(Context context, Listener listener) {
        super(context);
        setGravity(Gravity.CENTER);
        setOrientation(HORIZONTAL);
        setBackgroundColor(0xf8101015);
        String[] labels = {"Плеер", "На главную", "Поиск", "Указатель"};
        Typeface face = Typeface.createFromAsset(context.getAssets(), "Manrope-Bold.ttf");
        for (int i = 0; i < buttons.length; i++) {
            TextView v = new TextView(context);
            buttons[i] = v;
            v.setGravity(Gravity.CENTER);
            v.setTextSize(17);
            v.setTypeface(face);
            v.setText(labels[i]);
            v.setSingleLine();
            int index = i;
            v.setOnClickListener(ignored -> listener.accept(ITEMS[index]));
            LayoutParams params = new LayoutParams(0, dp(48), 1f);
            params.setMargins(dp(7), 0, dp(7), 0);
            addView(v, params);
        }
        setPadding(dp(38), 0, dp(38), 0);
        setVisibility(GONE);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    void show(boolean pointer) {
        buttons[3].setText(pointer ? "Стрелки" : "Указатель");
        setVisibility(VISIBLE);
        selected = 0;
        move(0);
    }

    boolean open() {
        return getVisibility() == VISIBLE;
    }

    void activate() {
        buttons[selected].performClick();
    }

    void move(int dx) {
        selected = Math.max(0, Math.min(buttons.length - 1, selected + dx));
        for (int i = 0; i < buttons.length; i++) {
            boolean on = selected == i;
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(on ? 0xfffed42b : 0xff26262e);
            bg.setCornerRadius(dp(25));
            buttons[i].setBackground(bg);
            buttons[i].setSelected(on);
            buttons[i].setTextColor(on ? 0xff101015 : 0xfff7f7fa);
        }
    }
}
