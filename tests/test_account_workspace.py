"""The themed account layouts preserve every provider and offline login wiring."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT/'app_mojo/src/main'
ID = '{http://schemas.android.com/apk/res/android}id'
class AccountWorkspaceTest(unittest.TestCase):
    def test_selection_buttons_in_each_orientation(self):
        for layout in ('layout/fragment_select_auth_method.xml', 'layout-land/fragment_select_auth_method.xml'):
            with self.subTest(layout=layout):
                ids = {item.get(ID): item.tag for item in ET.parse(MAIN/'res'/layout).iter()}
                for name in ('account_back', 'button_microsoft_authentication', 'button_elyby_authentication', 'button_local_authentication'):
                    self.assertEqual('Button', ids.get('@+id/'+name))
        select = (MAIN/'java/git/artdeell/mojo/fragments/SelectAuthFragment.java').read_text()
        for provider in ('MicrosoftLoginFragment.class', 'ElyByLoginFragment.class', 'LocalLoginFragment.class'):
            self.assertIn(provider, select)
        self.assertIn('Tools.backToMainMenu', select)
    def test_local_login_keeps_validation_and_create_action(self):
        ids = {n.get(ID) for n in ET.parse(MAIN/'res/layout/fragment_local_login.xml').iter()}
        self.assertTrue({'@+id/login_edit_email', '@+id/login_button', '@+id/login_back'} <= ids)
        local = (MAIN/'java/git/artdeell/mojo/fragments/LocalLoginFragment.java').read_text()
        self.assertIn('MOJANG_LOGIN_TODO', local)
        self.assertIn('checkEditText()', local)
        self.assertIn('SelectAuthFragment.class', local)
    def test_renderer_audit_and_ltw_pin(self):
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        self.assertIn('run_id: 51320194280', workflow)
        audit = (ROOT/'docs/renderer-versions.md').read_text()
        for renderer in ('Rust gl', 'MobileGlues', 'LTW', 'GL4ES', 'Mesa'):
            self.assertIn(renderer, audit)
