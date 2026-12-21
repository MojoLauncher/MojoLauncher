"""Guard the one-time user-authorized release against accidental future publishing."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]

class Release102Test(unittest.TestCase):
    def test_release_is_scoped_and_versioned(self):
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        gradle = (ROOT/'app_mojo/build.gradle').read_text()
        self.assertIn('versionName "1.0.2"', gradle)
        self.assertIn("startsWith(github.event.head_commit.message, 'Release Orbit Launcher 1.0.2')", workflow)
        self.assertIn("github.ref == 'refs/heads/arena/3d2867c6-orbit-launcher'", workflow)
        self.assertIn('needs: build', workflow[workflow.index('  publish-authorized-102:'):])
        self.assertIn('gh release create orbit-v1.0.2', workflow)
        replacement = workflow[workflow.index('  replace-authorized-102-rustgl:'):]
        self.assertIn("startsWith(github.event.head_commit.message, 'Re-release Orbit 1.0.2 with built-in RustGL')", replacement)
        self.assertIn('needs: build', replacement)
        self.assertIn('gh release upload orbit-v1.0.2', replacement)
        self.assertIn('--clobber', replacement)
        self.assertIn('APK build source commit: $GITHUB_SHA', replacement)
        self.assertIn("versionName='1\\.0\\.2(-noruntime)?'", workflow)
