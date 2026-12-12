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
        self.assertIn('QUERY_ALL_PACKAGES', (MAIN / 'AndroidManifest.xml').read_text())
