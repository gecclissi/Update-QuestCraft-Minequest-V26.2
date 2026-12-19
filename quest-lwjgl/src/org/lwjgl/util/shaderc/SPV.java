package org.lwjgl.util.shaderc;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.APIUtil;

import java.nio.IntBuffer;

import static org.lwjgl.system.JNI.*;
import static org.lwjgl.system.MemoryUtil.*;

/**
 * MineQuest: the subset of LWJGL 3.4's {@code org.lwjgl.util.shaderc.SPV} (SPIRV-Tools C API) that
 * Minecraft 26.4+ calls (its PipelineValidator), written for the LWJGL 3.3.3 core that Pojlib ships
 * on the Quest (3.3.3 has no SPV class). SPIRV-Tools is linked into MineQuest's libshaderc.so, so the
 * functions are looked up in {@link Shaderc#getLibrary()}.
 */
public class SPV {

    // spv_target_env values used with spvContextCreate (same numbers as SPIRV-Tools / LWJGL 3.4)
    public static final int
        SPV_ENV_UNIVERSAL_1_0 = 0,
        SPV_ENV_VULKAN_1_0 = 1,
        SPV_ENV_UNIVERSAL_1_1 = 2,
        SPV_ENV_OPENCL_2_1 = 3,
        SPV_ENV_OPENCL_2_2 = 4,
        SPV_ENV_OPENGL_4_0 = 5,
        SPV_ENV_OPENGL_4_1 = 6,
        SPV_ENV_OPENGL_4_2 = 7,
        SPV_ENV_OPENGL_4_3 = 8,
        SPV_ENV_OPENGL_4_5 = 9,
        SPV_ENV_UNIVERSAL_1_2 = 10,
        SPV_ENV_UNIVERSAL_1_3 = 18,
        SPV_ENV_VULKAN_1_1 = 19,
        SPV_ENV_UNIVERSAL_1_4 = 21,
        SPV_ENV_UNIVERSAL_1_5 = 23,
        SPV_ENV_VULKAN_1_2 = 24,
        SPV_ENV_UNIVERSAL_1_6 = 25,
        SPV_ENV_VULKAN_1_3 = 26;

    public static final int SPV_SUCCESS = 0;

    protected SPV() {
        throw new UnsupportedOperationException();
    }

    /** Function addresses, resolved on first use from MineQuest's libshaderc.so. */
    public static final class Functions {
        private Functions() {}

        public static final long
            ContextCreate = APIUtil.apiGetFunctionAddress(Shaderc.getLibrary(), "spvContextCreate"),
            ContextDestroy = APIUtil.apiGetFunctionAddress(Shaderc.getLibrary(), "spvContextDestroy"),
            ValidateBinary = APIUtil.apiGetFunctionAddress(Shaderc.getLibrary(), "spvValidateBinary");
    }

    /** {@code spv_context spvContextCreate(spv_target_env env)} */
    public static long spvContextCreate(int env) {
        return invokeP(env, Functions.ContextCreate);
    }

    /** {@code void spvContextDestroy(spv_context context)} */
    public static void spvContextDestroy(long context) {
        invokePV(context, Functions.ContextDestroy);
    }

    /** {@code spv_result_t spvValidateBinary(spv_const_context, const uint32_t* words, size_t num_words, spv_diagnostic* diagnostic)} */
    public static int nspvValidateBinary(long context, long words, long num_words, long diagnostic) {
        return invokePPNPI(context, words, num_words, diagnostic, Functions.ValidateBinary);
    }

    public static int spvValidateBinary(long context, IntBuffer binary, PointerBuffer diagnostic) {
        return nspvValidateBinary(context, memAddress(binary), binary.remaining(), memAddressSafe(diagnostic));
    }
}
