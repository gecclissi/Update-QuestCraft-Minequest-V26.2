package minequest.sdlbridge;

import org.lwjgl.glfw.*;
import org.lwjgl.sdl.*;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.sdl.SDLEvents.*;
import static org.lwjgl.sdl.SDLKeycode.*;
import static org.lwjgl.sdl.SDLScancode.*;
import static org.lwjgl.system.MemoryUtil.*;

/**
 * MineQuest SDL3 -> GLFW bridge: shared state.
 *
 * Minecraft 26.3+ talks to SDL3 (org.lwjgl.sdl). On the Quest, Pojlib only provides an
 * emulated GLFW, so the org.lwjgl.sdl function classes are replaced by ones that call
 * GLFW and translate GLFW callbacks into SDL events. On a desktop JVM the same code runs
 * on real GLFW, which is how the bridge is tested on a PC.
 *
 * Single window, single display, single keyboard/mouse - which is all Minecraft uses.
 */
public final class Bridge {
    private Bridge() {}

    public static final boolean DEBUG = Boolean.getBoolean("minequest.sdlbridge.debug");

    public static void log(String s) {
        if (DEBUG) System.err.println("[SDL-bridge] " + s);
    }

    // ---------------------------------------------------------------- errors
    private static String lastError = "";

    public static String getError() { return lastError; }

    public static boolean fail(String msg) {
        lastError = msg;
        log("error: " + msg);
        return false;
    }

    // ---------------------------------------------------------------- time
    private static final long T0 = System.nanoTime();

    public static long ticksNS() { return System.nanoTime() - T0; }

    // ---------------------------------------------------------------- hints / GL attributes
    public static final Map<String, String> hints = new HashMap<>();
    public static final Map<Integer, Integer> glAttribs = new HashMap<>();

    // ---------------------------------------------------------------- window
    /*
     * SDL decouples GL contexts from windows: Minecraft 26.3 creates a hidden window, makes
     * the GL context on it, then creates the visible game window and makes that context
     * current on it. GLFW ties one context to one window (and Pojlib emulates exactly one
     * window), so the bridge keeps ONE real GLFW window and hands out SDL window handles
     * that are aliases of it. The visible alias drives the real window's size/title/visibility.
     */
    public static final int WINDOW_ID = 1;
    public static final int DISPLAY_ID = 1;
    public static long window;            // the single real GLFW window
    /** what an SDL window asked for; applied to the real window when that SDL window is shown */
    public static final class Alias {
        public final long flags;
        public int w, h;
        public String title;

        Alias(long flags, int w, int h, String title) {
            this.flags = flags; this.w = w; this.h = h; this.title = title;
        }
    }

    /** SDL handle -> alias info */
    public static final Map<Long, Alias> aliases = new HashMap<>();
    /** handle reported for events (the most recent visible SDL window) */
    public static long eventWindow;
    private static long nextHandle = 0x5D1_0000L;

    public static long newAlias(long flags, int w, int h, CharSequence title) {
        long handle = nextHandle += 0x10;
        aliases.put(handle, new Alias(flags, w, h, title == null ? "" : title.toString()));
        if (eventWindow == NULL || (flags & SDLVideo.SDL_WINDOW_HIDDEN) == 0) eventWindow = handle;
        return handle;
    }

    /** make the real window look like SDL window {@code handle} and show it */
    public static void showAlias(long handle) {
        Alias a = aliases.get(handle);
        if (a == null || window == NULL) return;
        glfwSetWindowTitle(window, a.title);
        glfwSetWindowAttrib(window, GLFW_RESIZABLE, (a.flags & SDLVideo.SDL_WINDOW_RESIZABLE) != 0 ? 1 : 0);
        glfwSetWindowAttrib(window, GLFW_DECORATED, (a.flags & SDLVideo.SDL_WINDOW_BORDERLESS) != 0 ? 0 : 1);
        if (a.w > 0 && a.h > 0) glfwSetWindowSize(window, a.w, a.h);
        windowedW = a.w;
        windowedH = a.h;
        glfwShowWindow(window);
        eventWindow = handle;
    }

