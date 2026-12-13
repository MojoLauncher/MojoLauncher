/* Use the same linker namespace as the selected EGL renderer. */
#include <dlfcn.h>
#include <stdio.h>
#include "../mojoexec/utils.h"

void *mojoexec_load_renderer_dependency(const char *path) {
    struct android_namespace_t *ns = get_primary_namespace();
    if (!ns) return NULL;
    void *result = linker_ns_dlopen(ns, path, RTLD_NOW | RTLD_GLOBAL);
    if (!result) fprintf(stderr, "Renderer plugin failed to load %s: %s\n", path, dlerror());
    return result;
}
