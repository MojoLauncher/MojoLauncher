import ctypes
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
class RendererDispatchTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('gcc'), 'C compiler not installed')
    def test_separate_gl_function_dispatch_and_reset(self):
        with tempfile.TemporaryDirectory() as d:
            d = Path(d)
            (d / 'plugin.c').write_text('''
                void glExample(void) {}
                static void extension(void) {}
                void *glXGetProcAddressARB(const unsigned char *s) {
                    return s[2] == 'E' && s[3] == 'x' && s[4] == 't' ? (void *)extension : 0;
                }
            ''')
            subprocess.run(['gcc', '-shared', '-fPIC', str(d/'plugin.c'), '-o', str(d/'plugin.so')], check=True)
            subprocess.run(['gcc', '-shared', '-fPIC', str(ROOT/'app_mojo/src/main/jni/renderer/plugin_gl.c'), '-ldl', '-o', str(d/'dispatch.so')], check=True)
            plugin = ctypes.CDLL(str(d/'plugin.so'))
            dispatch = ctypes.CDLL(str(d/'dispatch.so'))
            dispatch.mojoexec_set_renderer_gl.argtypes = [ctypes.c_void_p]
            resolve = dispatch.mojoexec_renderer_gl_proc
            resolve.argtypes = [ctypes.c_char_p]
            resolve.restype = ctypes.c_void_p
            self.assertIsNone(resolve(b'glExample'))
            dispatch.mojoexec_set_renderer_gl(plugin._handle)
            self.assertEqual(ctypes.cast(plugin.glExample, ctypes.c_void_p).value, resolve(b'glExample'))
            self.assertIsNotNone(resolve(b'glExtension'))
            self.assertIsNone(resolve(b'eglGetDisplay'))
            self.assertIsNone(resolve(b'glMissing'))
            dispatch.mojoexec_set_renderer_gl(None)
            self.assertIsNone(resolve(b'glExample'))

    def test_sdl_and_glfw_lookup_routes_are_wired(self):
        cmake = (ROOT/'app_mojo/src/main/jni/CMakeLists.txt').read_text()
        wrapper = (ROOT/'app_mojo/src/main/jni/renderer/sdl_egl_adapter.c').read_text()
        bundled = (ROOT/'app_mojo/src/main/java/git/artdeell/mojo/game/renderer/impl/BundledRenderSpec.java').read_text()
        self.assertIn('mojoexec_renderer_gl_proc(procname)', cmake)
        self.assertIn('mojoexec_renderer_gl_proc(name)', wrapper)
        self.assertIn('RendererNative.setGlLibrary(path)', bundled)
        native = (ROOT/'app_mojo/src/main/jni/jvm_hooks/lwjgl_dlopen_hook.c').read_text()
        self.assertIn('dlopen(name, RTLD_NOW | RTLD_LOCAL)', native)
        self.assertLess(native.index('dlopen(name, RTLD_NOW | RTLD_LOCAL)'), native.index('mojoexec_load_renderer_dependency(name)'))
        self.assertIn('MojoExec.prepareEgl(path, false, true, 3)', bundled)
        self.assertIn('MojoExec.prepareEgl("libEGL.so", false, true, 3)', bundled)
