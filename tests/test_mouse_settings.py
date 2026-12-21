from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT/'app_mojo/src/main'
class MouseSettingsTests(unittest.TestCase):
    def test_all_pointer_preferences(self):
        root = ET.parse(MAIN/'res/xml/pref_control.xml').getroot()
        key = '{http://schemas.android.com/apk/res/android}key'
        keys = {node.get(key) for node in root.iter()}
        self.assertTrue({'physical_mouse', 'cursor_manual_shape', 'cursor_default', 'cursor_hand', 'cursor_text', 'cursor_crosshair', 'cursor_vertical'} <= keys)
        control = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceControlFragment.java').read_text()
        for text in ('configureCursor', 'editHotspot', 'importPng', 'pending_cursor_shape'):
            self.assertIn(text, control)
        settings = (MAIN/'java/git/artdeell/mojo/input/cursor/CursorSettings.java').read_text()
        self.assertIn('bounds.outWidth > 256', settings)
        self.assertIn('"image/png".equals(bounds.outMimeType)', settings)
        self.assertIn('temp.renameTo(target)', settings)
        view = (MAIN/'java/git/artdeell/mojo/game/GameCursorView.java').read_text()
        self.assertIn('CursorSettings.hotspot(customShape, "x")', view)
        self.assertIn('CursorSettings.hotspot(customShape, "y")', view)
    def test_physical_mouse_capture_only_while_grabbed(self):
        game = (MAIN/'java/git/artdeell/mojo/game/GameView.java').read_text()
        capture = (MAIN/'java/git/artdeell/mojo/input/mouse/AndroidPointerCapture.java').read_text()
        self.assertIn('!device.isVirtual()', game)
        self.assertIn('unregisterInputDeviceListener(mMouseDevices)', game)
        self.assertIn('mCursorView.setSystemMouseMode(connected)', game)
        self.assertIn('mSystemMouseMode && !Platform.isGrabbing()', capture)
        self.assertIn('mHostView.releasePointerCapture()', capture)
