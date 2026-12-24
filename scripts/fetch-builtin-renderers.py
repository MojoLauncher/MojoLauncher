#!/usr/bin/env python3
"""Fetch pinned upstream binaries into ignored Gradle build output (not source control)."""
import argparse
import hashlib
import struct
import io
import time
import urllib.error
from pathlib import Path
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'app_mojo/build/orbit-renderers/jniLibs'
ASSETS = [
    ('https://github.com/MobileGL-Dev/MobileGlues-release/releases/download/V2.0.1.1/MobileGlues_2.0.1.1.apk',
     '63dce6e928b4089f3efcac972bd930efe508fa7ea9ca8ead5d6900bcbd6f76a0', 'libmobileglues.so', {'arm64-v8a'}),
]
ALLOWED = {'arm64-v8a', 'armeabi-v7a', 'x86', 'x86_64'}
RUSTGL_ARTIFACT_SHA256 = '29a7a215ce5a67d2a5571507f29c16dd90f2facf1e4501f3045f6d7e2d648ede'
RUSTGL_ABIS = {'arm64-v8a': (2, 183), 'armeabi-v7a': (1, 40), 'x86': (1, 3), 'x86_64': (2, 62)}


def stage_rustgl(path):
    data = path.read_bytes()
    if len(data) > 30 * 1024 * 1024 or hashlib.sha256(data).hexdigest() != RUSTGL_ARTIFACT_SHA256:
        raise RuntimeError('RustGL CI artifact failed SHA-256 verification')
    libraries = {}
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        for abi, (elf_class, machine) in RUSTGL_ABIS.items():
            name = f'{abi}/librust_gl.so'
            matches = [info for info in archive.infolist() if info.filename == name]
            if len(matches) != 1 or matches[0].file_size > 25 * 1024 * 1024:
                raise RuntimeError(f'Missing, duplicate or oversized RustGL library: {name}')
            library = archive.read(matches[0])
            if len(library) < 20 or library[:4] != b'\x7fELF' or library[4] != elf_class or library[5] != 1 or struct.unpack_from('<H', library, 18)[0] != machine:
                raise RuntimeError(f'Incorrect ELF architecture: {name}')
            libraries[abi] = library
    for abi, library in libraries.items():
        target = DEST / abi / 'librustgl.so'
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(library)
    print('librustgl.so: ' + ', '.join(sorted(libraries)))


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
    parser = argparse.ArgumentParser()
    parser.add_argument('--rustgl-artifact', required=True, type=Path,
                        help='Pinned RustGL native-libraries artifact ZIP')
    args = parser.parse_args()
    stage_rustgl(args.rustgl_artifact)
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
