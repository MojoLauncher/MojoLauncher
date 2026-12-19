import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
class RendererPluginPolicyTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_descriptors_and_path_validation(self):
        with tempfile.TemporaryDirectory() as d:
            subprocess.run(['javac', '-d', d, str(ROOT/'app_mojo/src/main/java/git/artdeell/mojo/game/renderer/plugins/RendererPluginPolicy.java'), str(ROOT/'tests/java/RendererPluginPolicyTest.java')], check=True)
            subprocess.run(['java', '-cp', d, 'RendererPluginPolicyTest'], check=True)
