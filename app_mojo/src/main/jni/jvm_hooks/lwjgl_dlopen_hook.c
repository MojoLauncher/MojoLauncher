//
// Created by maks on 06.01.2025.
//

#include "jvm_hooks.h"

#include <android/api-level.h>

#include <dlfcn.h>
#include <string.h>
#include <stdlib.h>
#include <stdio.h>

#define TAG __FILE_NAME__
#include <log.h>

#include <mojoexec.h>

// Defined in mojoexec so both the EGL and plugin libraries use its namespace.
extern void *mojoexec_load_renderer_dependency(const char *path);
extern void mojoexec_set_renderer_gl(void *handle);
extern void mojoexec_set_prepared_renderer_gl(void *handle);

// Plugin GL may be separate from EGL. Keep handles loaded for the life of the game process.
static void* plugin_gl_handle = NULL;
static _Thread_local char renderer_load_error[1024];

static void* open_plugin_library(JNIEnv *env, jstring path) {
    if (!path) return NULL;
    const char* name = (*env)->GetStringUTFChars(env, path, NULL);
    if (!name) return NULL;
    // Bundled libraries are in the app's own native directory, so first load
    // them in the Android app namespace (same namespace as the system EGL).
    // Creating the optional bypass namespace fails on some phones/Android versions.
    renderer_load_error[0] = '\0';
    dlerror();
    void* handle = dlopen(name, RTLD_NOW | RTLD_LOCAL);
    if (!handle) {
        const char* reason = dlerror();
        snprintf(renderer_load_error, sizeof(renderer_load_error), "%s", reason ? reason : "unknown error");
        LOGE("Bundled renderer app-namespace dlopen failed: %s", renderer_load_error);
        handle = mojoexec_load_renderer_dependency(name);
        if (!handle) LOGE("Bundled renderer bypass-namespace dlopen failed: %s", dlerror());
    }
    (*env)->ReleaseStringUTFChars(env, path, name);
    return handle;
}

// External APK libraries and their dependencies must share the renderer EGL namespace.
static void* open_renderer_namespace(JNIEnv* env, jstring path) {
    if (!path) return NULL;
    const char* name = (*env)->GetStringUTFChars(env, path, NULL);
    if (!name) return NULL;
    void* result = mojoexec_load_renderer_dependency(name);
    (*env)->ReleaseStringUTFChars(env, path, name);
    return result;
}
JNIEXPORT jboolean JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_loadDependencyInNamespace(JNIEnv* env, jclass cls, jstring path) {
    (void)cls;
    return open_renderer_namespace(env, path) != NULL;
}
JNIEXPORT jboolean JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_setGlLibraryInNamespace(JNIEnv* env, jclass cls, jstring path) {
    (void)cls;
    plugin_gl_handle = open_renderer_namespace(env, path);
    mojoexec_set_renderer_gl(plugin_gl_handle);
    return plugin_gl_handle != NULL;
}
JNIEXPORT jboolean JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_setGlLibrary(JNIEnv* env, jclass cls, jstring path) {
    (void)cls;
    plugin_gl_handle = open_plugin_library(env, path);
    mojoexec_set_renderer_gl(plugin_gl_handle);
    return plugin_gl_handle != NULL;
}
// Acquire from MojoExec rather than independently dlopening the path. This
// preserves the exact namespace and provider used by the EGL context.
JNIEXPORT jboolean JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_usePreparedEglForGl(JNIEnv* env, jclass cls) {
    (void)env; (void)cls;
    plugin_gl_handle = mojoexec_acq_egl_handle();
    mojoexec_set_prepared_renderer_gl(plugin_gl_handle);
    return plugin_gl_handle != NULL;
}
JNIEXPORT jstring JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_lastLoadError(JNIEnv* env, jclass cls) {
    (void)cls;
    return (*env)->NewStringUTF(env, renderer_load_error);
}
JNIEXPORT void JNICALL Java_git_artdeell_mojo_game_renderer_RendererNative_clearGlLibrary(JNIEnv* env, jclass cls) {
    (void)env; (void)cls;
    plugin_gl_handle = NULL;
    mojoexec_set_renderer_gl(NULL);
}

/**
 * Basically a verbatim implementation of ndlopen(), found at
 * https://github.com/PojavLauncherTeam/lwjgl3/blob/3.3.1/modules/lwjgl/core/src/generated/c/linux/org_lwjgl_system_linux_DynamicLinkLoader.c#L11
 * but with our own additions for stuff like vulkanmod.
 */
static jlong ndlopen_bugfix(__attribute__((unused)) JNIEnv *env,
                     __attribute__((unused)) jclass class,
                     jlong filename_ptr,
                     jint jmode) {
    const char* filename = (const char*) filename_ptr;

    // Oveeride vulkan loading to let us load vulkan ourselves
    if(strstr(filename, "libvulkan.so") == filename) {
        printf("LWJGL linkerhook: replacing load for libvulkan.so with custom driver\n");
        return (jlong) mojoexec_acq_vulkan_handle();
    }
    // Load renderer using egl_acquire
    if(strstr(filename, "libGLMojo.so") == filename) {
        printf("LWJGL linkerhook: replacing OpenGL with renderspec driver\n");
        if (plugin_gl_handle) return (jlong) plugin_gl_handle;
        return (jlong) mojoexec_acq_egl_handle();
    }

    // This hook also serves the task of mitigating a bug: the idea is that since, on Android 10 and
    // earlier, the linker doesn't really do namespace nesting.
    // It is not a problem as most of the libraries are in the launcher path, but when you try to run
    // VulkanMod which loads shaderc outside of the default jni libs directory through this method,
    // it can't load it because the path is not in the allowed paths for the anonymous namesapce.
    // This method fixes the issue by being in libpojavexec, and thus being in the classloader namespace

    int mode = (int)jmode;
    return (jlong) dlopen(filename, mode);
}

/**
 * Install the LWJGL dlopen hook. This allows us to mitigate linker bugs and add custom library overrides.
 */
void installLwjglDlopenHook(JNIEnv *env) {
    LOGI("Installing LWJGL dlopen() hook");
    jclass dynamicLinkLoader = (*env)->FindClass(env, "org/lwjgl/system/linux/DynamicLinkLoader");
    if(dynamicLinkLoader == NULL) {
        LOGE("Failed to find the target class");
        (*env)->ExceptionClear(env);
        return;
    }
    JNINativeMethod ndlopenMethod[] = {
            {"ndlopen", "(JI)J", &ndlopen_bugfix}
    };
    if((*env)->RegisterNatives(env, dynamicLinkLoader, ndlopenMethod, 1) != 0) {
        LOGE("Failed to register the hooked method");
        (*env)->ExceptionClear(env);
    }
}