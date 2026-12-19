from pathlib import Path
import unittest
ROOT = Path(__file__).resolve().parents[1] / 'app_mojo/src/main/java/git/artdeell/mojo'

class RendererSelectionRegression(unittest.TestCase):
    def test_automatic_compatibility_switch_does_not_persist_override(self):
        runner = (ROOT/'utils/jre/GameRunner.java').read_text()
        part = runner[runner.index('private static void switchRendererIfSupported'):runner.index('public static void launchGame')]
        self.assertIn('gameRenderer.setCurrentRenderer(renderer)', part)
        self.assertNotIn('instance.write()', part)
        self.assertNotIn('instance.renderer =', part)
        self.assertIn('renderer = gameRenderer.getCurrentRenderer();', runner)

    def test_global_builtin_choice_updates_selected_profile(self):
        video = (ROOT/'prefs/screens/LauncherPreferenceVideoFragment.java').read_text()
        self.assertIn('id.equals("orbit_proton") || id.equals("orbit_mobileglues")', video)
        self.assertIn('id.startsWith(git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin.PREFIX)', video)
        self.assertIn('instance.renderer = id;', video)
        self.assertIn('instance.write();', video)
        editor = (ROOT/'fragments/InstanceEditorFragment.java').read_text()
        self.assertIn('mRenderNames.indexOf(instance.renderer)', editor)
