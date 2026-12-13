#include <jni.h>
#include <stdatomic.h>

/* Successful GLFW and SDL EGL swaps, not display refreshes. Count only while enabled. */
static atomic_uint frames = 0;
static atomic_bool enabled = 0;

void orbit_frame_submitted(void) {
    if (atomic_load_explicit(&enabled, memory_order_relaxed))
        atomic_fetch_add_explicit(&frames, 1, memory_order_relaxed);
}
JNIEXPORT void JNICALL Java_git_artdeell_mojo_game_GameFrameCounter_setEnabled(JNIEnv *env, jclass cls, jboolean value) {
    (void) env; (void) cls;
    atomic_store_explicit(&enabled, value != JNI_FALSE, memory_order_relaxed);
    atomic_store_explicit(&frames, 0, memory_order_relaxed);
}
JNIEXPORT jint JNICALL Java_git_artdeell_mojo_game_GameFrameCounter_takeFrames(JNIEnv *env, jclass cls) {
    (void) env; (void) cls;
    return (jint) atomic_exchange_explicit(&frames, 0, memory_order_relaxed);
}
