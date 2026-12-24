"""Static checks for the native launcher workspace bindings."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / 'app_mojo/src/main/res'
ANDROID_ID = '{http://schemas.android.com/apk/res/android}id'


class LauncherWorkspaceTest(unittest.TestCase):
    def test_all_main_menu_controls_exist_once_and_are_bound(self):
        for layout in ('layout/activity_mojo_ui.xml', 'layout-land/activity_mojo_ui.xml'):
            ids = [e.get(ANDROID_ID, '').removeprefix('@+id/') for e in ET.parse(RES / layout).iter()]
            self.assertIn('launcher_background_video', ids)
        fragment = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/MainMenuFragment.java').read_text()
        for layout_path in (RES / 'layout/fragment_launcher.xml', RES / 'layout-land/fragment_launcher.xml'):
            ids = [element.get(ANDROID_ID, '').removeprefix('@+id/') for element in ET.parse(layout_path).iter()]
            for name in ('news_button', 'social_media_button', 'custom_control_button',
                     'install_jar_button', 'share_logs_button', 'open_files_button',
                     'edit_profile_button', 'play_button', 'mc_version_spinner'):
                with self.subTest(layout=layout_path, control=name):
                    self.assertEqual(ids.count(name), 1)
                    self.assertIn('R.id.' + name, fragment)

    def test_landscape_navigation_and_orientation(self):
        layout = ET.parse(RES / 'layout-land/fragment_launcher.xml')
        ids = [element.get(ANDROID_ID, '').removeprefix('@+id/') for element in layout.iter()]
        fragment = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/MainMenuFragment.java').read_text()
        for name in ('versions_button', 'mods_button', 'modpacks_button', 'settings_button', 'tools_button'):
            self.assertIn(name, ids)
            self.assertIn('R.id.' + name, fragment)
        manifest = ET.parse(ROOT / 'app_mojo/src/main/AndroidManifest.xml')
        ns = '{http://schemas.android.com/apk/res/android}'
        activity = next(e for e in manifest.iter('activity') if e.get(ns + 'name') == '.LauncherActivity')
        self.assertEqual(activity.get(ns + 'screenOrientation'), 'landscape')

    def test_compact_landscape_reference_placement(self):
        tree = ET.parse(RES / 'layout-land/fragment_launcher.xml')
        android = '{http://schemas.android.com/apk/res/android}'
        find = lambda ident: next(e for e in tree.iter() if e.get(android + 'id') == '@+id/' + ident)
        play = find('play_buttons_layout')
        self.assertEqual(play.get(android + 'layout_weight'), '1.25')
        play_ids = [e.get(android + 'id', '') for e in play.iter()]
        self.assertIn('@+id/play_button', play_ids)
        self.assertIn('@+id/edit_profile_button', play_ids)
        self.assertEqual(find('play_button').get(android + 'layout_height'), '44dp')
        self.assertEqual(find('tools_panel').get(android + 'visibility'), 'gone')
        self.assertEqual(find('tools_panel').get(android + 'layout_width'), '0dp')
        self.assertEqual(find('tools_panel').get(android + 'layout_weight'), '1')
        tools = [e.get(android + 'id', '') for e in find('tools_panel').iter()]
        self.assertIn('@+id/share_logs_button', tools)
        self.assertIn('@+id/background_video_button', tools)

    def test_download_types_and_storage_label(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        self.assertIn('{"mod", "resourcepack", "shader"}', source)
        self.assertIn('{"mods", "resourcepacks", "shaderpacks"}', source)
        self.assertIn('type == 0 ? ".jar" : ".zip"', source)
        provider = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/utils/scoped/FolderProvider.java').read_text()
        self.assertIn('file.equals(BASE_DIR)', provider)
        for path in RES.glob('values*/strings.xml'):
            root = ET.parse(path)
            label = root.find("string[@name='app_short_name']")
            if label is not None:
                self.assertEqual(label.text, 'Orbit Launcher', str(path))

    def test_settings_categories_and_download_buttons_are_wired(self):
        settings = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/prefs/screens/SettingsWorkspaceFragment.java').read_text()
        layout = ET.parse(RES / 'layout/fragment_settings_workspace.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        for name in ('settings_general', 'settings_video', 'settings_control', 'settings_java', 'settings_misc', 'settings_experimental'):
            self.assertIn(name, ids)
            self.assertIn('R.id.' + name, settings)
        downloads = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        layout = ET.parse(RES / 'layout/fragment_mods_download.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        for name in ('download_mods', 'download_modpacks', 'download_resources', 'download_shaders'):
            self.assertIn(name, ids)
            self.assertIn('R.id.' + name, downloads)

    def test_installed_mod_management_is_scoped_and_confirmed(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/InstalledModsFragment.java').read_text()
        for token in ('getGameDirectory()', 'isDirectChild', 'isCurrentFile', 'target.exists()',
                      'installed_mod_delete_confirm', '.jar.disabled'):
            self.assertIn(token, source)
        layout = ET.parse(RES / 'layout/fragment_installed_mods.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        for name in ('installed_mods_refresh', 'installed_mods_download', 'installed_mods_list'):
            self.assertIn(name, ids)
            self.assertIn('R.id.' + name, source)
        downloads = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        self.assertIn('InstalledModsFragment.class', downloads)
        self.assertIn('{"mods", "resourcepacks", "shaderpacks"}', source)
        self.assertIn('name.endsWith(".zip")', source)

    def test_manual_curseforge_file_import_is_available(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in ET.parse(RES / 'layout/fragment_mods_download.xml').iter()]
        for name in ('curseforge_website', 'import_downloaded_file'):
            self.assertIn(name, ids)
            self.assertIn('R.id.' + name, source)
        for token in ('ActivityResultContracts.OpenDocument()', 'profile.sameProfile(', 'target.exists()',
                      '200L * 1024 * 1024', 'manual_import_confirm'):
            self.assertIn(token, source)

    def test_download_pagination(self):
        downloads = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        for token in ('PAGE_SIZE', 'pageOffset', 'total_hits', 'download_previous', 'download_next'):
            self.assertIn(token, downloads)
        layout = ET.parse(RES / 'layout/fragment_mods_download.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        self.assertIn('download_previous', ids)
        self.assertIn('download_next', ids)

    def test_download_project_icons_and_version_filter(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        for token in ('icon_url', 'ProjectResultsAdapter', 'versions:', 'game_versions=', 'download_game_version'):
            self.assertIn(token, source)
        icon_loader = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/modding/browser/ProjectIconLoader.java').read_text()
        for token in ('LruCache', 'MAX_IMAGE_BYTES', 'cdn.modrinth.com', 'current.getTag()', 'inSampleSize'):
            self.assertIn(token, icon_loader)
        layout = ET.parse(RES / 'layout/item_download_project.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        self.assertIn('download_project_icon', ids)

    def test_dependency_disclosure_before_install(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        for token in ('matched.get(which)', 'loadDependenciesAndConfirm', 'dependencySummary',
                      'dependency_type', 'mods_dependencies_manual', 'mods_dependencies_unavailable'):
            self.assertIn(token, source)

    def test_settings_workspace_preserves_preferences_and_styles_them(self):
        base = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/prefs/screens/LauncherPreferenceFragment.java').read_text()
        adapter = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/prefs/screens/OrbitPreferenceAdapter.java').read_text()
        self.assertIn('getParentFragment() instanceof SettingsWorkspaceFragment', base)
        self.assertIn('new OrbitPreferenceAdapter(preferenceScreen)', base)
        self.assertIn('super.onBindViewHolder(holder, position)', adapter)
        self.assertIn('SwitchCompat', adapter)
        self.assertIn('orbit_seekbar_progress', adapter)
        self.assertIn('SeekBar', adapter)
        self.assertIn('orbit_preference_row', adapter)
        layout = ET.parse(RES / 'layout/fragment_settings_workspace.xml')
        ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
        self.assertIn('settings_tab_title', ids)

    def test_workspace_styling_preserves_download_and_profile_controls(self):
        for name, controls in {
            'fragment_mod_search.xml': ('search_mod_edittext', 'search_mod_filter', 'search_mod_list', 'mineButton_import_local_modpack'),
            'view_mod.xml': ('mod_thumbnail_imageview', 'mod_title_textview', 'mod_limited_state_stub'),
            'view_mod_extended.xml': ('mod_extended_version_spinner', 'mod_extended_select_version_button'),
            'fragment_profile_type.xml': ('vanilla_profile', 'modded_profile_fabric', 'modded_profile_modpack')
        }.items():
            layout = ET.parse(RES / 'layout' / name)
            ids = [node.get(ANDROID_ID, '').removeprefix('@+id/') for node in layout.iter()]
            for control in controls:
                self.assertIn(control, ids, name)

    def test_ingame_menu_presented_fps_and_low_end_icons(self):
        layout = ET.parse(RES / 'layout/activity_basemain.xml')
        ids = [e.get(ANDROID_ID, '').removeprefix('@+id/') for e in layout.iter()]
        self.assertIn('drawer_button', ids)
        self.assertNotIn('orbit_floating_settings', ids)
        self.assertIn('orbit_fps_counter', ids)
        game = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/game/GameActivity.java').read_text()
        native = (ROOT / 'app_mojo/src/main/jni/orbitfps/orbitfps.c').read_text()
        cmake = (ROOT / 'app_mojo/src/main/jni/CMakeLists.txt').read_text()
        button = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/input/handleview/DrawerPullButton.java').read_text()
        loader = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/modding/browser/ProjectIconLoader.java').read_text()
        self.assertIn('mDrawerPullButton.setOnClickListener(v -> onClickedMenu())', game)
        self.assertIn('MotionEvent.ACTION_MOVE', button)
        self.assertIn('mFpsHandler.removeCallbacks(mFpsUpdate)', game)
        self.assertIn('GameFrameCounter.takeFrames()', game)
        self.assertIn('atomic_fetch_add_explicit', native)
        self.assertIn('eglSwapBuffers(_glfw.egl.display, window->context.egl.surface)) orbit_frame_submitted()', cmake)
        self.assertIn('PREF_LOW_END_MODE ? 64 : 256', loader)
        self.assertNotIn('PREF_LOW_END_MODE || address', loader)

    def test_video_background_and_refresh_controls(self):
        for layout in ('layout/fragment_launcher.xml', 'layout-land/fragment_launcher.xml'):
            ids = [e.get(ANDROID_ID, '').removeprefix('@+id/') for e in ET.parse(RES / layout).iter()]
            self.assertIn('background_video_button', ids)
        fragment = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/MainMenuFragment.java').read_text()
        activity = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/LauncherActivity.java').read_text()
        self.assertIn('takePersistableUriPermission', fragment)
        video = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/views/LauncherBackgroundVideo.java').read_text()
        self.assertIn('extends TextureView', video)
        self.assertIn('setLooping(true)', video)
        self.assertIn('setVolume(0f, 0f)', video)
        self.assertIn('mBackgroundImage.play', activity)
        self.assertIn('image/*', fragment)
        image = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/views/LauncherBackgroundImage.java').read_text()
        self.assertIn('Movie.decodeStream', image)
        self.assertIn('AnimatedImageDrawable', image)
        self.assertIn('launcher_panel_opacity', fragment)
        draggable = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/input/handleview/DraggableFpsCounter.java').read_text()
        self.assertIn('fps_position_x', draggable)
        self.assertIn('fps_position_y', draggable)
        handle = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/input/handleview/DrawerPullButton.java').read_text()
        self.assertIn('game_menu_size', handle)
        game = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/game/GameActivity.java').read_text()
        self.assertIn('RefreshRatePolicy.highestMatchingMode', game)
        self.assertIn('PREF_HIGH_REFRESH', game)
        video = ET.parse(RES / 'xml/pref_video.xml')
        names = [node.get('{http://schemas.android.com/apk/res/android}key') for node in video.iter()]
        self.assertIn('high_refresh_rate', names)

    def test_mod_download_checks_integrity(self):
        source = (ROOT / 'app_mojo/src/main/java/git/artdeell/mojo/fragments/ModsDownloadFragment.java').read_text()
        for check in ('SHA-512', 'cdn.modrinth.com', 'target.exists()', 'getGameDirectory()', 'mods_confirm'):
            self.assertIn(check, source)


if __name__ == '__main__':
    unittest.main()
