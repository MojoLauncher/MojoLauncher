import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
class HeapPolicyTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_defaults_and_headroom(self):
        with tempfile.TemporaryDirectory() as d:
            subprocess.run(['javac', '-d', d, str(ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/prefs/HeapAllocationPolicy.java'), str(ROOT / 'tests/java/HeapAllocationPolicyTest.java')], check=True)
            subprocess.run(['java', '-cp', d, 'HeapAllocationPolicyTest'], check=True)
