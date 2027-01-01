package dev.rikoslab.yandexmodtv;

import static org.junit.Assert.*;

import org.junit.Test;

import java.net.URI;

public final class AccountNavigationTest {
    private final AccountNavigation flow = new AccountNavigation();
    private final String signin = MusicRoutes.destination("login", null);
    private final String signup = MusicRoutes.destination("register", null);
    private final String collection = MusicRoutes.destination("collection", null);

    @Test
    public void bothActionsReturnToTheInternalCollection() {
        assertEquals("/auth", URI.create(signin).getPath());
        assertEquals("/registration", URI.create(signup).getPath());
        for (String action : new String[] {"login", "register"}) {
            String url = MusicRoutes.destination(action, "https://example.org/?retpath=elsewhere");
            URI uri = URI.create(url);
            assertTrue(MusicRoutes.allowed(url));
            assertEquals("https", uri.getScheme());
            assertEquals("passport.yandex.ru", uri.getHost());
            assertEquals("retpath=" + collection, uri.getQuery());
            assertNull(MusicRoutes.browserDestination(action, null));
        }
        assertEquals(collection, MusicRoutes.browserDestination("collection", null));
        assertNull(MusicRoutes.browserDestination(null, null));
    }

    @Test
    public void registrationKeepsItsEntryThroughChallengesAndOnlyCompletesOnce() {
        flow.start(signup, "register");
        for (String url :
                new String[] {
                    "https://passport.yandex.ru/pwl-yandex/reg/portal/survey",
                    "https://sso.passport.yandex.ru/check",
                    "https://id.yandex.ru/profile"
                }) {
            flow.start(url, null);
            assertTrue(flow.isOpen());
            assertEquals("register", flow.retryAction());
            assertFalse(flow.finish(url, url));
        }
        flow.start(collection, null);
        assertTrue(flow.isOpen());
        assertTrue(flow.finish(collection, collection));
        assertFalse(flow.isOpen());
        assertNull(flow.retryAction());
        assertFalse(flow.finish(collection, collection));
    }

    @Test
    public void directAndSiteInitiatedSignInUseSameFlow() {
        flow.start(collection, "collection");
        assertFalse(flow.isOpen());
        flow.start(signin, null);
        assertEquals("login", flow.retryAction());
        assertFalse(flow.finish(collection, collection));
        flow.start(collection, null);
        assertFalse(flow.finish(collection, signin));
        flow.start(signin, null);
        assertFalse(flow.finish(collection, collection));
        String music = MusicRoutes.HOME + "collection?from=passport#top";
        flow.start(music, null);
        assertTrue(flow.finish(music, music));
    }

    @Test
    public void unrelatedNavigationsDoNotDismissTheWindow() {
        flow.start(signin, "login");
        for (String url :
                new String[] {
                    null,
                    "http://music.yandex.ru/collection",
                    "https://music.yandex.ru.attacker.invalid/",
                    "https://passport.yandex.ru@elsewhere.invalid/",
                    "https://id.yandex.ru:444/auth",
                    "https://music.yandex.ru\\@elsewhere.invalid/",
                    "intent://passport.yandex.ru/auth",
                    "javascript:close()",
                    "file:///tmp/log",
                    "https://ya.ru/?next=https://music.yandex.ru/"
                }) {
            flow.start(url, null);
            assertFalse(flow.finish(url, url));
            assertTrue(flow.isOpen());
        }
        flow.reset();
        assertFalse(flow.isOpen());
        assertNull(flow.retryAction());
    }
}
