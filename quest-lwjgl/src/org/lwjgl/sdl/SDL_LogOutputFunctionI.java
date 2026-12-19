package org.lwjgl.sdl;

import org.lwjgl.system.CallbackI;
import org.lwjgl.system.libffi.FFICIF;

import static org.lwjgl.system.APIUtil.apiCreateCIF;
import static org.lwjgl.system.MemoryUtil.memGetAddress;
import static org.lwjgl.system.MemoryUtil.memGetInt;
import static org.lwjgl.system.libffi.LibFFI.*;

/**
 * MineQuest: LWJGL 3.4's {@code SDL_LogOutputFunctionI} rewritten in the LWJGL 3.3.3 callback style
 * (libffi {@link FFICIF}), because the Quest's LWJGL core is 3.3.3 and has no {@code Callback.Descriptor}.
 * Minecraft 26.3+ creates one of these at startup (SdlDebug); the SDL3 bridge never calls it back.
 *
 * <pre><code>void (*SDL_LogOutputFunction)(void *userdata, int category, SDL_LogPriority priority, char const *message)</code></pre>
 */
@FunctionalInterface
public interface SDL_LogOutputFunctionI extends CallbackI {

    FFICIF CIF = apiCreateCIF(
        FFI_DEFAULT_ABI,
        ffi_type_void,
        ffi_type_pointer, ffi_type_sint32, ffi_type_sint32, ffi_type_pointer
    );

    @Override
    default FFICIF getCallInterface() { return CIF; }

    @Override
    default void callback(long ret, long args) {
        invoke(
            memGetAddress(memGetAddress(args)),
            memGetInt(memGetAddress(args + POINTER_SIZE)),
            memGetInt(memGetAddress(args + 2L * POINTER_SIZE)),
            memGetAddress(memGetAddress(args + 3L * POINTER_SIZE))
        );
    }

    /** Same signature as LWJGL 3.4 (this is the method Minecraft's lambda implements). */
    void invoke(long userdata, int category, int priority, long message);
}