    /** SDL window handle -> real GLFW window (unknown handles are passed through unchanged) */
    public static long real(long sdlWindow) {
        return sdlWindow != NULL && aliases.containsKey(sdlWindow) ? window : sdlWindow;
    }

    /** @return true when the last alias is gone and the real window should be destroyed */
    public static boolean removeAlias(long h) {
        aliases.remove(h);
        if (eventWindow == h) eventWindow = aliases.isEmpty() ? NULL : aliases.keySet().iterator().next();
        return aliases.isEmpty();
    }
    public static boolean fullscreen;
    public static boolean relativeMouse;
    public static boolean textInput;
    public static int windowedX, windowedY, windowedW, windowedH;
    public static int minW = GLFW_DONT_CARE, minH = GLFW_DONT_CARE, maxW = GLFW_DONT_CARE, maxH = GLFW_DONT_CARE;

    // ---------------------------------------------------------------- event queue
    private static final ArrayDeque<ByteBuffer> queue = new ArrayDeque<>();
    /** native strings referenced by events already handed out; freed on the next pump */
    private static final List<ByteBuffer> deliveredStrings = new ArrayList<>();
    private static final List<ByteBuffer> pendingStrings = new ArrayList<>();
    private static final Map<ByteBuffer, ByteBuffer> eventStrings = new HashMap<>();

    private static ByteBuffer newEvent(int type) {
        ByteBuffer b = ByteBuffer.allocateDirect(SDL_Event.SIZEOF);
        long a = memAddress(b);
        SDL_CommonEvent.ntype(a, type);
        SDL_CommonEvent.ntimestamp(a, ticksNS());
        return b;
    }

    private static void push(ByteBuffer e) {
        synchronized (queue) { queue.add(e); }
    }

    public static void pump() {
        synchronized (queue) {
            for (ByteBuffer s : deliveredStrings) memFree(s);
            deliveredStrings.clear();
        }
        if (window != 0) glfwPollEvents();
    }

    /** SDL_PollEvent semantics: pump when empty, copy the next event into {@code dst}. */
    public static boolean poll(long dst) {
        // pump outside the lock: GLFW dispatches callbacks that call push()
        boolean empty;
        synchronized (queue) { empty = queue.isEmpty(); }
        if (empty) pump();
        synchronized (queue) {
            ByteBuffer e = queue.poll();
            if (e == null) return false;
            ByteBuffer s = eventStrings.remove(e);
            if (s != null) deliveredStrings.add(s);
            if (dst != NULL) memCopy(memAddress(e), dst, SDL_Event.SIZEOF);
            return true;
        }
    }

    public static void flush(int minType, int maxType) {
        synchronized (queue) {
            queue.removeIf(e -> {
                int t = SDL_CommonEvent.ntype(memAddress(e));
                if (t < minType || t > maxType) return false;
                ByteBuffer s = eventStrings.remove(e);
                if (s != null) memFree(s);
                return true;
            });
        }
    }

    private static ByteBuffer withString(ByteBuffer e, String text) {
        ByteBuffer s = memUTF8(text);
        synchronized (queue) { eventStrings.put(e, s); }
        return s;
    }

    // ---------------------------------------------------------------- keyboard state
    public static final ByteBuffer keyboardState = memCalloc(SDL_SCANCODE_COUNT);
    public static int modState;

    // ---------------------------------------------------------------- mouse state
    public static double mouseX, mouseY;
    public static int buttonMask;
    private static boolean haveMousePos;

