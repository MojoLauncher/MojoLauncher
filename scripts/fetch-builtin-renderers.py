#!/usr/bin/env python3
"""Fetch pinned upstream binaries into ignored Gradle build output (not source control)."""
import hashlib
import io
import time
import urllib.error
from pathlib import Path
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'app_mojo/build/orbit-renderers/jniLibs'
ASSETS = [
    ('https://github.com/kushaladhikari982648-lgtm/RustGL/releases/download/v0.3.0-gurkha.17/rustgl-32bit-0.3.0-gurkha.17.apk',
     'eae4f4f3dac313b3fc61c760afdad6b330a6b2f0f8cfc0ccfa7776a33bf2f89d', 'librustgl.so', {'armeabi-v7a', 'x86'}),
    ('https://github.com/kushaladhikari982648-lgtm/RustGL/releases/download/v0.3.0-gurkha.17/rustgl-64bit-0.3.0-gurkha.17.apk',
     'eadb82e23b7728bf3ce2dfb16f0045298dda5c0eb09925362216345a9d480f83', 'librustgl.so', {'arm64-v8a', 'x86_64'}),
    ('https://github.com/MobileGL-Dev/MobileGlues-release/releases/download/V2.0.1.1/MobileGlues_2.0.1.1.apk',
     '63dce6e928b4089f3efcac972bd930efe508fa7ea9ca8ead5d6900bcbd6f76a0', 'libmobileglues.so', {'arm64-v8a'}),
]
ALLOWED = {'arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64'}

def download(url, lib):
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={'User-Agent': 'Orbit-Launcher-build'})
            with urllib.request.urlopen(request, timeout=90) as response:
                return response.read(30 * 1024 * 1024 + 1)
        except (OSError, urllib.error.URLError) as exc:
            if isinstance(exc, urllib.error.HTTPError) and exc.code == 404:
                raise RuntimeError(f'{lib}: pinned upstream release is missing (HTTP 404). Restore the original release and corresponding source; refusing to publish an incomplete build.') from exc
            if attempt == 2:
                raise RuntimeError(f'{lib}: could not download pinned release after 3 attempts: {exc}') from exc
            time.sleep(2 ** attempt)


def main():
    # Remove only old generated Proton libraries, so incremental local builds
    # do not accidentally package the withdrawn release.
    for abi in ALLOWED:
        (DEST / abi / 'libpowervr.so').unlink(missing_ok=True)
    for url, expected, lib, required in ASSETS:
        data = download(url, lib)
        if len(data) > 30 * 1024 * 1024 or hashlib.sha256(data).hexdigest() != expected:
            raise RuntimeError('Renderer artifact failed SHA-256 verification: ' + lib)
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            found = set()
            for abi in ALLOWED:
                name = f'lib/{abi}/{lib}'
                if name not in archive.namelist():
                    continue
                info = archive.getinfo(name)
                if info.file_size > 25 * 1024 * 1024:
                    raise RuntimeError('Renderer library unexpectedly large: ' + name)
                target = DEST / abi / lib
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(archive.read(info))
                found.add(abi)
            if not required.issubset(found):
                raise RuntimeError(f'{lib} missing required ABIs: {required - found}')
            print(f'{lib}: {", ".join(sorted(found))}')

if __name__ == '__main__':
    try:
        main()
    except Exception as exc:
        # Surface the precise failure in GitHub checks even when raw logs are inaccessible.
        print('::error::' + str(exc).replace('%', '%25').replace('\n', '%0A').replace('\r', '%0D'))
        raise
