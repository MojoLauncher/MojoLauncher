from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]

class NightlyIntroTest(unittest.TestCase):
    def test_nightly_opt_in_and_stable_exclusion(self):
        gradle = (ROOT / 'app_mojo/build.gradle').read_text()
        workflow = (ROOT / '.github/workflows/android.yml').read_text()
        self.assertIn('getOrElse(false)', gradle)
        self.assertIn("sourceSets.debug.assets.srcDir('src/nightlyIntro/assets')", gradle)
        self.assertIn("buildConfigField 'boolean', 'ORBIT_NIGHTLY_INTRO', 'false'", gradle)
        self.assertIn("startsWith(github.event.head_commit.message, 'Release Orbit Launcher 1.0.2')", workflow)
        self.assertIn("startsWith(github.event.head_commit.message, 'Re-release Orbit 1.0.2 with built-in RustGL')", workflow)
        self.assertIn('Nightly intro must not be packaged in stable builds', workflow)

    def test_local_logo_animation_and_safe_handoff(self):
        base = ROOT / 'app_mojo/src/nightlyIntro'
        html = (base / 'assets/orbit_intro/index.html').read_text()
        self.assertTrue((base / 'assets/orbit_intro/orbit-icon.png').read_bytes().startswith(b'\x89PNG\r\n\x1a\n'))
        self.assertNotIn('getImageData(', html)
        self.assertIn("console.log('ORBIT_INTRO_LOGO_READY');draw(0);begin()", html)
        self.assertIn('requestAnimationFrame(tick)', html)
        self.assertNotIn('https://', html)
        activity = (base / 'java/git/artdeell/mojo/OrbitIntroActivity.java').read_text()
        self.assertIn('setBlockNetworkLoads(true)', activity)
        self.assertIn('onBackPressed()', activity)
        self.assertIn('orbit_intro_complete', activity)
        self.assertIn('screenOrientation="landscape"', (base / 'AndroidManifest.xml').read_text())
        self.assertIn('orbit_intro_complete', (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/TestStorageActivity.java').read_text())

if __name__ == '__main__':
    unittest.main()
