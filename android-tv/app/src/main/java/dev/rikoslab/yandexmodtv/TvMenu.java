package dev.rikoslab.yandexmodtv;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Screen state and remote navigation. Kept independent of Android to test the whole keypad. */
final class TvMenu {
    enum Page {
        HOME,
        SEARCH,
        PLAYER,
        SETTINGS,
        ACCOUNT,
        CONFIRM,
        ERROR
    }

    interface Listener {
        void action(String name, String value);

        void changed(boolean rebuild);

        default void openPanel() {}
    }

    static final String[] SECTIONS = {"likes", "chart", "non-music", "kids", "concerts"};
    static final String[] TITLES = {"Мне нравится", "Чарт", "Подкасты", "Детям", "Концерты"};
    static final String[] NAV = {"home", "search", "collection", "player", "settings", "account"};
    static final String[] TOOLS = {"language", "space", "erase", "clear", "submit"};
    static final String[] KEYBOARDS = {
        "1234567890/ЙЦУКЕНГШЩЗХФЫВАПРОЛДЖЭЯЧСМИТЬБЮЁЪ",
        "1234567890/QWERTYUIOP-ASDFGHJKL,.ZXCVBNM!?&+"
    };
    static final int[] PALETTE = {
        0xfffed42b, 0xff4a9eff, 0xff34c72c, 0xffe74343, 0xffb74bd9, 0xfff161c4
    };
    static final String[] COLOR_NAMES = {
        "Жёлтый", "Синий", "Зелёный", "Красный", "Фиолетовый", "Розовый"
    };
    static final String[] FONTS = {"Manrope", "Системный", "С засечками"};
    final boolean[] shown = {true, true, true, true, true};
    private final Listener listener;
    private final List<List<String>> rows = new ArrayList<>();
    Page page = Page.HOME;
    Playback playback = Playback.EMPTY;
    int scale = 100, accent, font, keyboard;
    boolean paint = true, motion = true, resumable, accountError;
    String active = "vibe", query = "", error = "";
    private String lastTile = "likes";

    TvMenu(Listener listener) {
        this.listener = listener;
        makeRows();
    }

    private void row(String... names) {
        rows.add(Arrays.asList(names));
    }

    private void makeRows() {
        rows.clear();
        if (page == Page.CONFIRM) {
            row("cancel", "remove");
            return;
        }
        row(NAV);
        switch (page) {
            case HOME:
                row("vibe");
                List<String> tiles = new ArrayList<>();
                for (int i = 0; i < shown.length; i++) if (shown[i]) tiles.add(SECTIONS[i]);
                if (!tiles.contains(lastTile)) lastTile = "likes";
                rows.add(tiles);
                break;
            case PLAYER:
                if (playback.available()) {
                    ArrayList<String> keys = new ArrayList<>();
                    if (playback.previous) keys.add("previous");
                    if (playback.canToggle) keys.add("toggle");
                    if (playback.next) keys.add("next");
                    if (!keys.isEmpty()) rows.add(keys);
                } else row("vibe", "find");
                break;
            case SEARCH:
                for (int i = 0; i < 4; i++) {
                    String[] keys = new String[11];
                    for (int j = 0; j < 11; j++) keys[j] = "key" + (11 * i + j);
                    row(keys);
                }
                row(TOOLS);
                break;
            case SETTINGS:
                row("color0", "color1", "color2", "color3", "color4", "color5", "show2");
                row("font", "show3");
                row("scale", "show4");
                row("paint", "reset");
                row("motion", "logout");
                break;
            case ACCOUNT:
                row("login", "register", "dismiss");
                break;
            case ERROR:
                if (accountError) row("retry", "profile", "toHome");
                else row("retry", "toHome", "browser", "login");
                break;
            default:
                break;
        }
        if (resumable) row("resume");
    }

    void screen(Page next, String focus) {
        page = next;
        makeRows();
        active = focus;
        listener.changed(true);
    }

    private String playerFocus() {
        if (!playback.available()) return "vibe";
        if (playback.canToggle) return "toggle";
        if (playback.next) return "next";
        if (playback.previous) return "previous";
        return resumable ? "resume" : "player";
    }

    private boolean reachable(String id) {
        for (List<String> row : rows) if (row.contains(id)) return true;
        return false;
    }

    void updatePlayer(Playback next) {
        boolean rebuild = !playback.sameControls(next);
        playback = next;
        if (rebuild) {
            makeRows();
            if (page == Page.PLAYER && !reachable(active)) active = playerFocus();
        }
        listener.changed(rebuild);
    }

    void returned(boolean ready) {
        resumable = ready;
        if (!ready) playback = Playback.EMPTY;
        if (page == Page.ERROR || (!ready && (active.equals("resume") || page == Page.PLAYER)))
            screen(Page.HOME, "vibe");
        else screen(page, active);
    }

    void failure(String reason, boolean account) {
        error = reason;
        accountError = account;
        playback = Playback.EMPTY;
        resumable = false;
        screen(Page.ERROR, "retry");
    }

    private void save() {
        listener.action("preferences", "");
        listener.changed(true);
    }

    void input(String value) {
        if (page != Page.SEARCH || query.length() + value.length() > 128) return;
        query += value;
        listener.changed(false);
    }

