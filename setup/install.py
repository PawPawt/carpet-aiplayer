"""Install only selected per-user runtimes. Python 3.11+, Windows x64."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import sys
import tarfile
import tempfile
import urllib.request
import zipfile

HERE = Path(__file__).resolve().parent
SPEC = json.loads((HERE / "runtime.json").read_text(encoding="utf-8"))
BASE = "https://github.com/ggml-org/llama.cpp/releases/download/b13368/"
ARCHIVES = {
    "cpu": [
        (BASE + "llama-b13368-bin-win-cpu-x64.zip",
         "6ddc1b22f4d41c191097cb1474e6ccc64d76f006c2b178cb04c61e64cddc103f"),
    ],
    "cuda": [
        (BASE + "llama-b13368-bin-win-cuda-13.5-x64.zip",
         "587ec596e095bfdfa796197e47a8cd7116e580bf654d853f46fa5dd6e4efe70e"),
        (BASE + "cudart-llama-bin-win-cuda-13.5-x64.zip",
         "c2bf4cc202bfbaaa7a0b75f5082457c3811326947bb216059b72839d844e9cba"),
    ],
    "voice": [
        ("https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"
         "kokoro-int8-multi-lang-v1_1.tar.bz2",
         "259c9c8bc906d6078e4e0570421885dabb68b539c2f970fcbb890a58eeaf3e9c"),
        ("https://files.pythonhosted.org/packages/17/1c/c257f40d17c228c627961f7d65fbb2aa4397c7393cb6779b99eeb32f9947/"
         "sherpa_onnx_core-2.0.4-py3-none-win_amd64.whl",
         "c4ae7a06bedc35b52f1278c2dbddd5d33758ae0573a11357bcf87577c8502574"),
    ],
}


def verify(path, expected):
    with path.open("rb") as f:
        if hashlib.file_digest(f, "sha256").hexdigest() != expected:
            raise ValueError(f"SHA-256 mismatch: {path.name}")


def fetch(url, expected, temp, offline):
    name = url.rsplit("/", 1)[1]
    if offline:
        path = offline / name
    else:
        path = temp / name
        print("Downloading", name, flush=True)
        req = urllib.request.Request(url, headers={"User-Agent": "carpet-aiplayer-setup"})
        with urllib.request.urlopen(req, timeout=90) as r, path.open("xb") as f:
            if r.status != 200 or not r.geturl().startswith("https://"):
                raise ValueError("Expected a full HTTPS download")
            shutil.copyfileobj(r, f, 1024 * 1024)
    verify(path, expected)
    return path


def unpack(archive, stage, wanted):
    # Only copy named regular files. Archive paths never become destination paths.
    if archive.name.endswith(".tar.bz2"):
        with tarfile.open(archive, "r|bz2") as t:
            for entry in t:
                name = Path(entry.name).name
                if entry.name == "kokoro-int8-multi-lang-v1_1/" + name and name in wanted and entry.isfile():
                    with t.extractfile(entry) as f, (stage / name).open("xb") as out:
                        shutil.copyfileobj(f, out)
    else:
        with zipfile.ZipFile(archive) as z:
            for entry in z.infolist():
                name = Path(entry.filename).name
                if entry.is_dir() or name not in wanted:
                    continue
                if archive.suffix == ".whl" and entry.filename != "sherpa_onnx/lib/" + name:
                    continue
                with z.open(entry) as f, (stage / name).open("xb") as out:
                    shutil.copyfileobj(f, out)


def check_path(path):
    if path.is_symlink() or path.resolve() != path:
        raise ValueError(f"Redirected path: {path}. Run from a normal Windows terminal.")


def install(root, parts, *, check=False, offline=None):
    root = root.absolute()
    check_path(root)
    missing = {}
    for part in parts:
        spec = SPEC[part]
        target = root / spec["folder"]
        check_path(target)
        missing[part] = []
        for name, digest in spec["files"].items():
            if Path(name).name != name or name in ("", ".", ".."):
                raise ValueError("Invalid runtime file name")
            p = target / name
            check_path(p)
            if p.exists():
                verify(p, digest)  # A different existing version is never overwritten.
            else:
                missing[part].append(name)
        print(part, "missing:", len(missing[part]), "of", len(spec["files"]))
    if not any(missing.values()):
        return
    if check:
        raise ValueError("Incomplete installation")
    if "voice" in parts and missing["voice"]:
        verify(HERE / "voice.exe", SPEC["voice"]["files"]["voice.exe"])
    root.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="setup-", dir=root) as tmp:
        temp = Path(tmp)
        check_path(temp)
        todo = []
        for part, names in missing.items():
            if not names:
                continue
            spec = SPEC[part]
            stage = temp / part
            stage.mkdir()
            for url, digest in ARCHIVES[part]:
                unpack(fetch(url, digest, temp, offline), stage, spec["files"])
            if part == "voice":
                shutil.copyfile(HERE / "voice.exe", stage / "voice.exe")
            for name, digest in spec["files"].items():
                verify(stage / name, digest)
                if name in names:
                    todo.append((stage / name, root / spec["folder"] / name, digest))
        for source, dest, digest in sorted(todo, key=lambda row: row[0].suffix == ".exe"):
            dest.parent.mkdir(exist_ok=True, parents=True)
            check_path(dest)
            # Atomic, same-volume publication. Never overwrite, even on a concurrent install.
            if os.name == "nt":
                source.rename(dest)
            else:
                os.link(source, dest)
            check_path(dest)
            verify(dest, digest)
        print("Installed and verified", len(todo), "files.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("parts", choices=tuple(SPEC), nargs="+")
    parser.add_argument("--check", action="store_true", help="Verify only. No installation or network.")
    parser.add_argument("--offline", type=Path, help="Use official archives from this folder. No network.")
    parser.add_argument("--root", type=Path, help="Override CarpetCompanion root for testing.")
    args = parser.parse_args()
    if sys.version_info < (3, 11):
        parser.error("Python 3.11+ required")
    if not args.root and (os.name != "nt" or not os.getenv("LOCALAPPDATA")):
        parser.error("Windows x64 required")
    try:
        install(args.root or Path(os.environ["LOCALAPPDATA"]) / "CarpetCompanion",
                args.parts, check=args.check, offline=args.offline)
    except (OSError, ValueError, tarfile.TarError, zipfile.BadZipFile) as exc:
        sys.exit(f"Installation stopped: {exc}")