    // ---------------------------------------------------------------- callbacks
    public static void installCallbacks(long w) {
        glfwSetKeyCallback(w, (win, key, sc, action, mods) -> onKey(key, action, mods));
        glfwSetCharCallback(w, (win, cp) -> onChar(cp));
        glfwSetCursorPosCallback(w, (win, x, y) -> onCursor(x, y));
        glfwSetMouseButtonCallback(w, (win, button, action, mods) -> onButton(button, action));
        glfwSetScrollCallback(w, (win, dx, dy) -> onScroll(dx, dy));
        glfwSetWindowSizeCallback(w, (win, ww, hh) -> windowEvent(SDL_EVENT_WINDOW_RESIZED, ww, hh));
        glfwSetFramebufferSizeCallback(w, (win, ww, hh) -> windowEvent(SDL_EVENT_WINDOW_PIXEL_SIZE_CHANGED, ww, hh));
        glfwSetWindowPosCallback(w, (win, x, y) -> windowEvent(SDL_EVENT_WINDOW_MOVED, x, y));
        glfwSetWindowFocusCallback(w, (win, focused) ->
            windowEvent(focused ? SDL_EVENT_WINDOW_FOCUS_GAINED : SDL_EVENT_WINDOW_FOCUS_LOST, 0, 0));
        glfwSetWindowIconifyCallback(w, (win, iconified) ->
            windowEvent(iconified ? SDL_EVENT_WINDOW_MINIMIZED : SDL_EVENT_WINDOW_RESTORED, 0, 0));
        glfwSetWindowMaximizeCallback(w, (win, maximized) ->
            windowEvent(maximized ? SDL_EVENT_WINDOW_MAXIMIZED : SDL_EVENT_WINDOW_RESTORED, 0, 0));
        glfwSetWindowCloseCallback(w, win -> {
            glfwSetWindowShouldClose(win, false); // SDL leaves closing to the app
            windowEvent(SDL_EVENT_WINDOW_CLOSE_REQUESTED, 0, 0);
            push(newEvent(SDL_EVENT_QUIT));
        });
        glfwSetCursorEnterCallback(w, (win, entered) ->
            windowEvent(entered ? SDL_EVENT_WINDOW_MOUSE_ENTER : SDL_EVENT_WINDOW_MOUSE_LEAVE, 0, 0));
        glfwSetDropCallback(w, (win, count, names) -> onDrop(count, names));
    }

    private static void windowEvent(int type, int d1, int d2) {
        ByteBuffer e = newEvent(type);
        long a = memAddress(e);
        SDL_WindowEvent.nwindowID(a, WINDOW_ID);
        SDL_WindowEvent.ndata1(a, d1);
        SDL_WindowEvent.ndata2(a, d2);
        push(e);
    }

    private static void onKey(int key, int action, int mods) {
        int sc = Keys.glfwToScancode(key);
        if (sc == SDL_SCANCODE_UNKNOWN) return;
        boolean down = action != GLFW_RELEASE;
        keyboardState.put(sc, (byte) (down ? 1 : 0));
        int bit = Keys.modBit(sc);
        if (bit != 0) modState = down ? (modState | bit) : (modState & ~bit);
        modState = (mods & GLFW_MOD_CAPS_LOCK) != 0 ? modState | SDL_KMOD_CAPS : modState & ~SDL_KMOD_CAPS;
        modState = (mods & GLFW_MOD_NUM_LOCK) != 0 ? modState | SDL_KMOD_NUM : modState & ~SDL_KMOD_NUM;

        ByteBuffer e = newEvent(down ? SDL_EVENT_KEY_DOWN : SDL_EVENT_KEY_UP);
        long a = memAddress(e);
        SDL_KeyboardEvent.nwindowID(a, WINDOW_ID);
        SDL_KeyboardEvent.nwhich(a, 1);
        SDL_KeyboardEvent.nscancode(a, sc);
        SDL_KeyboardEvent.nkey(a, Keys.keycode(sc));
        SDL_KeyboardEvent.nmod(a, (short) modState);
        SDL_KeyboardEvent.nraw(a, (short) key);
        SDL_KeyboardEvent.ndown(a, down);
        SDL_KeyboardEvent.nrepeat(a, action == GLFW_REPEAT);
        push(e);
    }

