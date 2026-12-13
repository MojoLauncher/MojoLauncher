import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

class SurfaceResizePolicyTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_resize_policy(self):
        with tempfile.TemporaryDirectory() as output:
            subprocess.run(['javac', '-d', output,
                            str(ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/game/SurfaceResizePolicy.java'),
                            str(ROOT / 'tests/java/SurfaceResizePolicyTest.java')], check=True)
            subprocess.run(['java', '-cp', output, 'SurfaceResizePolicyTest'], check=True)
