package dev.rikoslab.yandexmodtv;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Native controls above the web page. Keep outside the document and its scroll area. */
@SuppressLint("ViewConstructor")
final class AccountBar extends LinearLayout {
    private final TextView host;
    private final TextView[] buttons = new TextView[2];
    private int selection = -1;

    AccountBar(Context context, Runnable toMusic, Runnable close) {
        super(context);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(16), 0, dp(10), 0);
        setBackgroundColor(0xff1b1b23);
        TextView title = label("Яндекс ID", 16);
        title.setTypeface(Typeface.createFromAsset(context.getAssets(), "Manrope-Bold.ttf"));
        addView(title);
        host = label("", 13);
        host.setPadding(dp(14), 0, dp(8), 0);
        host.setTextColor(0xffc4c4d1);
        addView(host, new LayoutParams(0, -1, 1));
        buttons[0] = action("В Музыку", toMusic);
        buttons[1] = action("Закрыть", close);
        select(-1);
    }

    void origin(String name) {
        host.setText(name);
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }

    private TextView label(String text, int size) {
        TextView v = new TextView(getContext());
        v.setText(text);
        v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setTextSize(size);
        v.setTextColor(0xfffafafc);
        return v;
    }

    private TextView action(String label, Runnable action) {
        TextView v = label(label, 14);
        v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setOnClickListener(button -> action.run());
        LayoutParams params = new LayoutParams(dp(98), dp(34));
        params.leftMargin = dp(8);
        addView(v, params);
        return v;
    }

    boolean selected() {
        return selection >= 0;
    }

    void select(int position) {
        selection = position;
        for (int i = 0; i < buttons.length; i++) {
            boolean active = selection == i;
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(active ? 0xfffed42b : 0xff33333f);
            pill.setCornerRadius(dp(18));
            buttons[i].setBackground(pill);
            buttons[i].setTextColor(active ? 0xff111115 : 0xfffafafc);
            buttons[i].setSelected(active);
            if (active) buttons[i].requestFocus();
        }
    }

    void activate() {
        if (selected()) buttons[selection].performClick();
    }
}