    private static void onChar(int codepoint) {
        if (!textInput) return;
        ByteBuffer e = newEvent(SDL_EVENT_TEXT_INPUT);
        long a = memAddress(e);
        SDL_TextInputEvent.nwindowID(a, WINDOW_ID);
        SDL_TextInputEvent.ntext(a, withString(e, new String(Character.toChars(codepoint))));
        push(e);
    }

    private static void onCursor(double x, double y) {
        float dx = haveMousePos ? (float) (x - mouseX) : 0f;
        float dy = haveMousePos ? (float) (y - mouseY) : 0f;
        mouseX = x;
        mouseY = y;
        haveMousePos = true;
        ByteBuffer e = newEvent(SDL_EVENT_MOUSE_MOTION);
        long a = memAddress(e);
        SDL_MouseMotionEvent.nwindowID(a, WINDOW_ID);
        SDL_MouseMotionEvent.nwhich(a, 1);
        SDL_MouseMotionEvent.nstate(a, buttonMask);
        SDL_MouseMotionEvent.nx(a, (float) x);
        SDL_MouseMotionEvent.ny(a, (float) y);
        SDL_MouseMotionEvent.nxrel(a, dx);
        SDL_MouseMotionEvent.nyrel(a, dy);
        push(e);
    }

    /** GLFW 0=left 1=right 2=middle 3,4=extra -> SDL 1=left 2=middle 3=right 4,5=X1,X2 */
    public static int sdlButton(int glfwButton) {
        return switch (glfwButton) {
            case GLFW_MOUSE_BUTTON_LEFT -> SDLMouse.SDL_BUTTON_LEFT;
            case GLFW_MOUSE_BUTTON_RIGHT -> SDLMouse.SDL_BUTTON_RIGHT;
            case GLFW_MOUSE_BUTTON_MIDDLE -> SDLMouse.SDL_BUTTON_MIDDLE;
            default -> glfwButton + 1;
        };
    }

    private static void onButton(int glfwButton, int action) {
        int b = sdlButton(glfwButton);
        boolean down = action != GLFW_RELEASE;
        int mask = 1 << (b - 1);
        buttonMask = down ? buttonMask | mask : buttonMask & ~mask;
        ByteBuffer e = newEvent(down ? SDL_EVENT_MOUSE_BUTTON_DOWN : SDL_EVENT_MOUSE_BUTTON_UP);
        long a = memAddress(e);
        SDL_MouseButtonEvent.nwindowID(a, WINDOW_ID);
        SDL_MouseButtonEvent.nwhich(a, 1);
        SDL_MouseButtonEvent.nbutton(a, (byte) b);
        SDL_MouseButtonEvent.ndown(a, down);
        SDL_MouseButtonEvent.nclicks(a, (byte) 1);
        SDL_MouseButtonEvent.nx(a, (float) mouseX);
        SDL_MouseButtonEvent.ny(a, (float) mouseY);
        push(e);
    }

    private static void onScroll(double dx, double dy) {
        ByteBuffer e = newEvent(SDL_EVENT_MOUSE_WHEEL);
        long a = memAddress(e);
        SDL_MouseWheelEvent.nwindowID(a, WINDOW_ID);
        SDL_MouseWheelEvent.nwhich(a, 1);
        SDL_MouseWheelEvent.nx(a, (float) dx);
        SDL_MouseWheelEvent.ny(a, (float) dy);
        SDL_MouseWheelEvent.ndirection(a, SDLMouse.SDL_MOUSEWHEEL_NORMAL);
        SDL_MouseWheelEvent.nmouse_x(a, (float) mouseX);
        SDL_MouseWheelEvent.nmouse_y(a, (float) mouseY);
        SDL_MouseWheelEvent.ninteger_x(a, (int) dx);
        SDL_MouseWheelEvent.ninteger_y(a, (int) dy);
        push(e);
    }

