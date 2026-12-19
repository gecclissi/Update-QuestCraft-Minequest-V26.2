# MineQuest: one self-contained libshaderc.so (shaderc + glslang + SPIRV-Tools) for LWJGL's
# org.lwjgl.util.shaderc on the Quest (arm64-v8a, Android).
MQ_JNI := $(call my-dir)
include $(MQ_JNI)/../shaderc/Android.mk

LOCAL_PATH := $(MQ_JNI)
include $(CLEAR_VARS)
LOCAL_MODULE := shaderc_quest
LOCAL_MODULE_FILENAME := libshaderc
LOCAL_SRC_FILES := empty.cc
LOCAL_WHOLE_STATIC_LIBRARIES := shaderc shaderc_util SPIRV-Tools-opt SPIRV-Tools glslang OSDependent OGLCompiler SPIRV HLSL
LOCAL_LDLIBS := -latomic
LOCAL_LDFLAGS := -Wl,--exclude-libs,libc++_static.a -Wl,--exclude-libs,libc++abi.a -Wl,-z,max-page-size=16384
include $(BUILD_SHARED_LIBRARY)
