"""Prepare verified public inputs, then run the local TTC stack."""
from pathlib import Path
import argparse
import hashlib
import os
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
engine = "6a0c2a818cc15f594989fff06c446884fb2026f3"
stock = "MegaMek-0.51.02.1.tar.gz"
checksum = "d71d939b26c832d32f138e2e180691f5e6d7d5b9e1eb374d93d90051579ff28c"


def run(*args):
    subprocess.run(args, check=True)


def prepare():
    cache = root/"runtime/playtest"
    cache.mkdir(parents=True, exist_ok=True)
    archive = cache/stock
    with tempfile.TemporaryDirectory(dir=cache.parent) as tmp:
        source = Path(tmp)
        asset = archive if archive.exists() else source/stock
        if not archive.exists():
            run("curl", "--fail", "--location", "--retry", "3", "--output", asset,
                "https://github.com/MegaMek/megamek/releases/download/v0.51.02.1/"+stock)
        with asset.open("rb") as stream:
            if hashlib.file_digest(stream, "sha256").hexdigest() != checksum:
                raise SystemExit(f"Unexpected download checksum. Move {asset} aside and retry.")
        if asset != archive:
            asset.replace(archive)
        repo = cache.parent/"engine"
        if not repo.exists():
            run("git", "clone", "--no-checkout", "--depth", "1", "--branch", "ttc-beta-gold",
                "https://github.com/FoxFang/megamek.git", repo)
        run("git", "-C", repo, "archive", "--format=tar", "--output", source/"engine.tar",
            engine, "megamek/src", "megamek/resources")
        (source/"engine.tar").replace(cache/"engine.tar")


if __name__ == "__main__":
    os.chdir(root)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8081)
    parser.add_argument("--prepare-only", action="store_true")
    args = parser.parse_args()
    if not 1 <= args.port <= 65535:
        parser.error("Invalid port")
    prepare()
    if not args.prepare_only:
        os.environ["TTC_PORT"] = str(args.port)
        run("docker", "compose", "-f", "compose.playtest.yml", "up", "--build", "-d",
            "--wait", "--wait-timeout", "300")
        print(f"TTC ready at http://127.0.0.1:{args.port}/")
