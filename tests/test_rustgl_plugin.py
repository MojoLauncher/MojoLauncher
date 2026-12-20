from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'

class RustGlPluginTest(unittest.TestCase):
    def test_official_package_and_library_have_requested_label(self):
        text = (MAIN/'java/git/artdeell/mojo/game/renderer/plugins/FclRendererPlugin.java').read_text()
        self.assertIn('"np.com.gurkha.rustgl.plugin"', text)
        self.assertIn('"librustgl.so".equals(gl)', text)
        self.assertIn('"Rust gl [experimental]"', text)
        self.assertIn('pluginTitle(info.packageName, parts[1]', text)
        self.assertIn('pluginTitle(info.packageName, gl,', text)
        # RustGL V2 uses the same library for both APIs and declared defaults.
        self.assertIn('SelectableEnv', text)
        self.assertIn('defaultValue', text)
        self.assertIn('gl.equals(egl)', text)

    def test_download_button_and_refresh_after_install(self):
        xml = ET.parse(MAIN/'res/xml/pref_video.xml')
        key = '{http://schemas.android.com/apk/res/android}key'
        self.assertTrue(any(item.get(key) == 'get_rustgl' for item in xml.iter()))
        java = (MAIN/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceVideoFragment.java').read_text()
        self.assertIn('https://github.com/kushaladhikari982648-lgtm/RustGL/releases/latest', java)
        self.assertIn('RendererCache.getCompatibleRenderers(activity)', java)
        self.assertIn('renderer.setEntryValues(list.rendererIds.toArray(new String[0]))', java)
