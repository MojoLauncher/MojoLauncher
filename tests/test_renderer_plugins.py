"""Built-in renderer packaging and Zalith-compatible plugin discovery."""
from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'
class BuiltinRendererTests(unittest.TestCase):
    def test_bundled_selection_and_plugin_discovery(self):
        cache = (MAIN/'java/git/artdeell/mojo/game/renderer/RendererCache.java').read_text()
        renderer = (MAIN/'java/git/artdeell/mojo/game/renderer/GameRenderer.java').read_text()
        builtin = (MAIN/'java/git/artdeell/mojo/game/renderer/impl/BundledRenderSpec.java').read_text()
        self.assertIn('"orbit_proton"', cache)
        self.assertIn('"orbit_mobileglues"', cache)
        self.assertIn('new BundledRenderSpec.Proton()', renderer)
        self.assertIn('new BundledRenderSpec.MobileGlues()', renderer)
        self.assertIn('currentRenderer instanceof BundledRenderSpec || currentRenderer instanceof FclRendererPlugin) return false', renderer)
        self.assertIn('FclRendererPlugin.find(context, currentRenderer)', renderer)
        self.assertIn('FclRendererPlugin.discover(context)', cache)
        self.assertIn('libpowervr.so', builtin)
        self.assertIn('libmobileglues.so', builtin)
        self.assertIn('QUERY_ALL_PACKAGES', (MAIN/'AndroidManifest.xml').read_text())
        plugin = (MAIN/'java/git/artdeell/mojo/game/renderer/plugins/FclRendererPlugin.java').read_text()
        for key in ('fclPlugin_V2', 'fclPlugin', 'zalithRendererPlugin', 'rendererGLPath', 'rendererEGLPath', 'dlopenLibPaths', 'SelectableEnv'):
            self.assertIn(key, plugin)
        self.assertIn('RendererNative.loadDependencyInNamespace', plugin)
        self.assertIn('RendererNative.setGlLibraryInNamespace', plugin)
    def test_pinned_artifacts_and_packaging(self):
        script = (ROOT/'scripts/fetch-builtin-renderers.py').read_text()
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn('69e3fdb8965a1a36753198a0c0c90e0e2d77929ced3966a369d1147aa00b1733', script)
        self.assertIn('63dce6e928b4089f3efcac972bd930efe508fa7ea9ca8ead5d6900bcbd6f76a0', script)
        self.assertIn('hashlib.sha256(data).hexdigest()', script)
        self.assertIn('scripts/fetch-builtin-renderers.py', workflow)
        self.assertIn('lib/arm64-v8a/libpowervr.so', workflow)
        self.assertIn('lib/arm64-v8a/libmobileglues.so', workflow)
