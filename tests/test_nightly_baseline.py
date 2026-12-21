"""Test that publishing fails closed unless the nightly contains stable."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SCRIPT = ROOT/'scripts/verify-nightly-base.sh'
STABLE = 'a' * 40
BUILD = 'b' * 40

class NightlyBaselineTest(unittest.TestCase):
    def run_check(self, *, ancestor=True, tip=BUILD, body=True, valid=True):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            (root/'git').write_text('''#!/bin/sh
case "$1" in
fetch) exit 0;;
rev-parse) if [ "$2" = FETCH_HEAD ]; then echo "$TIP"; else echo "$STABLE"; fi;;
cat-file) [ "$VALID" = 1 ];;
merge-base) [ "$ANCESTOR" = 1 ];;
*) exit 1;; esac
''')
            (root/'gh').write_text('''#!/bin/sh
case "$*" in
*tagName*) echo orbit-v1.0.2;;
*body*) if [ "$BODY" = 1 ]; then echo "APK build source commit: $STABLE."; fi;;
*) exit 1;; esac
''')
            for tool in ('git', 'gh'):
                (root/tool).chmod(0o755)
            env = dict(os.environ, PATH=f'{d}:'+os.environ['PATH'], GITHUB_SHA=BUILD,
                       GITHUB_REF_NAME='branch', GITHUB_ENV=str(root/'env'), STABLE=STABLE,
                       TIP=tip, ANCESTOR='1' if ancestor else '0', BODY='1' if body else '0',
                       VALID='1' if valid else '0')
            result = subprocess.run(['bash', str(SCRIPT)], env=env, text=True, capture_output=True)
            output = (root/'env').read_text() if (root/'env').exists() else ''
            return result, output
    def test_accepts_stable_source_from_replaced_release(self):
        result, output = self.run_check()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn('STABLE_SOURCE='+STABLE, output)
    def test_falls_back_to_release_tag(self):
        result, output = self.run_check(body=False)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn('STABLE_SOURCE='+STABLE, output)
    def test_rejects_older_branch_or_unverified_release(self):
        for case in ({'ancestor': False}, {'tip': 'c'*40}, {'valid': False}):
            with self.subTest(case=case):
                self.assertNotEqual(self.run_check(**case)[0].returncode, 0)
    def test_publish_scope_and_old_asset_cleanup(self):
        workflow = (ROOT/'.github/workflows/android.yml').read_text()
        job = workflow.split('  publish-nightly:', 1)[1].split('  publish-authorized-102:', 1)[0]
        self.assertIn("github.ref == 'refs/heads/arena/3d2867c6-orbit-launcher'", job)
        self.assertEqual(job.count('bash scripts/verify-nightly-base.sh'), 2)
        self.assertIn('gh release delete-asset nightly-orbit', job)
        self.assertNotIn('delete-asset orbit-v1.0.2', job)
