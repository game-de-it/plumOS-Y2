#!/usr/bin/env python3
"""Package the Y2 3.2.8 system and plumOS logo for Updater CE."""

import argparse
import hashlib
import re
import zipfile
from pathlib import Path


def sha256(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(4 * 1024 * 1024), b''):
            h.update(block)
    return h.hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--scatter', type=Path, required=True)
    parser.add_argument('--system', type=Path, required=True)
    parser.add_argument('--logo', type=Path, required=True)
    parser.add_argument('--version', required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if not re.fullmatch(r'\d+\.\d+\.\d+', args.version):
        raise SystemExit('Version must be numeric, for example 0.1.1')
    if args.output.exists():
        raise SystemExit('Output already exists')
    if args.system.stat().st_size != 0x33400000 or args.logo.stat().st_size >= 0x300000:
        raise SystemExit('Unexpected Y2 partition image size')
    selected = set()
    blocks = re.split(r'(?=^- partition_index:)', args.scatter.read_text(), flags=re.MULTILINE)
    result = []
    for block in blocks:
        match = re.search(r'^\s*partition_name:\s*(\S+)', block, flags=re.MULTILINE)
        if match:
            name = match.group(1)
            enabled = name in {'LOGO', 'ANDROID'}
            if enabled:
                selected.add(name)
            block = re.sub(r'(?m)^(\s*is_download:\s*)\S+',
                           lambda m: m.group(1) + str(enabled).lower(), block)
            if name == 'LOGO':
                block = re.sub(r'(?m)^(\s*file_name:\s*)\S+', r'\g<1>logo.bin', block)
            if name == 'ANDROID':
                block = re.sub(r'(?m)^(\s*file_name:\s*)\S+', r'\g<1>system.img', block)
        result.append(block)
    scatter = ''.join(result)
    if selected != {'LOGO', 'ANDROID'}:
        raise SystemExit(f'Unexpected selected partitions: {selected}')
    if 'physical_start_addr: 0x4400000' not in scatter or 'physical_start_addr: 0x5180000' not in scatter:
        raise SystemExit('Unexpected Y2 partition layout')
    sums = f'{sha256(args.logo)}  logo.bin\n{sha256(args.system)}  system.img\n'
    with zipfile.ZipFile(args.output, 'w', compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('MT6582_Android_scatter.txt', scatter)
        archive.write(args.logo, 'logo.bin')
        archive.write(args.system, 'system.img')
        archive.writestr('SHA256SUMS', sums)
        archive.writestr('README.txt',
                         f'plumOS-Y2 v{args.version} for Y2 stock 3.2.8.\n'
                         'Updater CE Install from File: LOGO and ANDROID only.\n'
                         'No boot, preloader, recovery or userdata partition is selected.\n'
                         'Back up music and keep the original firmware for recovery.\n')
        archive.writestr('fw_package.ini',
                         f'[Firmware]\nsoftware_name = plumOS Y2\nversion = {args.version}\n'
                         'target_model = Y2\ntarget_type = Stock\n'
                         'description = plumOS Y2 player and boot logo based on stock 3.2.8\n'
                         'enabled = true\n')
    with zipfile.ZipFile(args.output) as archive:
        if archive.testzip() is not None:
            raise SystemExit('Archive integrity failure')
        if archive.read('SHA256SUMS').decode() != sums:
            raise SystemExit('Archive checksums mismatch')
    print(args.output)
    print(sums, end='')


if __name__ == '__main__':
    main()
