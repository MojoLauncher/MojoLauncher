from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'

class RustGlBuiltinTest(unittest.TestCase):
    def test_builtin_resolution_and_selection(self):
        spec = (MAIN/'java/git/artdeell/mojo/game/renderer/impl/BundledRenderSpec.java').read_text()
        renderer = (MAIN/'java/git/artdeell/mojo/game/renderer/GameRenderer.java').read_text()
        cache = (MAIN/'java/git/artdeell/mojo/game/renderer/RendererCache.java').read_text()
        video = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceVideoFragment.java').read_text()
        strings = (MAIN/'res/values/launcher_workspace_strings.xml').read_text()
        for token in ('librustgl.so', 'RENDERER_BACKEND', 'RENDERER_SPOOF_GL'):
            self.assertIn(token, spec)
        self.assertIn('new BundledRenderSpec.RustGl()', renderer)
        self.assertIn('"orbit_rustgl"', cache)
        self.assertIn('id.equals("orbit_rustgl")', video)
        self.assertIn('Rust gl [experimental]</string>', strings)
        self.assertNotIn('get_rustgl', video)

    def test_pinned_upstream_artifacts_and_packaging(self):
        fetch = (ROOT/'scripts/fetch-builtin-renderers.py').read_text()
        for token in ('eae4f4f3dac313b3fc61c760afdad6b330a6b2f0f8cfc0ccfa7776a33bf2f89d',
                      'eadb82e23b7728bf3ce2dfb16f0045298dda5c0eb09925362216345a9d480f83',
                      "{'armeabi-v7a', 'x86'}", "{'arm64-v8a', 'x86_64'}"):
            self.assertIn(token, fetch)
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn('lib/$abi/librustgl.so', workflow)
        self.assertTrue((MAIN/'assets/licenses/orbit-renderers/RustGL-NOTICE.txt').is_file())