    private static void onDrop(int count, long names) {
        push(dropEvent(SDL_EVENT_DROP_BEGIN, null));
        for (int i = 0; i < count; i++) push(dropEvent(SDL_EVENT_DROP_FILE, GLFWDropCallback.getName(names, i)));
        push(dropEvent(SDL_EVENT_DROP_COMPLETE, null));
    }

    private static ByteBuffer dropEvent(int type, String data) {
        ByteBuffer e = newEvent(type);
        long a = memAddress(e);
        SDL_DropEvent.nwindowID(a, WINDOW_ID);
        SDL_DropEvent.nx(a, (float) mouseX);
        SDL_DropEvent.ny(a, (float) mouseY);
        if (data != null) SDL_DropEvent.ndata(a, withString(e, data));
        return e;
    }

    // ---------------------------------------------------------------- displays
    private static SDL_DisplayMode current, desktop, fullscreenMode;
    private static final Map<Integer, SDL_PixelFormatDetails> formats = new HashMap<>();
    public static final int PIXEL_FORMAT = SDLPixels.SDL_PIXELFORMAT_XRGB8888;

    public static long monitor() {
        long m = glfwGetPrimaryMonitor();
        return m;
    }

    static void fillMode(SDL_DisplayMode m, int w, int h, int hz) { fillModeAt(m.address(), w, h, hz); }

    public static void fillModeAt(long a, int w, int h, int hz) {
        memPutInt(a + SDL_DisplayMode.DISPLAYID, DISPLAY_ID);
        SDL_DisplayMode.nformat(a, PIXEL_FORMAT);
        SDL_DisplayMode.nw(a, w);
        SDL_DisplayMode.nh(a, h);
        SDL_DisplayMode.npixel_density(a, 1f);
        SDL_DisplayMode.nrefresh_rate(a, hz);
        SDL_DisplayMode.nrefresh_rate_numerator(a, hz);
        SDL_DisplayMode.nrefresh_rate_denominator(a, 1);
    }

    /** current video mode of the primary monitor, with sane fallbacks for emulated GLFW */
    public static int[] videoMode() {
        long m = monitor();
        if (m != NULL) {
            GLFWVidMode vm = glfwGetVideoMode(m);
            if (vm != null && vm.width() > 0) return new int[]{vm.width(), vm.height(), Math.max(vm.refreshRate(), 1)};
        }
        if (window != NULL) {
            int[] w = new int[1], h = new int[1];
            glfwGetFramebufferSize(window, w, h);
            if (w[0] > 0) return new int[]{w[0], h[0], 60};
        }
        return new int[]{1920, 1080, 60};
    }

    public static SDL_DisplayMode currentMode() {
        if (current == null) current = SDL_DisplayMode.calloc();
        int[] v = videoMode();
        fillMode(current, v[0], v[1], v[2]);
        return current;
    }

    public static SDL_DisplayMode desktopMode() {
        if (desktop == null) desktop = SDL_DisplayMode.calloc();
        int[] v = videoMode();
        fillMode(desktop, v[0], v[1], v[2]);
        return desktop;
    }

    public static SDL_DisplayMode getFullscreenMode() { return fullscreenMode; }

    public static void setFullscreenMode(SDL_DisplayMode m) {
        if (m == null) { fullscreenMode = null; return; }
        if (fullscreenMode == null) fullscreenMode = SDL_DisplayMode.calloc();
        memCopy(m.address(), fullscreenMode.address(), SDL_DisplayMode.SIZEOF);
    }

