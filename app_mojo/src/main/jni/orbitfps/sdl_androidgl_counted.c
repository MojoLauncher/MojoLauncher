/* Wrap the pinned MojoSDL Android GLES swap without editing the submodule.
 * A successful swap is a submitted frame, not a display-refresh measurement. */
#define Android_GLES_SwapWindow orbit_original_Android_GLES_SwapWindow
#include "../sdl/src/video/android/SDL_androidgl.c"
#undef Android_GLES_SwapWindow

#if defined(SDL_VIDEO_DRIVER_ANDROID) && defined(SDL_VIDEO_OPENGL_EGL)
void orbit_frame_submitted(void);
bool Android_GLES_SwapWindow(SDL_VideoDevice *device, SDL_Window *window) {
    bool success = orbit_original_Android_GLES_SwapWindow(device, window);
    if (success) orbit_frame_submitted();
    return success;
}
#endif
