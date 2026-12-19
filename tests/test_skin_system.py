import unittest
from pathlib import Path
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[1] / 'app_mojo/src/main'
class SkinSystemTests(unittest.TestCase):
    def test_account_upload_safety_and_sources(self):
        source = (ROOT/'java/git/artdeell/mojo/skin/SkinService.java').read_text()
        self.assertIn('https://api.minecraftservices.com/minecraft/profile/skins', source)
        self.assertIn('https://api.mojang.com/users/profiles/minecraft/', source)
        self.assertIn('https://sessionserver.mojang.com/session/minecraft/profile/', source)
        self.assertIn('textures.minecraft.net', source)
        self.assertIn('setInstanceFollowRedirects(false)', source)
        self.assertIn('[A-Za-z0-9_]{1,16}', source)
        self.assertIn('options.outWidth != 64', source)
        self.assertIn('LIMIT = 1024 * 1024', source)
        self.assertIn('skin.slim ? "slim" : "classic"', source)
        self.assertNotIn('Log.', source)
        self.assertIn('CustomSkinLoader/LocalSkin/skins', source)
        self.assertIn('username.matches("[A-Za-z0-9_]{1,16}")', source)
        self.assertIn('android.system.Os.rename', source)
    def test_ui_confirm_account_and_file_model(self):
        screen = (ROOT/'java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        self.assertIn('AuthType.MICROSOFT', screen)
        self.assertIn('SkinService.fromFile', screen)
        self.assertIn('SkinService.fromPlayer', screen)
        self.assertIn('SkinService.upload(current.accessToken, skin)', screen)
        self.assertIn('R.string.skin_confirm', screen)
        self.assertIn('java.util.Objects.equals(account.profileId, current.profileId)', screen)
        self.assertIn('SkinService.saveLocal(directory, current.username, skin)', screen)
        self.assertIn('selected.getGameDirectory()', screen)
        self.assertIn('https://ely.by/skins/add', screen)
        self.assertIn('outState.putBoolean("skin_slim"', screen)
        ET.parse(ROOT/'res/values/launcher_workspace_strings.xml')
        ET.parse(ROOT/'res/xml/pref_main.xml')