    void key(String name) {
        switch (name) {
            case "back":
                if (page == Page.CONFIRM) screen(Page.SETTINGS, "logout");
                else if (page == Page.HOME) listener.action("exit", "");
                else screen(Page.HOME, "vibe");
                break;
            case "menu":
                if (page != Page.CONFIRM) {
                    screen(Page.SETTINGS, "color" + accent);
                    listener.openPanel();
                }
                break;
            case "search":
                if (page != Page.CONFIRM) screen(Page.SEARCH, "key11");
                break;
            case "left":
                move(-1, 0);
                break;
            case "right":
                move(1, 0);
                break;
            case "up":
                move(0, -1);
                break;
            case "down":
                move(0, 1);
                break;
            case "enter":
                activate(active);
                break;
            case "delete":
                if (page == Page.SEARCH) activate("erase");
                break;
            default:
                break;
        }
    }

    private void move(int dx, int dy) {
        for (int r = 0; r < rows.size(); r++) {
            List<String> from = rows.get(r);
            int index = from.indexOf(active);
            if (index < 0) continue;
            if (r + dy < 0 || r + dy >= rows.size()) return;
            List<String> to = rows.get(r + dy);
            if (dx != 0) {
                if (index + dx < 0 || index + dx >= from.size()) return;
                active = from.get(index + dx);
            } else if (r + dy == 0) {
                active =
                        page == Page.PLAYER
                                ? "player"
                                : page == Page.SEARCH
                                        ? "search"
                                        : page == Page.SETTINGS
                                                ? "settings"
                                                : page == Page.ACCOUNT ? "account" : "home";
            } else if (page == Page.PLAYER && r + dy == 1) {
                active = playerFocus();
            } else if (page == Page.HOME && to.contains(lastTile)) {
                active = lastTile;
            } else if (page == Page.ACCOUNT && r == 0) {
                active = "login";
            } else if (page == Page.SETTINGS && to.contains("color0")) {
                active = active.equals("show3") ? "show2" : "color" + accent;
            } else if (page == Page.SETTINGS && r == 1 && dy > 0) {
                active = active.equals("show2") ? "show3" : "font";
            } else if (page == Page.SEARCH && r == 0) {
                active = "key0";
            } else {
                int column = (int) ((index + .5) * to.size() / from.size());
                active = to.get(Math.min(to.size() - 1, column));
            }
            if (Arrays.asList(SECTIONS).contains(active)) lastTile = active;
            listener.changed(false);
            return;
        }
    }

    // The offline panel shares the native settings screen and its save/reset path.
    // Do not accept arbitrary routes or settings keys from a renderer.
    void panelSetting(String id) {
        if (page != Page.SETTINGS) return;
        switch (id) {
            case "smaller":
            case "larger":
            case "normal":
                int next = "normal".equals(id) ? 100 : scale + ("larger".equals(id) ? 5 : -5);
                scale = Math.max(80, Math.min(135, next));
                save();
                break;
            case "color0": case "color1": case "color2":
            case "color3": case "color4": case "color5":
            case "show2": case "show3": case "show4":
            case "paint": case "motion": case "font": case "reset":
                activate(id);
                break;
            default:
                break;
        }
    }

    void activate(String id) {
        if (!reachable(id)) return;
        if (Arrays.asList(SECTIONS).contains(id)) lastTile = id;
        active = id;
        if (id.startsWith("color")) {
            accent = id.charAt(5) - '0';
            save();
            return;
        }
        if (id.startsWith("show")) {
            int section = id.charAt(4) - '0';
            shown[section] = !shown[section];
            save();
            return;
        }
        if (id.startsWith("key")) {
            int i = Integer.parseInt(id.substring(3));
            input(KEYBOARDS[keyboard].substring(i, i + 1).toLowerCase(Locale.ROOT));
            return;
        }
        switch (id) {
            case "home":
            case "toHome":
                screen(Page.HOME, "vibe");
                break;
            case "player":
                screen(Page.PLAYER, playerFocus());
                break;
            case "find":
            case "search":
                key("search");
                break;
            case "settings":
                key("menu");
                break;
            case "account":
            case "profile":
                screen(Page.ACCOUNT, "login");
                break;
            case "logout":
                screen(Page.CONFIRM, "cancel");
                break;
            case "remove":
                screen(Page.HOME, "vibe");
                listener.action("forget", "");
                break;
            case "cancel":
            case "dismiss":
                key("back");
                break;
            case "language":
                keyboard = 1 - keyboard;
                listener.changed(true);
                break;
            case "erase":
                if (!query.isEmpty())
                    query = query.substring(0, query.offsetByCodePoints(query.length(), -1));
                listener.changed(false);
                break;
            case "space":
                input(" ");
                break;
            case "clear":
                query = "";
                listener.changed(false);
                break;
            case "submit":
                if (!query.trim().isEmpty()) listener.action("search", query.trim());
                else listener.action("notice", "Введите название для поиска");
                break;
            case "scale":
                scale = scale >= 135 ? 80 : scale + 5;
                save();
                break;
            case "font":
                font = (font + 1) % FONTS.length;
                save();
                break;
            case "paint":
                paint = !paint;
                save();
                break;
            case "motion":
                motion = !motion;
                save();
                break;
            case "reset":
                font = accent = 0;
                scale = 100;
                paint = motion = true;
                Arrays.fill(shown, true);
                save();
                listener.action("notice", "Оформление сброшено");
                break;
            default:
                listener.action(id, "");
                break;
        }
    }
}
