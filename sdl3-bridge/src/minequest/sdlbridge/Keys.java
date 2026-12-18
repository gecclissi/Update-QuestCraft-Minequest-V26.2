package minequest.sdlbridge;

import java.util.HashMap;
import java.util.Map;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.sdl.SDLKeycode.*;
import static org.lwjgl.sdl.SDLScancode.*;

/**
 * Key translation tables: GLFW key -> SDL scancode (USB HID usage) -> SDL keycode / name.
 * Keycodes follow a US layout and are "unmodified" (shift does not change them), which
 * matches how keybinds behaved with GLFW on the Quest.
 */
public final class Keys {
    private Keys() {}

    private static final int[] GLFW_TO_SC = new int[GLFW_KEY_LAST + 1];
    private static final int[] SC_TO_KEY = new int[SDL_SCANCODE_COUNT];
    private static final Map<Integer, Integer> KEY_TO_SC = new HashMap<>();
    private static final Map<Integer, String> NAMES = new HashMap<>();

    private static void map(int glfw, int sc, int keycode, String name) {
        GLFW_TO_SC[glfw] = sc;
        SC_TO_KEY[sc] = keycode;
        KEY_TO_SC.putIfAbsent(keycode, sc);
        if (name != null) NAMES.put(keycode, name);
    }

    /** keycode for keys without a character: SDL_SCANCODE_TO_KEYCODE */
    private static int masked(int sc) { return sc | SDLK_SCANCODE_MASK; }

