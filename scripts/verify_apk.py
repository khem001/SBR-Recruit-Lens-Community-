#!/usr/bin/env python3
"""Fail closed for missing 64-bit native libraries or under-aligned ELF LOAD segments."""
import argparse, struct, zipfile, pathlib, json, hashlib

ABIS = {'arm64-v8a': 183, 'x86_64': 62}

def check_elf(data, machine):
    if len(data) < 64 or data[:6] != b'\x7fELF\x02\x01':
        raise ValueError('expected little-endian ELF64')
    if struct.unpack_from('<H', data, 18)[0] != machine:
        raise ValueError('ELF machine mismatch')
    phoff = struct.unpack_from('<Q', data, 32)[0]
    entsize, count = struct.unpack_from('<HH', data, 54)
    if entsize < 56 or not count or phoff + entsize * count > len(data):
        raise ValueError('invalid program header table')
    loads = 0
    for i in range(count):
        off = phoff + i * entsize
        typ, flags, foff, vaddr, paddr, filesz, memsz, align = struct.unpack_from('<IIQQQQQQ', data, off)
        if typ == 1:
            loads += 1
            if align < 16384 or align & (align - 1) or (vaddr-foff) % 16384 or filesz > memsz or foff + filesz > len(data):
                raise ValueError('invalid or under-aligned PT_LOAD segment')
    if not loads: raise ValueError('no PT_LOAD segment')
    return loads

def verify(path):
    found = {abi: [] for abi in ABIS}
    with zipfile.ZipFile(path) as z:
        names = z.namelist()
        if len(names) != len(set(names)): raise ValueError('duplicate ZIP entries')
        for required in ['AndroidManifest.xml','classes.dex']:
            if required not in names: raise ValueError('missing ' + required)
        for n in names:
            if not n.startswith('lib/') or not n.endswith('.so'): continue
            parts = n.split('/')
            if len(parts) != 3 or parts[1] not in ABIS: raise ValueError('unexpected native library: ' + n)
            abi = parts[1]
            try: loads = check_elf(z.read(n), ABIS[abi])
            except ValueError as e: raise ValueError(f'{n}: {e}') from e
            found[abi].append({'library': n, 'load_segments': loads})
        for abi, libs in found.items():
            if not libs: raise ValueError('missing native libraries for ' + abi)
    with open(path,'rb') as f: digest = hashlib.file_digest(f,'sha256').hexdigest()
    return {'apk':pathlib.Path(path).name,'sha256':digest,'native_elf_checks':found}

if __name__ == '__main__':
    p = argparse.ArgumentParser(); p.add_argument('apk'); args = p.parse_args()
    print(json.dumps(verify(args.apk), indent=2))
