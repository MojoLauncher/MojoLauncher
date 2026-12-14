/* Wrap the upstream EGL procedure resolver without editing the pinned SDL submodule. */
#define SDL_EGL_GetProcAddressInternal orbit_original_sdl_egl_get_proc
#include "../sdl/src/video/SDL_egl.c"
#undef SDL_EGL_GetProcAddressInternal

#if defined(SDL_VIDEO_DRIVER_ANDROID) && defined(SDL_VIDEO_OPENGL_EGL)
extern void *mojoexec_renderer_gl_proc(const char *name);
SDL_FunctionPointer SDL_EGL_GetProcAddressInternal(SDL_VideoDevice *device, const char *name) {
    SDL_FunctionPointer result = (SDL_FunctionPointer)mojoexec_renderer_gl_proc(name);
    return result ? result : orbit_original_sdl_egl_get_proc(device, name);
}
#endif
