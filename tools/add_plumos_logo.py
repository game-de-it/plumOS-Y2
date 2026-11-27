#!/usr/bin/env python3
"""Add the plumOS boot logo to a verified Y2 system candidate and LOGO image."""

import argparse
import array
import hashlib
import struct
import subprocess
import sys
import tempfile
import zipfile
import zlib
from pathlib import Path

from PIL import Image

DEBUGFS = Path('/opt/homebrew/opt/e2fsprogs/sbin/debugfs')
LOGO_OFFSET = 0x5800000  # Verified linear offset in the Y2 3.2.8 readback.
LOGO_SIZE = 0x300000


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(4 * 1024 * 1024), b''):
            h.update(block)
    return h.hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--readback', type=Path, required=True)
    parser.add_argument('--system', type=Path, required=True)
    parser.add_argument('--image', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists():
        raise SystemExit('Output already exists')
    image = Image.open(args.image).convert('RGB').resize((480, 360), Image.Resampling.LANCZOS)
    pixels = array.array('H', (((r >> 3) << 11) | ((g >> 2) << 5) | (b >> 3)
                               for r, g, b in image.getdata()))
    if sys.byteorder != 'little':
        pixels.byteswap()
    raw = pixels.tobytes()
    assert len(raw) == 480 * 360 * 2
    with args.readback.open('rb') as stream:
        stream.seek(LOGO_OFFSET)
        original = stream.read(LOGO_SIZE)
    assert struct.unpack_from('<I', original)[0] == 0x58881688
    count, size = struct.unpack_from('<II', original, 512)
    assert count == 39 and 0 < size < LOGO_SIZE - 512
    offsets = struct.unpack_from('<' + 'I' * count, original, 520)
    entries = [original[512 + offsets[i]:512 + (offsets[i + 1] if i + 1 < count else size)]
               for i in range(count)]
    for i in (0, 38):
        assert len(zlib.decompress(entries[i])) == len(raw)
        entries[i] = zlib.compress(raw, 9)
    new_offsets = []
    position = 8 + 4 * count
    for entry in entries:
        new_offsets.append(position)
        position += len(entry)
    payload = struct.pack('<II', count, position) + struct.pack('<' + 'I' * count, *new_offsets) + b''.join(entries)
    header = bytearray(original[:512])
    struct.pack_into('<I', header, 4, len(payload))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_bytes(header + payload)
    assert args.output.stat().st_size < LOGO_SIZE
    with tempfile.TemporaryDirectory(prefix='y2-plumos-logo-') as tmp:
        tmp = Path(tmp)
        png = tmp / 'logo.png'
        image.save(png)
        animation = tmp / 'bootanimation.zip'
        with zipfile.ZipFile(animation, 'w', compression=zipfile.ZIP_STORED) as archive:
            archive.writestr('desc.txt', '480 360 1\np 0 0 part0\n')
            archive.write(png, 'part0/00000.png')
        commands = tmp / 'branding.debugfs'
        commands.write_text('\n'.join([
            'rm /media/bootanimation.zip',
            f'write "{animation}" /media/bootanimation.zip',
            'set_inode_field /media/bootanimation.zip mode 0100644',
            'set_inode_field /media/bootanimation.zip uid 0',
            'set_inode_field /media/bootanimation.zip gid 0',
        ]) + '\n')
        subprocess.run([str(DEBUGFS), '-w', '-f', str(commands), str(args.system)], check=True)
        check = subprocess.run([str(DEBUGFS.with_name('e2fsck')), '-fn', str(args.system)],
                               capture_output=True, text=True)
        if check.returncode not in (0, 1):
            raise SystemExit(check.stdout + check.stderr)
        extracted = tmp / 'verify.zip'
        subprocess.run([str(DEBUGFS), '-R', f'dump /media/bootanimation.zip "{extracted}"',
                        str(args.system)], check=True, capture_output=True)
        with zipfile.ZipFile(extracted) as archive:
            assert archive.read('part0/00000.png') == png.read_bytes()
    (args.system.parent / 'SHA256SUMS').write_text(f'{digest(args.system)}  system.img\n')
    print(f'logo.bin {digest(args.output)}')
    print(f'system.img {digest(args.system)}')


if __name__ == '__main__':
    main()
