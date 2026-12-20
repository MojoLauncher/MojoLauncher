"""Wallpaper views must be optional at startup and present in all launcher layouts."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app_mojo/src/main/res'
ANDROID_ID = '{http://schemas.android.com/apk/res/android}id'

class LauncherBackgroundLayoutTest(unittest.TestCase):
    def test_all_layout_variants_have_wallpaper_views(self):
        layouts = sorted(RES.glob('layout*/activity_mojo_ui.xml'))
        self.assertGreaterEqual(len(layouts), 2)
        for layout in layouts:
            with self.subTest(layout=layout):
                views = {view.get(ANDROID_ID): view.tag for view in ET.parse(layout).iter()}
                self.assertEqual('git.artdeell.mojo.views.LauncherBackgroundVideo', views.get('@+id/launcher_background_video'))
                self.assertEqual('git.artdeell.mojo.views.LauncherBackgroundImage', views.get('@+id/launcher_background_image'))

    def test_missing_background_views_do_not_crash_binding(self):
        activity = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/LauncherActivity.java').read_text()
        self.assertIn('if (mBackgroundVideo != null) mBackgroundVideo.setErrorListener', activity)
        self.assertIn('if (mBackgroundImage != null) mBackgroundImage.setErrorListener', activity)
        self.assertIn('if (mBackgroundVideo == null || mBackgroundImage == null || mFragmentView == null) return;', activity)

if __name__ == '__main__':
    unittest.main()
