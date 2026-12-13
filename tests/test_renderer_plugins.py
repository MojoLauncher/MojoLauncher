from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'

class RendererPluginWiringTest(unittest.TestCase):
    def test_discovery_and_game_adapter_are_wired(self):
        plugin = (MAIN / 'java/git/artdeell/mojo/game/renderer/plugins/FclRendererPlugin.java').read_text()
        cache = (MAIN / 'java/git/artdeell/mojo/game/renderer/RendererCache.java').read_text()
        renderer = (MAIN / 'java/git/artdeell/mojo/game/renderer/GameRenderer.java').read_text()
        hook = (MAIN / 'jni/jvm_hooks/lwjgl_dlopen_hook.c').read_text()
        for key in ('fclPlugin', 'zalithRendererPlugin', 'pojavEnv', 'DLOPEN'):
            self.assertIn(key, plugin)
        self.assertIn('FclRendererPlugin.discover(context)', cache)
        self.assertIn('FclRendererPlugin.find(context, currentRenderer)', renderer)
        self.assertIn('currentRenderer instanceof FclRendererPlugin) return false', renderer)
        self.assertIn('plugin_gl_handle', hook)
        self.assertIn('mojoexec_load_renderer_dependency(name)', hook)
        self.assertIn('!gl.equals(egl)', plugin)
        self.assertIn('getResourcesForApplication(info)', plugin)
        native = (MAIN / 'jni/renderer/plugin_namespace.c').read_text()
        self.assertIn('get_primary_namespace()', native)
        self.assertIn('linker_ns_dlopen(ns, path', native)
        mesa = (MAIN / 'java/git/artdeell/mojo/game/renderer/impl/MesaRenderSpec.java').read_text()
        self.assertIn('class ExternalFreedrenoRenderSpec', mesa)
        self.assertIn('GpuUtils.getGlInfo().isAdreno()', mesa)
        video = (MAIN / 'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceVideoFragment.java').read_text()
        self.assertIn('MobileGL-Dev/MobileGlues-release/releases/latest', video)
        workflow = (ROOT / '.github/workflows/android.yml').read_text()
        self.assertIn('lib/arm64-v8a/libltw.so', workflow)
        self.assertIn('lib/arm64-v8a/libgl4es_114.so', workflow)
        self.assertIn('QUERY_ALL_PACKAGES', (MAIN / 'AndroidManifest.xml').read_text())
