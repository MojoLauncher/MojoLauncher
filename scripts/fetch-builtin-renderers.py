#!/usr/bin/env python3
"""Fetch pinned upstream binaries into ignored Gradle build output (not source control)."""
import hashlib
import io
from pathlib import Path
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'app_mojo/build/orbit-renderers/jniLibs'
ASSETS = [
    ('https://github.com/kushaladhikari982648-lgtm/proton-renderer/releases/download/v1.0/powervr-multi-launcher.apk',
     '69e3fdb8965a1a36753198a0c0c90e0e2d77929ced3966a369d1147aa00b1733', 'libpowervr.so', {'arm64-v8a', 'armeabi-v7a'}),
    ('https://github.com/MobileGL-Dev/MobileGlues-release/releases/download/V2.0.1.1/MobileGlues_2.0.1.1.apk',
     '63dce6e928b4089f3efcac972bd930efe508fa7ea9ca8ead5d6900bcbd6f76a0', 'libmobileglues.so', {'arm64-v8a'}),
]
ALLOWED = {'arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64'}

def main():
    for url, expected, lib, required in ASSETS:
        request = urllib.request.Request(url, headers={'User-Agent': 'Orbit-Launcher-build'})
        with urllib.request.urlopen(request, timeout=90) as response:
            data = response.read(30 * 1024 * 1024 + 1)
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
    main()
