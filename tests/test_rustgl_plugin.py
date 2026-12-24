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
        for token in ('29a7a215ce5a67d2a5571507f29c16dd90f2facf1e4501f3045f6d7e2d648ede',
                      "'arm64-v8a': (2, 183)", "'armeabi-v7a': (1, 40)",
                      "'x86': (1, 3)", "'x86_64': (2, 62)"):
            self.assertIn(token, fetch)
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn('lib/$abi/librustgl.so', workflow)
        self.assertIn('actions/artifacts/17733124373/zip', workflow)
        self.assertTrue((MAIN/'assets/licenses/orbit-renderers/RustGL-NOTICE.txt').is_file())

class RustGlArtifactTest(unittest.TestCase):
    def test_stage_checks_digest_and_all_elf_architectures(self):
        import hashlib
        import importlib.util
        import struct
        import tempfile
        import zipfile
        spec = importlib.util.spec_from_file_location('orbit_renderer_fetch', ROOT/'scripts/fetch-builtin-renderers.py')
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory)
            archive = path / 'native.zip'
            with zipfile.ZipFile(archive, 'w') as out:
                for abi, (elf_class, machine) in module.RUSTGL_ABIS.items():
                    elf = bytearray(20)
                    elf[:4] = b'\x7fELF'
                    elf[4:6] = bytes((elf_class, 1))
                    struct.pack_into('<H', elf, 18, machine)
                    out.writestr(f'{abi}/librust_gl.so', elf)
            module.DEST = path / 'dest'
            with self.assertRaisesRegex(RuntimeError, 'SHA-256'):
                module.stage_rustgl(archive)
            module.RUSTGL_ARTIFACT_SHA256 = hashlib.sha256(archive.read_bytes()).hexdigest()
            module.stage_rustgl(archive)
            for abi in module.RUSTGL_ABIS:
                self.assertTrue((module.DEST / abi / 'librustgl.so').is_file())
            with zipfile.ZipFile(archive, 'w') as out:
                for abi, (elf_class, machine) in module.RUSTGL_ABIS.items():
                    elf = bytearray(20)
                    elf[:4] = b'\x7fELF'
                    elf[4:6] = bytes((elf_class, 1))
                    struct.pack_into('<H', elf, 18, 0 if abi == 'armeabi-v7a' else machine)
                    out.writestr(f'{abi}/librust_gl.so', elf)
            module.RUSTGL_ARTIFACT_SHA256 = hashlib.sha256(archive.read_bytes()).hexdigest()
            with self.assertRaisesRegex(RuntimeError, 'Incorrect ELF architecture'):
                module.stage_rustgl(archive)
