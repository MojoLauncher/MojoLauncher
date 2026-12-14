"""Checks for launch metadata recovery and user-data-preserving downloads."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'app_mojo/src/main'

class MetadataRecoveryTest(unittest.TestCase):
    def test_launch_resolves_fresh_manifest_when_metadata_missing(self):
        source = (MAIN / 'java/git/artdeell/mojo/tasks/mojson/MoJsonDownloader.java').read_text()
        self.assertIn('String resolvedVersion = resolveLatestVersion(realVersion)', source)
        self.assertIn('listener.onDownloadDone(resolvedVersion,', source)
        self.assertIn('!versionJsonFile.isFile() || !versionJsonFile.canRead()', source)
        self.assertIn('refreshManifestIfNeeded()', source)
        self.assertIn('MoJsonExtras.getListedVersion(versionName)', source)
        self.assertIn('AsyncVersionList.loadFresh()', source)
        self.assertIn('metadataAccessException(versionName)', source)
        self.assertNotIn('metadataAccessException();', source)
        listener = (MAIN / 'java/git/artdeell/mojo/utils/lifecycle/ContextAwareDoneListener.java').read_text()
        self.assertIn('mNormalizedVersionid = resolvedVersion;', listener)
        extras = (MAIN / 'java/git/artdeell/mojo/tasks/mojson/MoJsonExtras.java').read_text()
        self.assertIn('resolved != null && !resolved.isEmpty() ? resolved : versionString', extras)

    def test_metadata_replace_is_verified_before_atomic_rename(self):
        source = (MAIN / 'java/git/artdeell/mojo/tasks/mojson/MoJsonDownloader.java').read_text()
        start = source.index('File temp = File.createTempFile("version-metadata-"')
        end = source.index('} finally { if (temp.exists()) temp.delete(); }', start)
        section = source[start:end]
        self.assertIn('DownloadMirror.downloadFileMirrored', section)
        self.assertIn('HashUtils.compareSHA1(temp, verInfo.sha1)', section)
        self.assertLess(section.index('HashUtils.compareSHA1'), section.index('android.system.Os.rename'))
        self.assertNotIn('downloadFileMirrored(DownloadMirror.DOWNLOAD_CLASS_METADATA, verInfo.url, targetFile)', section)
        self.assertIn('conn.setReadTimeout(20000)', (MAIN/'java/git/artdeell/mojo/utils/DownloadUtils.java').read_text())

    def test_header_and_play_button(self):
        header = (MAIN/'java/com/kdt/mcgui/AccountSpinner.java').read_text()
        fragment = (MAIN/'java/git/artdeell/mojo/fragments/MainMenuFragment.java').read_text()
        self.assertIn('setBackgroundColor(Color.TRANSPARENT)', header)
        self.assertIn('R.drawable.orbit_play_button', fragment)
        ET.parse(MAIN/'res/drawable/orbit_play_button.xml')
        strings = (MAIN/'res/values/launcher_workspace_strings.xml').read_text()
        self.assertIn('mjdl_json_missing_version', strings)
        self.assertIn('do not uninstall the app', strings)
