package dev.rikoslab.yandexmodtv;

import static org.junit.Assert.*;

import org.junit.Test;

public final class PlaybackTest implements TvMenu.Listener {
    private final TvMenu menu = new TvMenu(this);
    private String command;
    private boolean rebuilt;

    @Override
    public void changed(boolean layout) {
        rebuilt = layout;
    }

    @Override
    public void action(String name, String value) {
        command = name;
    }

    private Playback state(boolean playing, boolean prev, boolean next) {
        return new Playback("Track", "Artist", playing, true, prev, next, 1, 20);
    }

    @Test
    public void emptyPlayerCanLaunchWaveOrNavigateToSearch() {
        menu.key("up");
        for (int i = 0; i < 3; i++) menu.key("right");
        menu.key("enter");
        assertEquals(TvMenu.Page.PLAYER, menu.page);
        menu.key("enter");
        assertEquals("vibe", command);
        menu.key("right");
        menu.key("enter");
        assertEquals(TvMenu.Page.SEARCH, menu.page);
    }

    @Test
    public void skipButtonsReflectServiceAndPollingDoesNotStealFocus() {
        menu.returned(true);
        menu.activate("player");
        menu.updatePlayer(state(true, false, true));
        assertEquals("toggle", menu.active);
        assertTrue(rebuilt);
        menu.key("left");
        assertEquals("toggle", menu.active);
        menu.activate("previous");
        assertNull(command);
        menu.key("right");
        menu.updatePlayer(state(false, false, true));
        assertFalse(rebuilt);
        assertEquals("next", menu.active);
        menu.key("enter");
        assertEquals("next", command);
        menu.updatePlayer(state(false, true, false));
        assertEquals("toggle", menu.active);
        menu.key("left");
        menu.key("enter");
        assertEquals("previous", command);
        menu.key("down");
        assertEquals("resume", menu.active);
        menu.key("up");
        assertEquals("toggle", menu.active);
        menu.key("enter");
        assertEquals("toggle", command);
        menu.updatePlayer(Playback.EMPTY);
        assertEquals("vibe", menu.active);
        menu.key("up");
        assertEquals("player", menu.active);
        menu.key("down");
        assertEquals("vibe", menu.active);
    }

    @Test
    public void metadataIsBoundedAndTimeCanRepresentLongShows() {
        Playback p = new Playback("a".repeat(600), "One\nTwo", true, true, false, true, 110, 65);
        assertEquals(160, p.title.length());
        assertEquals("One Two", p.artist);
        assertEquals(65, p.position);
        assertEquals("1:05", Playback.time(p.position));
        assertEquals("1:00:01", Playback.time(3601));
        assertEquals(0, new Playback("", "", true, true, false, true, 30, -1).position);
    }

    @Test
    public void staleSessionCannotResumeOrDisplayPreviousSong() {
        menu.returned(true);
        menu.updatePlayer(state(true, true, true));
        menu.activate("player");
        menu.returned(false);
        assertFalse(menu.playback.available());
        assertEquals(TvMenu.Page.HOME, menu.page);
        menu.activate("resume");
        assertNull(command);
        menu.updatePlayer(state(true, true, true));
        menu.failure("Offline", false);
        assertFalse(menu.playback.available());
        assertEquals("retry", menu.active);
    }
}
