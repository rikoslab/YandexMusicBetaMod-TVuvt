package dev.rikoslab.yandexmodtv;

import static dev.rikoslab.yandexmodtv.TvMenu.Page;

import static org.junit.Assert.*;

import org.junit.Test;

public final class TvMenuTest implements TvMenu.Listener {
    private final TvMenu menu = new TvMenu(this);
    private String event;
    private String argument;

    @Override
    public void changed(boolean layout) {}

    @Override
    public void action(String name, String value) {
        event = name;
        argument = value;
    }

    private void press(String keys) {
        for (String key : keys.split(" ")) menu.key(key);
    }

    @Test
    public void waveChartAndCollectionAreReachable() {
        press("enter");
        assertEquals("vibe", event);
        menu.returned(true);
        press("down right enter");
        assertEquals("chart", event);
        press("up up right right enter");
        assertEquals("collection", event);
        press("down down down enter");
        assertEquals("resume", event);
    }

    @Test
    public void keypadHandlesCyrillicLatinAndDeletion() {
        for (String keys : TvMenu.KEYBOARDS) assertEquals(44, keys.length());
        press("up right enter enter right enter delete");
        assertEquals("й", menu.query);
        menu.activate("space");
        menu.activate("language");
        menu.activate("key11");
        menu.activate("submit");
        assertEquals("search", event);
        assertEquals("й q", argument);
        menu.activate("clear");
        menu.activate("submit");
        assertEquals("notice", event);
        press("back");
        assertEquals(Page.HOME, menu.page);
    }

    @Test
    public void hardwareKeyboardAndQueryLength() {
        press("search");
        menu.input("🎵");
        press("delete");
        assertTrue(menu.query.isEmpty());
        menu.input("a".repeat(128));
        menu.input("b");
        assertEquals(128, menu.query.length());
    }

    @Test
    public void settingsChangeAndHiddenTilesAreSkipped() {
        press("menu right enter down enter down enter");
        assertEquals(1, menu.accent);
        assertEquals(1, menu.font);
        assertEquals(105, menu.scale);
        press("right up enter");
        assertFalse(menu.shown[3]);
        press("back down right right right");
        assertEquals("concerts", menu.active);
        press("menu");
        menu.activate("reset");
        assertTrue(menu.shown[3]);
        assertEquals(100, menu.scale);
        assertEquals(0, menu.font);
    }

    @Test
    public void logoutRequiresConfirmationAndBackCancelsIt() {
        press("menu");
        menu.activate("logout");
        assertEquals(Page.CONFIRM, menu.page);
        menu.activate("reset");
        assertNull(event);
        press("back");
        assertEquals("logout", menu.active);
        press("enter right enter");
        assertEquals("forget", event);
        assertEquals(Page.HOME, menu.page);
    }

    @Test
    public void profileSupportsLoginAndRegistrationWithRemote() {
        press("up right right right right right enter enter");
        assertEquals(Page.ACCOUNT, menu.page);
        assertEquals("login", event);
        press("right enter");
        assertEquals("register", event);
        press("up down");
        assertEquals("login", menu.active);
        press("right right enter");
        assertEquals(Page.HOME, menu.page);
    }

    @Test
    public void authenticationErrorsNeverLaunchAnotherApp() {
        menu.failure("Offline", true);
        menu.activate("browser");
        assertNull(event);
        press("enter");
        assertEquals("retry", event);
        press("right enter");
        assertEquals(Page.ACCOUNT, menu.page);
        press("right enter");
        assertEquals("register", event);
        menu.failure("Offline", true);
        press("right right enter");
        assertEquals(Page.HOME, menu.page);
    }

    @Test
    public void musicErrorOffersInAppLogin() {
        menu.failure("Offline", false);
        press("right right right enter");
        assertEquals("login", event);
    }

    @Test
    public void serviceFailureCanBeRetriedOrDismissed() {
        menu.failure("Offline", false);
        press("enter");
        assertEquals("retry", event);
        press("right right enter");
        assertEquals("browser", event);
        press("left enter");
        assertEquals(Page.HOME, menu.page);
        assertFalse(menu.resumable);
    }

    @Test
    public void panelUsesExistingPreferencesAndRejectsOtherActions() {
        menu.panelSetting("color3");
        assertEquals(0, menu.accent);
        press("menu");
        menu.panelSetting("color3");
        assertEquals(3, menu.accent);
        assertEquals("preferences", event);
        menu.panelSetting("show3");
        menu.panelSetting("motion");
        assertFalse(menu.motion);
        assertFalse(menu.shown[3]);
        event = null;
        menu.panelSetting("remove");
        menu.panelSetting("logout");
        menu.panelSetting("show1");
        menu.panelSetting("color9");
        menu.panelSetting("https://example.org");
        assertEquals(Page.SETTINGS, menu.page);
        assertTrue(menu.shown[1]);
        assertEquals(3, menu.accent);
        assertNull(event);
        press("back down right right right");
        assertEquals("concerts", menu.active);
    }

    @Test
    public void panelScaleIsBoundedAndReversible() {
        press("menu");
        for (int i = 0; i < 20; i++) menu.panelSetting("smaller");
        assertEquals(80, menu.scale);
        for (int i = 0; i < 20; i++) menu.panelSetting("larger");
        assertEquals(135, menu.scale);
        menu.panelSetting("normal");
        assertEquals(100, menu.scale);
        assertEquals("preferences", event);
    }
}
