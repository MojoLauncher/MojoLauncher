import ctypes
import os
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA_HOME = Path(os.environ.get('JAVA_HOME', '/nonexistent'))

class NativeFrameCounterTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which('gcc') and (JAVA_HOME / 'include/jni.h').is_file(), 'C compiler or JDK headers unavailable')
    def test_counts_only_when_enabled_and_resets(self):
        with tempfile.TemporaryDirectory() as d:
            lib = Path(d) / 'fps.so'
            subprocess.run(['gcc', '-std=c11', '-shared', '-fPIC', '-I' + str(JAVA_HOME / 'include'),
                            '-I' + str(JAVA_HOME / 'include/linux'),
                            str(ROOT / 'app_mojo/src/main/jni/orbitfps/orbitfps.c'), '-o', str(lib)], check=True)
            fps = ctypes.CDLL(str(lib))
            enable = fps.Java_git_artdeell_mojo_game_GameFrameCounter_setEnabled
            enable.argtypes = [ctypes.c_void_p, ctypes.c_void_p, ctypes.c_ubyte]
            take = fps.Java_git_artdeell_mojo_game_GameFrameCounter_takeFrames
            take.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
            take.restype = ctypes.c_int
            fps.orbit_frame_submitted()
            self.assertEqual(0, take(None, None))
            enable(None, None, 1)
            for _ in range(8): fps.orbit_frame_submitted()
            self.assertEqual(8, take(None, None))
            self.assertEqual(0, take(None, None))
            enable(None, None, 0)
            fps.orbit_frame_submitted()
            self.assertEqual(0, take(None, None))
