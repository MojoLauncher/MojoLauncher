
cmake_minimum_required(VERSION 3.22.1)

# ------ MojoExec ------

add_subdirectory(mojoexec)
target_sources(mojoexec PRIVATE renderer/plugin_namespace.c renderer/plugin_gl.c)

# ------   GLFW   ------

set(GLFW_BUILD_WAYLAND  OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_X11      OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_ANDROID  ON  CACHE BOOL "" FORCE)
set(GLFW_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(GLFW_BUILD_TESTS    OFF CACHE BOOL "" FORCE)
set(GLFW_INSTALL        OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS   ON  CACHE BOOL "" FORCE)

add_subdirectory(glfw)

# Instrument GLFW EGL swaps without modifying the pinned upstream submodule.
# Fail the build if upstream changes this call rather than silently reporting refresh rate as FPS.
set(_orbit_glfw_egl "${CMAKE_CURRENT_SOURCE_DIR}/glfw/src/egl_context.c")
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${_orbit_glfw_egl}")
file(READ "${_orbit_glfw_egl}" _orbit_egl_source)
set(_orbit_swap_call "    eglSwapBuffers(_glfw.egl.display, window->context.egl.surface);")
string(FIND "${_orbit_egl_source}" "${_orbit_swap_call}" _orbit_swap_position)
if(_orbit_swap_position EQUAL -1)
    message(FATAL_ERROR "GLFW EGL swap call changed; update FPS instrumentation")
endif()
string(REPLACE "${_orbit_swap_call}"
    "    if (eglSwapBuffers(_glfw.egl.display, window->context.egl.surface)) orbit_frame_submitted();"
    _orbit_egl_source "${_orbit_egl_source}")
# Separate GL/EGL plugins need their own GL entry points, not the system GLES ones.
set(_orbit_proc_call "    const GLFWglproc proc = (GLFWglproc) eglGetProcAddress(procname);")
string(FIND "${_orbit_egl_source}" "${_orbit_proc_call}" _orbit_proc_index)
if(_orbit_proc_index EQUAL -1)
    message(FATAL_ERROR "GLFW EGL procedure lookup changed; update renderer adapter")
endif()
string(REPLACE "${_orbit_proc_call}"
    "    const GLFWglproc pluginProc = (GLFWglproc) mojoexec_renderer_gl_proc(procname);\n    if (pluginProc) return pluginProc;\n${_orbit_proc_call}"
    _orbit_egl_source "${_orbit_egl_source}")
set(_orbit_generated_egl "${CMAKE_CURRENT_BINARY_DIR}/orbit_egl_context.c")
file(WRITE "${_orbit_generated_egl}" "void orbit_frame_submitted(void);\nvoid *mojoexec_renderer_gl_proc(const char *);\n${_orbit_egl_source}")
get_target_property(_orbit_glfw_sources glfw SOURCES)
list(REMOVE_ITEM _orbit_glfw_sources "egl_context.c")
set_property(TARGET glfw PROPERTY SOURCES "${_orbit_glfw_sources}")
target_sources(glfw PRIVATE "${_orbit_generated_egl}")
add_library(orbitfps SHARED orbitfps/orbitfps.c)
set_target_properties(orbitfps PROPERTIES C_STANDARD 11)
target_link_libraries(glfw PRIVATE orbitfps)

target_compile_options(glfw PRIVATE -Wno-nullability-completeness)

# ------   SDL   ------

set(SDL_SHARED       ON CACHE BOOL "" FORCE)
set(SDL_VIDEO        ON CACHE BOOL "" FORCE)
set(SDL_AUDIO		 ON CACHE BOOL "" FORCE)
set(SDL_STATIC       OFF CACHE BOOL "" FORCE)
set(SDL_CAMERA		 OFF CACHE BOOL "" FORCE)
set(SDL_TESTS		 OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES	 OFF CACHE BOOL "" FORCE)
set(SDL3_MAINPROJECT OFF CACHE BOOL "" FORCE)
add_subdirectory(sdl)
# SDL-based Minecraft versions do not call GLFW. Wrap only the Android EGL swap
# function, preserving the original implementation and recording successful swaps.
set(_orbit_sdl_android_gl "${CMAKE_CURRENT_SOURCE_DIR}/sdl/src/video/android/SDL_androidgl.c")
get_target_property(_orbit_sdl_sources SDL3-shared SOURCES)
list(FIND _orbit_sdl_sources "${_orbit_sdl_android_gl}" _orbit_sdl_source_index)
if(_orbit_sdl_source_index EQUAL -1)
    message(FATAL_ERROR "SDL Android GLES source changed; update FPS instrumentation")
endif()
set(_orbit_sdl_egl "${CMAKE_CURRENT_SOURCE_DIR}/sdl/src/video/SDL_egl.c")
list(FIND _orbit_sdl_sources "${_orbit_sdl_egl}" _orbit_sdl_egl_index)
if(_orbit_sdl_egl_index EQUAL -1)
    message(FATAL_ERROR "SDL EGL source changed; update renderer adapter")
endif()
# The pinned SDL Android loader otherwise replaces MojoExec's selected EGL
# handle when an explicit path or SDL_OPENGL_LIBRARY hint is set. For a single
# explicitly selected EGL+GL renderer, retain the prepared handle for both.
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${_orbit_sdl_egl}")
file(READ "${_orbit_sdl_egl}" _orbit_sdl_egl_source)
set(_orbit_sdl_gl_override "    if (path) {\n        opengl_dll_handle = SDL_LoadObject(path);\n    }")
set(_orbit_sdl_egl_override "    if (egl_path) {\n        egl_dll_handle = SDL_LoadObject(egl_path);\n    }")
foreach(_needle IN ITEMS _orbit_sdl_gl_override _orbit_sdl_egl_override)
    string(FIND "${_orbit_sdl_egl_source}" "${${_needle}}" _found)
    if(_found EQUAL -1)
        message(FATAL_ERROR "SDL EGL library selection changed; update Orbit's prepared-renderer adapter")
    endif()
endforeach()
string(REPLACE "${_orbit_sdl_gl_override}"
    "    if (path && !mojoexec_use_prepared_renderer_for_sdl()) {\n        opengl_dll_handle = SDL_LoadObject(path);\n    }"
    _orbit_sdl_egl_source "${_orbit_sdl_egl_source}")
string(REPLACE "${_orbit_sdl_egl_override}"
    "    if (egl_path && !mojoexec_use_prepared_renderer_for_sdl()) {\n        egl_dll_handle = SDL_LoadObject(egl_path);\n    }"
    _orbit_sdl_egl_source "${_orbit_sdl_egl_source}")
file(WRITE "${CMAKE_CURRENT_BINARY_DIR}/orbit_patched_sdl_egl.c" "${_orbit_sdl_egl_source}")
list(REMOVE_ITEM _orbit_sdl_sources "${_orbit_sdl_android_gl}" "${_orbit_sdl_egl}")
set_property(TARGET SDL3-shared PROPERTY SOURCES "${_orbit_sdl_sources}")
target_sources(SDL3-shared PRIVATE orbitfps/sdl_androidgl_counted.c renderer/sdl_egl_adapter.c)
target_include_directories(SDL3-shared PRIVATE "${CMAKE_CURRENT_BINARY_DIR}" "${CMAKE_CURRENT_SOURCE_DIR}/sdl/src/video" "${CMAKE_CURRENT_SOURCE_DIR}/sdl/src")
# SDL exports its own CMake targets; link to the built library file rather
# than exporting the app-private orbitfps target with SDL.
add_dependencies(SDL3-shared orbitfps)
target_link_libraries(SDL3-shared PRIVATE mojoexec "$<TARGET_FILE:orbitfps>")

# ----------------------

project("MojoLauncher")

add_library(mojort SHARED
        jvm_hooks/emui_iterator_fix_hook.c
        jvm_hooks/java_exec_hooks.c
        jvm_hooks/lwjgl_dlopen_hook.c
        jre_launcher/jre_launcher.c
        jre_launcher/native_library_hook.c
        jre_launcher/elf_hinter.c
        jre_launcher/abort_wait.c
        utils.c
        stdio_is.c
        minibridge.c
)

target_include_directories(mojort PRIVATE .)
target_link_libraries(mojort PRIVATE log mojoexec)

add_library(mojoawt SHARED
		awt/awt.c
		awt/awt_window.c
		awt/awt_util.c
		awt/awt_input.c
		awt/awt_clipboard.c
        awt/awt_mapper.c
)

target_link_libraries(mojoawt PRIVATE android log)

add_library(awt_headless SHARED 
	awt_xawt/dummy.c
)

add_library(awt_xawt SHARED
        awt_xawt/xawt_fake.c
)
target_link_libraries(awt_xawt PRIVATE awt_headless)