#include <dlfcn.h>
#include <stddef.h>

/* GL override for split renderers or a shared, explicitly selected EGL/GL provider. */
static void *separate_gl;
static int prepared_renderer_for_sdl;
void mojoexec_set_renderer_gl(void *handle) {
    separate_gl = handle;
    prepared_renderer_for_sdl = 0;
}
void mojoexec_set_prepared_renderer_gl(void *handle) {
    separate_gl = handle;
    prepared_renderer_for_sdl = handle != NULL;
}
int mojoexec_use_prepared_renderer_for_sdl(void) { return prepared_renderer_for_sdl; }
void *mojoexec_renderer_gl_proc(const char *name) {
    if (!separate_gl || !name || name[0] != 'g' || name[1] != 'l') return NULL;
    void *symbol = dlsym(separate_gl, name);
    if (!symbol) {
        typedef void *(*getproc_t)(const unsigned char *);
        getproc_t lookup = (getproc_t)dlsym(separate_gl, "glXGetProcAddressARB");
        if (lookup) symbol = lookup((const unsigned char *)name);
    }
    return symbol;
}
