"""Assert that the 1.21.1 shipping CPU mixin has no relocated inner classes."""

from pathlib import Path
import sys
from zipfile import ZipFile


def check(jar: Path) -> None:
    root = "com/example/ae2lightoptimizer/"
    mixin = root + "mixin/CraftingCpuLogicMixin"
    helper = root + "integration/ScheduledTaskEntries"
    with ZipFile(jar) as archive:
        names = set(archive.namelist())
        if mixin + ".class" not in names:
            raise ValueError("Production CPU mixin missing")
        nested = sorted(n for n in names if n.startswith(mixin + "$") and n.endswith(".class"))
        if nested:
            raise ValueError("1.21.1 CPU mixin contains unsupported relocation candidates: " + ", ".join(nested))
        if helper + ".class" not in names or b"ScheduledTaskEntries" not in archive.read(mixin + ".class"):
            raise ValueError("CPU mixin must call the separate production task ledger helper")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit("usage: check_cpu_mixin_jar.py <frozen 1.21.1 production jar>")
    check(Path(sys.argv[1]))
    print("1.21.1 CPU mixin closure OK")
