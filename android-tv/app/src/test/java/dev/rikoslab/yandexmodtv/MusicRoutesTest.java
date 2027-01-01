package dev.rikoslab.yandexmodtv;

import static org.junit.Assert.*;

import org.junit.Test;

public final class MusicRoutesTest {
    @Test
    public void menuCanOnlyOpenExpectedPages() {
        for (String name :
                new String[] {
                    "vibe", "collection", "likes", "chart", "kids", "non-music", "concerts"
                }) {
            assertTrue(name, MusicRoutes.music(MusicRoutes.destination(name, null)));
        }
        assertNull(MusicRoutes.destination("other", null));
        assertNull(MusicRoutes.destination("https://example.org", null));
    }

    @Test
    public void authorizationPagesNeverReceiveMusicAdapter() {
        String signin = MusicRoutes.destination("login", null);
        assertTrue(MusicRoutes.allowed(signin));
        assertFalse(MusicRoutes.music(signin));
        assertFalse(MusicRoutes.music("https://id.yandex.ru/profile"));
        assertTrue(MusicRoutes.music("https://music.yandex.ru:443/collection"));
    }

    @Test
    public void rejectsLookalikeHostsAndInsecureSchemes() {
        for (String url :
                new String[] {
                    null,
                    "",
                    "http://music.yandex.ru/",
                    "https://music.yandex.ru:8080/",
                    "https://music.yandex.ru.example.org/",
                    "https://example.org@music.yandex.ru/",
                    "https://music.yandex.ru@example.org",
                    "file:///android_asset/index.html",
                    "javascript:alert(1)",
                    "intent://music.yandex.ru",
                    "data:text/plain,1",
                    "https://music.yandex.ru%2f.example.org"
                }) {
            assertFalse(url, MusicRoutes.allowed(url));
        }
    }

    @Test
    public void searchIsEncodedOnce() {
        assertEquals(
                "https://music.yandex.ru/search?text=%D1%8F%20%26%20%23%2B%2F%3F",
                MusicRoutes.destination("search", " я & #+/? "));
        assertNull(MusicRoutes.destination("search", "  "));
        assertNull(MusicRoutes.destination("search", null));
        assertNull(MusicRoutes.destination("search", "a".repeat(129)));
    }
}
