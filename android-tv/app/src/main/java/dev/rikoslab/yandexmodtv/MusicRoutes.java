package dev.rikoslab.yandexmodtv;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Navigation is a closed list. Text entered on the TV can only become a search query. */
final class MusicRoutes {
    static final String HOME = "https://music.yandex.ru/";
    private static final String PASSPORT = "https://passport.yandex.ru/";
    // Fixed service destination. Neither search text nor a URL from another app can change it.
    private static final String RETURN = "?retpath=https%3A%2F%2Fmusic.yandex.ru%2Fcollection";
    private static final Set<String> HOSTS =
            new HashSet<>(
                    Arrays.asList(
                            "music.yandex.ru",
                            "passport.yandex.ru",
                            "passport.yandex.com",
                            "sso.passport.yandex.ru",
                            "sso.passport.yandex.com",
                            "id.yandex.ru",
                            "id.yandex.com",
                            "id.ya.ru",
                            "passport.ya.ru",
                            "oauth.yandex.ru",
                            "oauth.yandex.com",
                            "yandex.ru",
                            "ya.ru"));

    private MusicRoutes() {}

    static boolean allowed(String url) {
        if (url == null || url.indexOf('\\') != -1) return false;
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme())
                    && uri.getRawUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443)
                    && HOSTS.contains(uri.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static boolean music(String url) {
        return allowed(url) && "music.yandex.ru".equals(URI.create(url).getHost());
    }

    static boolean accountAction(String action) {
        return "login".equals(action) || "register".equals(action);
    }

    static String browserDestination(String name, String query) {
        if (name == null || accountAction(name)) return null;
        String url = destination(name, query);
        return music(url) ? url : null;
    }

    static String destination(String name, String query) {
        switch (name) {
            case "vibe":
                return HOME;
            case "likes":
            case "collection":
                return HOME + "collection";
            case "chart":
            case "concerts":
            case "kids":
            case "non-music":
                return HOME + name;
            case "login":
                return PASSPORT + "auth" + RETURN;
            case "register":
                return PASSPORT + "registration" + RETURN;
            case "search":
                if (query == null || query.trim().isEmpty() || query.length() > 128) return null;
                try {
                    return HOME
                            + "search?text="
                            + URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20");
                } catch (UnsupportedEncodingException impossible) {
                    throw new AssertionError(impossible);
                }
            default:
                return null;
        }
    }
}
