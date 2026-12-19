package org.lwjgl.sdl;

import org.lwjgl.system.Callback;

import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * MineQuest: LWJGL 3.4's {@code SDL_LogOutputFunction} in the LWJGL 3.3.3 callback style, for the
 * Quest's LWJGL 3.3.3 core (see {@link SDL_LogOutputFunctionI}).
 */
public abstract class SDL_LogOutputFunction extends Callback implements SDL_LogOutputFunctionI {

    /** Wraps an existing native function pointer (or returns the Java callback it belongs to). */
    public static SDL_LogOutputFunction create(long functionPointer) {
        SDL_LogOutputFunctionI instance = Callback.get(functionPointer);
        return instance instanceof SDL_LogOutputFunction
            ? (SDL_LogOutputFunction) instance
            : new Container(functionPointer, instance);
    }

    public static SDL_LogOutputFunction createSafe(long functionPointer) {
        return functionPointer == NULL ? null : create(functionPointer);
    }

    /** Creates a native callback for {@code instance} (what Minecraft 26.3+ calls). */
    public static SDL_LogOutputFunction create(SDL_LogOutputFunctionI instance) {
        return instance instanceof SDL_LogOutputFunction
            ? (SDL_LogOutputFunction) instance
            : new Container(instance.address(), instance);
    }

    protected SDL_LogOutputFunction() {
        super(CIF);
    }

    SDL_LogOutputFunction(long functionPointer) {
        super(functionPointer);
    }

    private static final class Container extends SDL_LogOutputFunction {

        private final SDL_LogOutputFunctionI delegate;

        Container(long functionPointer, SDL_LogOutputFunctionI delegate) {
            super(functionPointer);
            this.delegate = delegate;
        }

        @Override
        public void invoke(long userdata, int category, int priority, long message) {
            delegate.invoke(userdata, category, priority, message);
        }
    }
}