    static {
        for (int i = 0; i < 26; i++)
            map(GLFW_KEY_A + i, SDL_SCANCODE_A + i, 'a' + i, String.valueOf((char) ('A' + i)));
        for (int i = 1; i <= 9; i++)
            map(GLFW_KEY_0 + i, SDL_SCANCODE_1 + (i - 1), '0' + i, String.valueOf(i));
        map(GLFW_KEY_0, SDL_SCANCODE_0, '0', "0");

        map(GLFW_KEY_SPACE, SDL_SCANCODE_SPACE, ' ', "Space");
        map(GLFW_KEY_APOSTROPHE, SDL_SCANCODE_APOSTROPHE, '\'', "'");
        map(GLFW_KEY_COMMA, SDL_SCANCODE_COMMA, ',', ",");
        map(GLFW_KEY_MINUS, SDL_SCANCODE_MINUS, '-', "-");
        map(GLFW_KEY_PERIOD, SDL_SCANCODE_PERIOD, '.', ".");
        map(GLFW_KEY_SLASH, SDL_SCANCODE_SLASH, '/', "/");
        map(GLFW_KEY_SEMICOLON, SDL_SCANCODE_SEMICOLON, ';', ";");
        map(GLFW_KEY_EQUAL, SDL_SCANCODE_EQUALS, '=', "=");
        map(GLFW_KEY_LEFT_BRACKET, SDL_SCANCODE_LEFTBRACKET, '[', "[");
        map(GLFW_KEY_BACKSLASH, SDL_SCANCODE_BACKSLASH, '\\', "\\");
        map(GLFW_KEY_RIGHT_BRACKET, SDL_SCANCODE_RIGHTBRACKET, ']', "]");
        map(GLFW_KEY_GRAVE_ACCENT, SDL_SCANCODE_GRAVE, '`', "`");
        map(GLFW_KEY_WORLD_1, SDL_SCANCODE_NONUSBACKSLASH, '\\', null);
        map(GLFW_KEY_WORLD_2, SDL_SCANCODE_INTERNATIONAL1, masked(SDL_SCANCODE_INTERNATIONAL1), null);

        map(GLFW_KEY_ESCAPE, SDL_SCANCODE_ESCAPE, 0x1B, "Escape");
        map(GLFW_KEY_ENTER, SDL_SCANCODE_RETURN, '\r', "Return");
        map(GLFW_KEY_TAB, SDL_SCANCODE_TAB, '\t', "Tab");
        map(GLFW_KEY_BACKSPACE, SDL_SCANCODE_BACKSPACE, '\b', "Backspace");
        map(GLFW_KEY_DELETE, SDL_SCANCODE_DELETE, 0x7F, "Delete");

        map(GLFW_KEY_INSERT, SDL_SCANCODE_INSERT, masked(SDL_SCANCODE_INSERT), "Insert");
        map(GLFW_KEY_RIGHT, SDL_SCANCODE_RIGHT, masked(SDL_SCANCODE_RIGHT), "Right");
        map(GLFW_KEY_LEFT, SDL_SCANCODE_LEFT, masked(SDL_SCANCODE_LEFT), "Left");
        map(GLFW_KEY_DOWN, SDL_SCANCODE_DOWN, masked(SDL_SCANCODE_DOWN), "Down");
        map(GLFW_KEY_UP, SDL_SCANCODE_UP, masked(SDL_SCANCODE_UP), "Up");
        map(GLFW_KEY_PAGE_UP, SDL_SCANCODE_PAGEUP, masked(SDL_SCANCODE_PAGEUP), "PageUp");
        map(GLFW_KEY_PAGE_DOWN, SDL_SCANCODE_PAGEDOWN, masked(SDL_SCANCODE_PAGEDOWN), "PageDown");
        map(GLFW_KEY_HOME, SDL_SCANCODE_HOME, masked(SDL_SCANCODE_HOME), "Home");
        map(GLFW_KEY_END, SDL_SCANCODE_END, masked(SDL_SCANCODE_END), "End");
        map(GLFW_KEY_CAPS_LOCK, SDL_SCANCODE_CAPSLOCK, masked(SDL_SCANCODE_CAPSLOCK), "CapsLock");
        map(GLFW_KEY_SCROLL_LOCK, SDL_SCANCODE_SCROLLLOCK, masked(SDL_SCANCODE_SCROLLLOCK), "ScrollLock");
        map(GLFW_KEY_NUM_LOCK, SDL_SCANCODE_NUMLOCKCLEAR, masked(SDL_SCANCODE_NUMLOCKCLEAR), "Numlock");
        map(GLFW_KEY_PRINT_SCREEN, SDL_SCANCODE_PRINTSCREEN, masked(SDL_SCANCODE_PRINTSCREEN), "PrintScreen");
        map(GLFW_KEY_PAUSE, SDL_SCANCODE_PAUSE, masked(SDL_SCANCODE_PAUSE), "Pause");
        map(GLFW_KEY_MENU, SDL_SCANCODE_APPLICATION, masked(SDL_SCANCODE_APPLICATION), "Menu");

        for (int i = 0; i < 12; i++)
            map(GLFW_KEY_F1 + i, SDL_SCANCODE_F1 + i, masked(SDL_SCANCODE_F1 + i), "F" + (i + 1));
        for (int i = 0; i < 12; i++)
            map(GLFW_KEY_F13 + i, SDL_SCANCODE_F13 + i, masked(SDL_SCANCODE_F13 + i), "F" + (i + 13));

        map(GLFW_KEY_KP_0, SDL_SCANCODE_KP_0, masked(SDL_SCANCODE_KP_0), "Keypad 0");
        for (int i = 1; i <= 9; i++)
            map(GLFW_KEY_KP_0 + i, SDL_SCANCODE_KP_1 + (i - 1), masked(SDL_SCANCODE_KP_1 + (i - 1)), "Keypad " + i);
        map(GLFW_KEY_KP_DECIMAL, SDL_SCANCODE_KP_PERIOD, masked(SDL_SCANCODE_KP_PERIOD), "Keypad .");
        map(GLFW_KEY_KP_DIVIDE, SDL_SCANCODE_KP_DIVIDE, masked(SDL_SCANCODE_KP_DIVIDE), "Keypad /");
        map(GLFW_KEY_KP_MULTIPLY, SDL_SCANCODE_KP_MULTIPLY, masked(SDL_SCANCODE_KP_MULTIPLY), "Keypad *");
        map(GLFW_KEY_KP_SUBTRACT, SDL_SCANCODE_KP_MINUS, masked(SDL_SCANCODE_KP_MINUS), "Keypad -");
        map(GLFW_KEY_KP_ADD, SDL_SCANCODE_KP_PLUS, masked(SDL_SCANCODE_KP_PLUS), "Keypad +");
        map(GLFW_KEY_KP_ENTER, SDL_SCANCODE_KP_ENTER, masked(SDL_SCANCODE_KP_ENTER), "Keypad Enter");
        map(GLFW_KEY_KP_EQUAL, SDL_SCANCODE_KP_EQUALS, masked(SDL_SCANCODE_KP_EQUALS), "Keypad =");

        map(GLFW_KEY_LEFT_SHIFT, SDL_SCANCODE_LSHIFT, masked(SDL_SCANCODE_LSHIFT), "Left Shift");
        map(GLFW_KEY_LEFT_CONTROL, SDL_SCANCODE_LCTRL, masked(SDL_SCANCODE_LCTRL), "Left Ctrl");
        map(GLFW_KEY_LEFT_ALT, SDL_SCANCODE_LALT, masked(SDL_SCANCODE_LALT), "Left Alt");
        map(GLFW_KEY_LEFT_SUPER, SDL_SCANCODE_LGUI, masked(SDL_SCANCODE_LGUI), "Left GUI");
        map(GLFW_KEY_RIGHT_SHIFT, SDL_SCANCODE_RSHIFT, masked(SDL_SCANCODE_RSHIFT), "Right Shift");
        map(GLFW_KEY_RIGHT_CONTROL, SDL_SCANCODE_RCTRL, masked(SDL_SCANCODE_RCTRL), "Right Ctrl");
        map(GLFW_KEY_RIGHT_ALT, SDL_SCANCODE_RALT, masked(SDL_SCANCODE_RALT), "Right Alt");
        map(GLFW_KEY_RIGHT_SUPER, SDL_SCANCODE_RGUI, masked(SDL_SCANCODE_RGUI), "Right GUI");
    }

