package dev.rikoslab.yandexmodtv;

/** Main-frame transitions only. Never infer sign-in from cookie names or URL substrings. */
final class AccountNavigation {
    private boolean open;
    private boolean returning;
    private String entry;

    boolean isOpen() {
        return open;
    }

    String retryAction() {
        return entry;
    }

    void start(String url, String action) {
        if (!MusicRoutes.allowed(url)) return;
        if (MusicRoutes.music(url)) {
            // Keep the sheet up across intermediate redirects and SSO challenges.
            returning = open;
        } else {
            if (!open) entry = "register".equals(action) ? "register" : "login";
            open = true;
            returning = false;
        }
    }

    boolean finish(String finishedUrl, String currentUrl) {
        if (!open
                || !returning
                || !MusicRoutes.music(finishedUrl)
                || !finishedUrl.equals(currentUrl)) return false;
        reset();
        return true;
    }

    void reset() {
        open = returning = false;
        entry = null;
    }
}
