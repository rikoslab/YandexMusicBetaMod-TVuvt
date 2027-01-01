package dev.rikoslab.yandexmodtv;

import static android.view.KeyEvent.*;

import static dev.rikoslab.yandexmodtv.WebKeyboard.Route.*;

import static org.junit.Assert.*;

import org.junit.Test;

public final class WebKeyboardTest {
    private final WebKeyboard keyboard = new WebKeyboard();

    @Test
    public void visibleKeyboardOwnsNavigationDigitsAndEditing() {
        assertTrue(keyboard.update(true, 10));
        assertFalse(keyboard.update(true, 11));
        for (int key :
                new int[] {
                    KEYCODE_DPAD_LEFT,
                    KEYCODE_DPAD_RIGHT,
                    KEYCODE_DPAD_UP,
                    KEYCODE_DPAD_DOWN,
                    KEYCODE_DPAD_CENTER,
                    KEYCODE_ENTER,
                    KEYCODE_NUMPAD_ENTER,
                    KEYCODE_BUTTON_A,
                    KEYCODE_0,
                    KEYCODE_NUMPAD_9,
                    KEYCODE_DEL,
                    KEYCODE_MENU,
                    KEYCODE_SEARCH
                }) assertEquals(EDITOR, keyboard.route(key, 0, 12));
    }

    @Test
    public void backDismissesKeyboardBeforeClosingForm() {
        keyboard.update(true, 20);
        assertEquals(HIDE, keyboard.route(KEYCODE_BACK, 0, 23));
        assertEquals(HIDE, keyboard.route(KEYCODE_ESCAPE, 0, 23));
        assertTrue(keyboard.update(false, 25));
        assertEquals(IGNORE, keyboard.route(KEYCODE_BACK, 0, 23));
        assertEquals(TV, keyboard.route(KEYCODE_BACK, 0, 26));
    }

    @Test
    public void pressHeldThroughDismissalCannotMoveOrClickThePointer() {
        keyboard.update(true, 20);
        keyboard.update(false, 30);
        assertFalse(keyboard.update(false, 40));
        for (int key : new int[] {KEYCODE_DPAD_DOWN, KEYCODE_DPAD_CENTER, KEYCODE_ENTER}) {
            assertEquals(IGNORE, keyboard.route(key, 0, 28));
            assertEquals(TV, keyboard.route(key, 0, 32));
        }
        keyboard.update(true, 45);
        assertEquals(EDITOR, keyboard.route(KEYCODE_DPAD_UP, 0, 46));
    }

    @Test
    public void lateEditorActionsDoNotBecomePointerClicks() {
        keyboard.update(true, 10);
        keyboard.update(false, 12);
        assertEquals(EDITOR, keyboard.route(KEYCODE_ENTER, FLAG_EDITOR_ACTION, 15));
        assertEquals(EDITOR, keyboard.route(KEYCODE_ENTER, FLAG_SOFT_KEYBOARD, 15));
        assertEquals(TV, keyboard.route(KEYCODE_ENTER, 0, 15));
    }

    @Test
    public void oldTvsUseWindowOcclusionWithoutCountingNavigationBarOrMiniWindow() {
        assertFalse(WebKeyboard.obscured(0, 0, 0, 0, 1));
        assertFalse(WebKeyboard.obscured(720, 720, 0, 0, 1.33f));
        assertFalse(WebKeyboard.obscured(720, 648, 72, 72, 1.33f));
        assertTrue(WebKeyboard.obscured(720, 410, 0, 0, 1.33f));
        assertTrue(WebKeyboard.obscured(1080, 1080, 420, 80, 2));
        assertFalse(WebKeyboard.obscured(1080, 1000, 80, 80, 2));
    }
}
