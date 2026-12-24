from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / 'app_mojo/src/main/java/git/artdeell/mojo'

class ModpackTransferTests(unittest.TestCase):
    def test_sources_and_safe_transfer_are_wired(self):
        browser = (SRC / 'fragments/ModsDownloadFragment.java').read_text()
        importer = (SRC / 'fragments/SearchModFragment.java').read_text()
        common = (SRC / 'modding/modpacks/api/CommonApi.java').read_text()
        exporter = (SRC / 'modding/modpacks/api/ModpackExporter.java').read_text()
        curse = (SRC / 'modding/modpacks/api/CurseforgeApi.java').read_text()
        modrinth = (SRC / 'modding/modpacks/api/ModrinthApi.java').read_text()
        for term in ['api.curseforge.com', 'searchCurseForge', 'curseVersions', 'x-api-key', 'SHA-1']:
            self.assertIn(term, browser)
        self.assertIn('CreateDocument("application/zip")', importer)
        self.assertIn('ModpackExporter.export(instance, expected, out)', importer)
        self.assertIn('PACK_MODRINTH', common)
        self.assertIn('PACK_CURSEFORGE', common)
        self.assertIn('CurseForge import needs a configured CurseForge API key', common)
        self.assertIn('modrinth.index.json', exporter)
        self.assertIn('"mods", "config", "resourcepacks", "shaderpacks"', exporter)
        self.assertNotIn('"saves"', exporter)
        self.assertIn('does not permit an automatic download', curse)
        self.assertNotIn('edge.forgecdn.net/files/%s', curse)
        self.assertIn('ZipUtils.safeChild(instanceDestination, file.path)', modrinth)
        self.assertIn('"unsupported".equals(file.env.client)', modrinth)

    @unittest.skipUnless(shutil.which('javac') and shutil.which('java'), 'JDK not installed')
    def test_zip_paths_reject_traversal_absolute_and_sibling_prefix(self):
        with tempfile.TemporaryDirectory() as temp:
            temp = Path(temp)
            (temp / 'org/apache/commons/io').mkdir(parents=True)
            (temp / 'git/artdeell/mojo/utils').mkdir(parents=True)
            (temp / 'org/apache/commons/io/IOUtils.java').write_text('package org.apache.commons.io; import java.io.*; public class IOUtils { public static long copy(InputStream a, OutputStream b) throws IOException { byte[] x=new byte[1024]; int n; long t=0; while((n=a.read(x))!=-1){b.write(x,0,n);t+=n;}return t;} }')
            (temp / 'git/artdeell/mojo/utils/FileUtils.java').write_text('package git.artdeell.mojo.utils; import java.io.*; public class FileUtils { public static void ensureParentDirectory(File f) { f.getParentFile().mkdirs(); } public static void ensureDirectory(File f){f.mkdirs();} }')
            (temp / 'TestPaths.java').write_text('''import java.io.*; import git.artdeell.mojo.utils.ZipUtils;
public class TestPaths { public static void main(String[] args) throws Exception {
 File root=new File(args[0],"pack"); root.mkdirs();
 if (!ZipUtils.safeChild(root,"mods/a.jar").getPath().endsWith("/pack/mods/a.jar")) throw new Error();
 for(String p:new String[]{"../outside", "../pack-other/file", "/absolute", "..\\\\evil", ""}) {
  try { ZipUtils.safeChild(root,p); throw new Error("accepted "+p); } catch(IOException expected) { }
 }
 File link=new File(root,"link"); java.nio.file.Files.createSymbolicLink(link.toPath(),new File(args[0]).toPath());
 try { ZipUtils.safeChild(root,"link/outside"); throw new Error("accepted symlink"); } catch(IOException expected) { }
}}''')
            subprocess.run(['javac', '-d', str(temp), str(SRC / 'utils/ZipUtils.java'), str(temp / 'org/apache/commons/io/IOUtils.java'), str(temp / 'git/artdeell/mojo/utils/FileUtils.java'), str(temp / 'TestPaths.java')], check=True)
            subprocess.run(['java', '-cp', str(temp), 'TestPaths', str(temp)], check=True)

if __name__ == '__main__': unittest.main()
