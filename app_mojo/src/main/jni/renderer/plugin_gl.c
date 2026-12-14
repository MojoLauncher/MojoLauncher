#include <dlfcn.h>
#include <stddef.h>

/* Only set for renderers whose desktop GL library differs from their EGL library. */
static void *separate_gl;
void mojoexec_set_renderer_gl(void *handle) { separate_gl = handle; }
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
