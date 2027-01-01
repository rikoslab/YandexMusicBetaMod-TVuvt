package dev.rikoslab.yandexmodtv;

import java.util.Locale;

/** Snapshot of the Music player controls. No account data or stream URLs. */
final class Playback {
    static final Playback EMPTY = new Playback("", "", false, false, false, false, 0, 0);
    final String title, artist;
    final boolean playing, canToggle, previous, next;
    final int position, duration;

    Playback(
            String title,
            String artist,
            boolean playing,
            boolean toggle,
            boolean previous,
            boolean next,
            int position,
            int duration) {
        this.title = line(title);
        this.artist = line(artist);
        this.playing = playing;
        this.canToggle = toggle;
        this.previous = previous;
        this.next = next;
        this.duration = duration > 0 && duration < 86400 ? duration : 0;
        this.position = Math.max(0, Math.min(position, this.duration));
    }

    boolean available() {
        return canToggle || previous || next || !title.isEmpty();
    }

    String heading() {
        return !title.isEmpty() ? title : available() ? "Яндекс Музыка" : "Выберите музыку";
    }

    private static String line(String value) {
        String text = value == null ? "" : value.replace('\n', ' ').replace('\r', ' ').trim();
        return text.length() > 160 ? text.substring(0, 160) : text;
    }

    boolean sameControls(Playback other) {
        return other.available() == available()
                && other.canToggle == canToggle
                && other.previous == previous
                && other.next == next;
    }

    static String time(int seconds) {
        return seconds >= 3600
                ? String.format(
                        Locale.ROOT,
                        "%d:%02d:%02d",
                        seconds / 3600,
                        seconds / 60 % 60,
                        seconds % 60)
                : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }
}
