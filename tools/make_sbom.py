#!/usr/bin/env python3
# AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
# Copyright (C) 2026 eminesrefakbay
# SPDX-License-Identifier: GPL-3.0-or-later
# With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

"""Writes a software bill of materials (CycloneDX 1.5, JSON) for a release: AX-HUD itself, the RadioMaster SDK and Qt libraries that are copied
into the APK (with the SHA-256 of every file and the SDK commit they come from), the Kotlin standard library and the fonts.
usage: python3 tools/make_sbom.py --version 1.17.8 --sdk-repo URL --sdk-commit SHA --libs app/src/main/jniLibs/arm64-v8a --out dist/ax-hud.sbom.cdx.json
The list of components is the one in THIRD_PARTY_NOTICES.md; the hashes are read from the files, so the file says what the build really used."""
import argparse, datetime, hashlib, json, os, re, sys, uuid

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')

def sha256(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()

def component(name, version, kind='library', **extra):
    c = {'type': kind, 'name': name, 'version': version, 'bom-ref': '%s@%s' % (name, version)}
    c.update(extra)
    return c

def kotlin_version():
    for name in ('build.gradle.kts', 'settings.gradle.kts', 'gradle/libs.versions.toml'):
        p = os.path.join(ROOT, name)
        if os.path.exists(p):
            m = re.search(r'org\.jetbrains\.kotlin\.android["\')\s]+version\s*["\']([0-9][^"\']*)["\']', open(p, encoding='utf-8').read())
            if m:
                return m.group(1)
    return 'unknown'

def build(version, sdk_repo, sdk_commit, libs_dir, now):
    comps = []
    sdk_ref = sdk_repo + '/tree/' + sdk_commit if sdk_repo and sdk_commit else None
    if libs_dir and os.path.isdir(libs_dir):
        for fname in sorted(os.listdir(libs_dir)):
            path = os.path.join(libs_dir, fname)
            if not fname.endswith('.so'):
                continue
            is_sdk = fname.startswith('librmAxSdk1')
            c = component(fname, sdk_commit[:7] if sdk_commit else 'unknown',
                          supplier={'name': 'RadioMaster' if is_sdk else 'The Qt Company'},
                          hashes=[{'alg': 'SHA-256', 'content': sha256(path)}],
                          licenses=[{'license': {'name': 'RadioMaster SDK License' if is_sdk else 'LGPL-3.0-only (Qt)'}}],
                          description='Copied unchanged into the APK from the SDK repository at the commit named in the version.')
            if sdk_ref:
                c['externalReferences'] = [{'type': 'vcs', 'url': sdk_ref}]
            comps.append(c)
    comps.append(component('kotlin-stdlib', kotlin_version(), supplier={'name': 'JetBrains s.r.o.'},
                           licenses=[{'license': {'id': 'Apache-2.0'}}]))
    fonts = os.path.join(ROOT, 'app/src/main/assets/fonts')
    fonts_lic = {'Manrope': 'OFL-1.1', 'Teko': 'OFL-1.1', 'NotoSansSC': 'OFL-1.1'}
    if os.path.isdir(fonts):
        for fname in sorted(os.listdir(fonts)):
            fam = next((k for k in fonts_lic if fname.startswith(k)), None)
            if fam and fname.endswith('.ttf'):
                comps.append(component(fname, 'subset', kind='data', hashes=[{'alg': 'SHA-256', 'content': sha256(os.path.join(fonts, fname))}],
                                       licenses=[{'license': {'id': fonts_lic[fam]}}]))
    app = component('AX-HUD', version, kind='application', supplier={'name': 'eminesrefakbay'},
                    licenses=[{'license': {'id': 'GPL-3.0-or-later'}}],
                    externalReferences=[{'type': 'vcs', 'url': 'https://github.com/eminesrefakbay/AXHUD'}])
    return {
        'bomFormat': 'CycloneDX', 'specVersion': '1.5', 'version': 1,
        'serialNumber': 'urn:uuid:' + str(uuid.uuid4()),
        'metadata': {'timestamp': now, 'component': app,
                     'tools': [{'vendor': 'AX-HUD', 'name': 'tools/make_sbom.py'}]},
        'components': comps,
        'dependencies': [{'ref': app['bom-ref'], 'dependsOn': [c['bom-ref'] for c in comps]}],
    }

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--version', required=True)
    ap.add_argument('--sdk-repo', default='')
    ap.add_argument('--sdk-commit', default='')
    ap.add_argument('--libs', default='')
    ap.add_argument('--out', required=True)
    a = ap.parse_args()
    now = datetime.datetime.now(datetime.timezone.utc).strftime('%Y-%m-%dT%H:%M:%SZ')
    bom = build(a.version, a.sdk_repo, a.sdk_commit, a.libs, now)
    os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
    with open(a.out, 'w', encoding='utf-8') as f:
        json.dump(bom, f, indent=2)
        f.write('\n')
    print('wrote %s: %d components' % (a.out, len(bom['components'])))

if __name__ == '__main__':
    sys.exit(main())
