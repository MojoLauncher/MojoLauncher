from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'
A = '{http://schemas.android.com/apk/res/android}'


class ChristmasThemeTest(unittest.TestCase):
    def test_toggle_and_touch_through_snow_on_both_layouts(self):
        prefs = ET.parse(MAIN / 'res/xml/pref_main.xml')
        toggle = next(x for x in prefs.iter() if x.get(A + 'key') == 'christmas_theme')
        self.assertEqual(toggle.get(A + 'defaultValue'), 'true')
        for variant in ('layout', 'layout-land'):
            tree = ET.parse(MAIN / 'res' / variant / 'activity_mojo_ui.xml')
            snow = next(x for x in tree.iter() if x.get(A + 'id') == '@+id/christmas_snow')
            self.assertEqual(snow.get(A + 'clickable'), 'false')
            self.assertEqual(snow.get(A + 'focusable'), 'false')
            menu = ET.parse(MAIN / 'res' / variant / 'fragment_launcher.xml')
            self.assertTrue(any(x.get(A + 'id') == '@+id/christmas_greeting' for x in menu.iter()))
        activity = (MAIN / 'java/git/artdeell/mojo/LauncherActivity.java').read_text()
        for token in ('registerOnSharedPreferenceChangeListener(mChristmasPreferenceListener)',
                      'unregisterOnSharedPreferenceChangeListener(mChristmasPreferenceListener)',
                      'mChristmasSnow.setRunning(false, false)', '"low_end_mode"'):
            self.assertIn(token, activity)
        snow_source = (MAIN / 'java/git/artdeell/mojo/views/ChristmasSnowView.java').read_text()
        self.assertIn('lowEnd ? 10 : 26', snow_source)
        self.assertIn('postInvalidateDelayed(lowEnd ? 100 : 50)', snow_source)

    def test_release_is_explicit_and_excludes_nightly_intro(self):
        workflow = (ROOT / '.github/workflows/android.yml').read_text()
        self.assertIn("startsWith(github.event.head_commit.message, 'Release Orbit Launcher 1.0.3')", workflow)
        self.assertIn("!startsWith(github.event.head_commit.message, 'Release Orbit Launcher 1.0.3')", workflow)
        self.assertIn("!startsWith(github.event.head_commit.message, 'Release Orbit Launcher 1.0.3')", workflow)
        release = workflow[workflow.index('  publish-authorized-103:'):workflow.index('  replace-authorized-103-intro:')]
        self.assertIn('needs: build', release)
        self.assertIn('gh release create orbit-v1.0.3', release)
        self.assertNotIn('--clobber', release)
        self.assertIn('APK build source commit: $GITHUB_SHA', release)

    def test_intro_rerelease_is_explicit_and_built_before_publication(self):
        workflow = (ROOT / '.github/workflows/android.yml').read_text()
        replacement = workflow[workflow.index('  replace-authorized-103-intro:'):]
        self.assertIn("startsWith(github.event.head_commit.message, 'Re-release Orbit Launcher 1.0.3 with intro')", replacement)
        self.assertIn('needs: build', replacement)
        self.assertIn('gh release upload orbit-v1.0.3', replacement)
        self.assertIn('--clobber', replacement)
        self.assertIn('gh release create orbit-v1.0.3', replacement)
        self.assertIn('APK build source commit: $GITHUB_SHA', replacement)
        env = next(line for line in workflow.splitlines() if 'ORBIT_NIGHTLY_INTRO:' in line)
        self.assertNotIn('Re-release Orbit Launcher 1.0.3 with intro', env)
        self.assertIn('assets/orbit_intro/index.html', workflow)
