#!/usr/bin/env python3
"""Build a local, reversible Y2 system-only test image from the live readback."""

import argparse
import hashlib
import shutil
import subprocess
import tempfile
from pathlib import Path


CURRENT_SYSTEM_SHA256 = "b55956b847a2586ade139fa29a95395fff3710a6d9cd32071da1a021d47b3369"
DEBUGFS = Path("/opt/homebrew/opt/e2fsprogs/sbin/debugfs")


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(4 * 1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def dump(image: Path, internal: str, target: Path) -> None:
    subprocess.run([str(DEBUGFS), "-R", f'dump {internal} "{target}"', str(image)],
                   check=True, capture_output=True, text=True)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", type=Path, required=True)
    parser.add_argument("--apk", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if sha256(args.base) != CURRENT_SYSTEM_SHA256:
        raise SystemExit("Base image does not match the verified current Y2 system")
    if args.output.exists():
        raise SystemExit("Output already exists; choose a new candidate directory")
    args.output.mkdir(parents=True)
    target = args.output / "system.img"
    shutil.copyfile(args.base, target)
    with tempfile.TemporaryDirectory(prefix="y2-system-build-") as temp:
        temp = Path(temp)
        old_prop = temp / "build.prop.old"
        new_prop = temp / "build.prop"
        verify_prop = temp / "build.prop.verify"
        verify_apk = temp / "Y2ThemePlayer.verify.apk"
        commands = temp / "patch.debugfs"
        dump(target, "/build.prop", old_prop)
        lines = [line for line in old_prop.read_text().splitlines()
                 if not line.startswith("persist.sys.usb.config=")]
        new_prop.write_text("\n".join(lines + ["persist.sys.usb.config=adb"]) + "\n")
        commands.write_text("\n".join([
            "rm /build.prop",
            f'write "{new_prop}" /build.prop',
            "set_inode_field /build.prop mode 0100644",
            "set_inode_field /build.prop uid 0",
            "set_inode_field /build.prop gid 0",
            f'write "{args.apk.resolve()}" /priv-app/Y2ThemePlayer.apk',
            "set_inode_field /priv-app/Y2ThemePlayer.apk mode 0100644",
            "set_inode_field /priv-app/Y2ThemePlayer.apk uid 0",
            "set_inode_field /priv-app/Y2ThemePlayer.apk gid 0",
        ]) + "\n")
        subprocess.run([str(DEBUGFS), "-w", "-f", str(commands), str(target)],
                       check=True, capture_output=True, text=True)
        dump(target, "/build.prop", verify_prop)
        dump(target, "/priv-app/Y2ThemePlayer.apk", verify_apk)
        if "persist.sys.usb.config=adb" not in verify_prop.read_text().splitlines():
            raise SystemExit("ADB property verification failed")
        if sha256(verify_apk) != sha256(args.apk):
            raise SystemExit("Embedded APK verification failed")
        check = subprocess.run([str(DEBUGFS.with_name("e2fsck")), "-fn", str(target)],
                               capture_output=True, text=True)
        if check.returncode not in (0, 1):
            raise SystemExit(f"Filesystem check failed: {check.returncode}\n{check.stdout}\n{check.stderr}")
    (args.output / "SHA256SUMS").write_text(f"{sha256(target)}  system.img\n")
    print(target)
    print((args.output / "SHA256SUMS").read_text().strip())


if __name__ == "__main__":
    main()
