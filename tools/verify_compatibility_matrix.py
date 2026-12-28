"""Verify a pinned NeoForge mods directory or stage a fresh isolated test set."""
import argparse
import hashlib
import json
import shutil
import sys
from pathlib import Path

LOCK = Path(__file__).with_name("compatibility-lock.json")


def verify(directory, jars):
    if not directory.is_dir():
        raise ValueError(f"missing directory: {directory}")
    actual = {p.name for p in directory.iterdir() if p.suffix.lower() == ".jar"}
    expected = {item["file"] for item in jars.values()}
    if len(jars) != len({f.casefold() for f in expected}) or any(
        Path(f).name != f or "/" in f or "\\" in f or not f.lower().endswith(".jar") for f in expected
    ):
        raise ValueError("invalid or duplicate filename in lock")
    if expected != actual:
        raise ValueError(f"missing={sorted(expected-actual)} extra={sorted(actual-expected)}")
    for item in jars.values():
        path = directory / item["file"]
        if path.is_symlink() or not path.is_file():
            raise ValueError(f"not a regular file: {path}")
        with path.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha256").hexdigest()
        if digest != item["sha256"]:
            raise ValueError(f"SHA-256 mismatch: {path.name}")


def profile(config, name, control):
    all_jars = config["jars"]
    keys = set(all_jars) if name == "full" else set(config["base"] + config["profiles"][name])
    if control:
        keys.remove("ae2lpt")
    return {key: all_jars[key] for key in sorted(keys)}


def check_pcl(directory, generation, loader):
    """Check the self-contained PCL installations used for matrix validation."""
    root = directory.parent
    if directory.name.lower() != "mods":
        raise ValueError("expected an instance mods directory")
    version = root / (root.name + ".json")
    metadata = json.loads(version.read_text(encoding="utf-8-sig"))
    arguments = metadata["arguments"]["game"]
    if not isinstance(arguments, list):
        raise ValueError(f"expected a list of game arguments in {version.name}")
    for flag, expected in (("--fml.mcVersion", generation), ("--fml.neoForgeVersion", loader)):
        if arguments.count(flag) != 1:
            raise ValueError(f"expected one {flag} in {version.name}")
        index = arguments.index(flag) + 1
        if index >= len(arguments) or arguments[index] != expected:
            raise ValueError(f"expected {flag} {expected} in {version.name}")
    settings = (root / "PCL" / "Setup.ini").read_text(encoding="utf-8-sig")
    flags = [line.partition(":")[2].strip().lower() for line in settings.splitlines()
             if line.partition(":")[0].strip().lower() == "versionargumentindiev2"]
    if flags != ["true"]:
        raise ValueError(f"expected instance isolation enabled in {root.name}/PCL/Setup.ini")


def main():
    data = json.loads(LOCK.read_text(encoding="utf-8"))
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("generation", choices=data)
    cli.add_argument("mods", type=Path)
    cli.add_argument("--profile", default="full")
    cli.add_argument("--control", action="store_true", help="omit AE2LPT for upstream controls")
    cli.add_argument("--pcl", action="store_true",
                     help="also check the source PCL instance's MC, NeoForge and isolation settings")
    cli.add_argument("--stage", type=Path, help="create a new game directory from the full set")
    args = cli.parse_args()
    config = data[args.generation]
    if args.profile != "full" and args.profile not in config["profiles"]:
        cli.error("unknown profile, available: full, " + ", ".join(config["profiles"]))
    selected = profile(config, args.profile, args.control)
    target = args.mods.resolve(strict=True)
    if args.pcl:
        check_pcl(target, args.generation, config["loader"])
        print(f"Verified PCL instance {target.parent.name} with NeoForge {config['loader']}")
    if args.stage:
        dest = args.stage.resolve()
        if dest.is_relative_to(target):
            cli.error("stage must be outside the source mods directory")
        verify(target, config["jars"])
        dest.mkdir(parents=True, exist_ok=False)
        staged = dest / "mods"
        staged.mkdir()
        for item in selected.values():
            shutil.copyfile(target / item["file"], staged / item["file"])
        target = staged
    verify(target, selected)
    print(f"Verified {len(selected)} JARs for {args.generation} {args.profile} "
          f"control={args.control}, expected NeoForge {config['loader']}: {target}")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError) as exc:
        sys.exit(f"Matrix check failed: {exc}")