    public static SDL_PixelFormatDetails formatDetails(int format) {
        return formats.computeIfAbsent(format, f -> {
            // read-only struct in LWJGL (no calloc): allocate the memory ourselves, kept for the process lifetime
            SDL_PixelFormatDetails d = SDL_PixelFormatDetails.create(nmemCalloc(1, SDL_PixelFormatDetails.SIZEOF));
            long a = d.address();
            memPutInt(a + SDL_PixelFormatDetails.FORMAT, f);
            memPutByte(a + SDL_PixelFormatDetails.BITS_PER_PIXEL, (byte) 32);
            memPutByte(a + SDL_PixelFormatDetails.BYTES_PER_PIXEL, (byte) 4);
            memPutByte(a + SDL_PixelFormatDetails.RBITS, (byte) 8);
            memPutByte(a + SDL_PixelFormatDetails.GBITS, (byte) 8);
            memPutByte(a + SDL_PixelFormatDetails.BBITS, (byte) 8);
            boolean alpha = f == SDLPixels.SDL_PIXELFORMAT_ARGB8888 || f == SDLPixels.SDL_PIXELFORMAT_RGBA8888
                || f == SDLPixels.SDL_PIXELFORMAT_ABGR8888 || f == SDLPixels.SDL_PIXELFORMAT_BGRA8888;
            memPutByte(a + SDL_PixelFormatDetails.ABITS, (byte) (alpha ? 8 : 0));
            return d;
        });
    }

    // ---------------------------------------------------------------- OpenGL loader
    /*
     * The bridge's own GL loader, independent from org.lwjgl.opengl.GL's global provider:
     * Minecraft 26.4+ installs SDL_GL_GetProcAddress itself as LWJGL's provider, so asking
     * LWJGL from inside SDL_GL_GetProcAddress would recurse forever. Same library choice as
     * LWJGL/Pojlib's GL.create(): honours -Dorg.lwjgl.opengl.libname (MobileGlues on the Quest).
     */
    private static org.lwjgl.system.SharedLibrary glLib;
    private static long glGetProc; // wglGetProcAddress / glXGetProcAddressARB, if exported
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");

    public static synchronized boolean loadGL(String path) {
        if (glLib != null) return true;
        try {
            if (path != null) {
                glLib = org.lwjgl.system.Library.loadNative(Bridge.class, "org.lwjgl.opengl", path);
            } else if (WINDOWS) {
                glLib = org.lwjgl.system.Library.loadNative(Bridge.class, "org.lwjgl.opengl",
                    org.lwjgl.system.Configuration.OPENGL_LIBRARY_NAME, "opengl32");
            } else {
                glLib = org.lwjgl.system.Library.loadNative(Bridge.class, "org.lwjgl.opengl",
                    org.lwjgl.system.Configuration.OPENGL_LIBRARY_NAME, "libGLX.so.0", "libGL.so.1", "libGL.so");
            }
            glGetProc = glLib.getFunctionAddress(WINDOWS ? "wglGetProcAddress" : "glXGetProcAddressARB");
            if (glGetProc == NULL && !WINDOWS) glGetProc = glLib.getFunctionAddress("glXGetProcAddress");
            log("GL library: " + glLib.getName() + " (getProc=" + (glGetProc != NULL) + ")");
            return true;
        } catch (Throwable t) {
            return fail("cannot load the OpenGL library: " + t);
        }
    }

    public static long glProc(CharSequence name) {
        if (glLib == null && !loadGL(null)) return NULL;
        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush()) {
            ByteBuffer n = stack.ASCII(name);
            long a = NULL;
            if (glGetProc != NULL) {
                a = org.lwjgl.system.JNI.invokePP(memAddress(n), glGetProc);
                // wglGetProcAddress signals failure with 0, 1, 2, 3 or -1
                if (WINDOWS && a >= -1 && a <= 3) a = NULL;
            }
            if (a == NULL) a = glLib.getFunctionAddress(n);
            return a;
        }
    }

    // ---------------------------------------------------------------- cursors
    /** sentinel for SDL_GetDefaultCursor(): maps to glfwSetCursor(window, NULL) */
    public static final long DEFAULT_CURSOR = 1L;

    static {
        if (DEBUG) log("loaded (" + Bridge.class.getName() + ")");
        MemoryUtil.memSet(keyboardState, 0);
    }
}