    public static int glfwToScancode(int glfwKey) {
        return glfwKey >= 0 && glfwKey < GLFW_TO_SC.length ? GLFW_TO_SC[glfwKey] : SDL_SCANCODE_UNKNOWN;
    }

    public static int keycode(int scancode) {
        if (scancode <= 0 || scancode >= SC_TO_KEY.length) return SDLK_UNKNOWN;
        int k = SC_TO_KEY[scancode];
        return k != 0 ? k : masked(scancode);
    }

    public static int scancodeFromKey(int keycode) {
        Integer sc = KEY_TO_SC.get(keycode);
        if (sc != null) return sc;
        if ((keycode & SDLK_SCANCODE_MASK) != 0) return keycode & ~SDLK_SCANCODE_MASK;
        return SDL_SCANCODE_UNKNOWN;
    }

    public static String name(int keycode) {
        if (keycode == SDLK_UNKNOWN) return "";
        String n = NAMES.get(keycode);
        if (n != null) return n;
        if ((keycode & SDLK_SCANCODE_MASK) == 0 && keycode > 32 && keycode < 0x110000)
            return new String(Character.toChars(Character.toUpperCase(keycode)));
        return "";
    }

    /** SDL_Keymod bit contributed by a modifier scancode, 0 for other keys */
    public static int modBit(int sc) {
        return switch (sc) {
            case SDL_SCANCODE_LSHIFT -> SDL_KMOD_LSHIFT;
            case SDL_SCANCODE_RSHIFT -> SDL_KMOD_RSHIFT;
            case SDL_SCANCODE_LCTRL -> SDL_KMOD_LCTRL;
            case SDL_SCANCODE_RCTRL -> SDL_KMOD_RCTRL;
            case SDL_SCANCODE_LALT -> SDL_KMOD_LALT;
            case SDL_SCANCODE_RALT -> SDL_KMOD_RALT;
            case SDL_SCANCODE_LGUI -> SDL_KMOD_LGUI;
            case SDL_SCANCODE_RGUI -> SDL_KMOD_RGUI;
            default -> 0;
        };
    }
}
