#!/usr/bin/env python3
# AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
# Copyright (C) 2026 eminesrefakbay
# SPDX-License-Identifier: GPL-3.0-or-later
# With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

"""Checks that the serial lock patch (app/src/main/cpp/serial_lock_patch.cpp) fits a given libQt6SerialPort_arm64-v8a.so.

The patch turns two instructions at fixed offsets into no-ops, and does nothing at all if they are not exactly what it expects. This script
reads the same two words from the file, so a change of the SDK (a new SDK_COMMIT in the CI workflow) is noticed in CI and not first on the radio.
usage: python3 tools/check_serial_patch.py path/to/libQt6SerialPort_arm64-v8a.so
exit 0 = both instructions match, 1 = they do not (or the file is not an ARM64 ELF)."""
import os, re, struct, sys

HERE = os.path.dirname(os.path.abspath(__file__))
SOURCE = os.path.join(HERE, '..', 'app', 'src', 'main', 'cpp', 'serial_lock_patch.cpp')

def sites_from_source():
    """The (offset, expected word) pairs, read from the C++ file itself so the two cannot drift apart."""
    text = open(SOURCE, encoding='utf-8').read()
    found = [(int(a, 16), int(b, 16)) for a, b in re.findall(r'\{\s*(0x[0-9a-fA-F]+)\s*,\s*(0x[0-9a-fA-F]+)u\s*\}', text)]
    if len(found) != 2:
        sys.exit('could not find the two patch sites in serial_lock_patch.cpp (found %d)' % len(found))
    return found

def word_at(data, vaddr):
    """The 32-bit little-endian word at a virtual address of an ELF64 file (offsets in the patch are relative to the load base)."""
    if data[:4] != b'\x7fELF' or data[4] != 2 or data[5] != 1:
        raise ValueError('not a little-endian ELF64 file')
    machine = struct.unpack_from('<H', data, 18)[0]
    if machine != 183:
        raise ValueError('not an ARM64 (AArch64) library, machine=%d' % machine)
    phoff = struct.unpack_from('<Q', data, 32)[0]
    phentsize, phnum = struct.unpack_from('<HH', data, 54)
    for i in range(phnum):
        p_type, _flags, p_offset, p_vaddr, _paddr, p_filesz, _memsz, _align = struct.unpack_from('<IIQQQQQQ', data, phoff + i * phentsize)
        if p_type == 1 and p_vaddr <= vaddr < p_vaddr + p_filesz:       # PT_LOAD
            return struct.unpack_from('<I', data, p_offset + (vaddr - p_vaddr))[0]
    raise ValueError('address 0x%x is in no loadable segment' % vaddr)

def main(path):
    data = open(path, 'rb').read()
    ok = True
    for offset, expect in sites_from_source():
        try:
            got = word_at(data, offset)
        except ValueError as e:
            print('FAIL: %s' % e)
            return 1
        same = got == expect
        ok = ok and same
        print('%s +0x%x: found 0x%08x, the patch expects 0x%08x' % ('ok  ' if same else 'FAIL', offset, got, expect))
    print('the serial lock patch fits this library' if ok else
          'the serial lock patch does NOT fit this library: the app would run without it. Find the new offsets (see docs/troubleshooting.md) before using this SDK.')
    return 0 if ok else 1

if __name__ == '__main__':
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    sys.exit(main(sys.argv[1]))
