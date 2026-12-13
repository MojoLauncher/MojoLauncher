import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
class CompatibilityPolicyTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_profile_and_content_matching(self):
        with tempfile.TemporaryDirectory() as d:
            subprocess.run(['javac', '-d', d, str(ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/modding/browser/CompatibilityPolicy.java'), str(ROOT / 'tests/java/CompatibilityPolicyTest.java')], check=True)
            subprocess.run(['java', '-cp', d, 'CompatibilityPolicyTest'], check=True)
