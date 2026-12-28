"""Check the two-generation broadcaster / hub probe, including post-pass world shutdown."""
import argparse
import json
from pathlib import Path
import re
import sys

from verify_compatibility_matrix import LOCK


LIFETIME = re.compile(r"^WORLD_LIFETIME (true|false) time=(\d+) id=(\d+)$", re.MULTILINE)
FATAL = ("PROBE_ABORTED", "PROBE_FAIL", "Saving crash report", "Failed to save chunk",
         "Exception stopping the server", "Failed to save level", "LOAD_REQUEST ")


def ordered(text, *markers):
    pos = 0
    for marker in markers:
        start = text.find(marker, pos)
        if start < 0:
            raise ValueError(f"missing or out of order: {marker}")
        pos = start + len(marker)


def lifetime(text, reopened):
    """Pair the actual chunk at shutdown. Spawn preparation may load and release it earlier."""
    passed = "PROBE_REOPEN_PASS" if reopened else "PROBE_ALL_PASS"
    if text.count(passed) != 1 or any(marker in text for marker in FATAL):
        raise ValueError(f"expected one clean {passed}")
    end = text.index(passed)
    events = list(LIFETIME.finditer(text))
    if not events or len(events) % 2:
        raise ValueError("missing or incomplete world lifecycle")
    for loaded, removed in zip(events[::2], events[1::2]):
        if (loaded[1], removed[1]) != ("true", "false") or loaded[3] != removed[3]:
            raise ValueError("chunk identities do not match")
        if loaded.start() > end or int(removed[2]) < int(loaded[2]):
            raise ValueError("chunk reloaded during shutdown or world time reversed")
    loaded, removed = events[-2:]
    if removed.start() < end or "All dimensions are saved" not in text[removed.end():]:
        raise ValueError("missing final save after chunk unload")
    return int(loaded[2]), int(removed[2])


def check_logs(first, second, has_mek):
    start, saved = lifetime(first, False)
    reopened, closed = lifetime(second, True)
    if saved != reopened or saved <= start or closed <= reopened:
        raise ValueError("restart did not resume at the saved world tick")
    ordered(first, "PROBE_STD_DEBUG members=", "PERF_M3_HUB_DISPATCH ",
            "SHELL_MISSING_SAVED ", "Hub 1 unformed", "Hub 1 re-formed",
            "VISUAL_AUDIT before_disconnect node=true lamp=ONLINE desired=ONLINE",
            "VISUAL_AUDIT no_power node=false lamp=OFFLINE desired=OFFLINE",
            "VISUAL_AUDIT restored node=true lamp=ONLINE desired=ONLINE",
            "reconnect retained broadcast", "hub after reconnect", "PROBE_ALL_PASS")
    ordered(second, "restart retained members and pattern", "restart rebuilt hub",
            "stone persisted" if has_mek else "planks persisted",
            "VISUAL_AUDIT after_restart node=true lamp=ONLINE desired=ONLINE",
            "PROBE_REOPEN_PASS")
    dispatch = re.search(r"^PERF_M3_HUB_DISPATCH (\d+)x .* accepted=(\d+)$", first, re.MULTILINE)
    members = re.search(r"^PROBE_STD_DEBUG members=(\d+) patCount=1 remEmpty=true avail=1", first, re.MULTILINE)
    if not dispatch or int(dispatch[1]) != 500 or not 10 <= int(dispatch[2]) <= 500:
        raise ValueError("incomplete hub dispatch load test")
    if not members or int(members[1]) < 4:
        raise ValueError("standard channel did not retain enough providers")
    states = re.findall(r"^PROBE_OK inner ownership (.+)$", first, re.MULTILINE)
    keys = ["ve", "gvt", "eco"] if has_mek else ["eco"]
    expected = [" ".join(f"{key}={value}" for key in keys) for value in ("true", "false", "true")]
    if states != expected or f"PROBE_OK inner ownership {expected[-1]}" not in second:
        raise ValueError("incorrect hub formation, release or reacquisition")
    if has_mek:
        for index, route in enumerate(("MekEnergistics", "Vanilla Mek", "MekanismAE"), 1):
            ordered(first, f"exact balance stone={4 * index} cobble={256 - 4 * index}",
                    f"{route} parallel dispatch a=true b=true")
        ordered(first, "AE2MM hideMembers hides hub-managed pattern assemblies",
                "AE2MM pattern assemblies visible after unhide", "exact balance stone=16 cobble=240",
                "AE2MM both factories shared work A=true B=true", "AE2MM factory A unformed",
                "neighbor B unaffected", "AE2MM factory A re-formed")
        ordered(second, "MM members and pattern retained", "MM reloaded formed", "no borrowed patterns persisted")
    else:
        ordered(first, "26.1.2 exact balance real CPU planks order completed")
    return {"members": int(members[1]), "accepted": int(dispatch[2]), "attempts": 500,
            "saved_tick": saved, "closed_tick": closed}


def check_run(directory, prefix, jars, has_mek):
    rows = json.loads((directory / f"{prefix}.json").read_text(encoding="utf-8"))
    actual = {entry["id"]: entry["sha256"] for entry in rows}
    if len(rows) != len(actual) or not actual.pop("fullmatrixprobe", None):
        raise ValueError("duplicate mod ID or missing test probe")
    if actual != {key: spec["sha256"] for key, spec in jars.items()}:
        raise ValueError("tested files differ from the lock")
    logs = [(directory / f"{prefix}{suffix}.log").read_text(encoding="utf-8", errors="replace")
            for suffix in ("", "-restart")]
    return check_logs(*logs, has_mek)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("evidence", type=Path)
    cli.add_argument("label", help="e.g. core7 for 121-core7 and 261-core7")
    args = cli.parse_args()
    if not re.fullmatch("[A-Za-z0-9_-]+", args.label):
        cli.error("invalid run label")
    lock = json.loads(LOCK.read_text(encoding="utf-8"))
    for generation, short in (("1.21.1", "121"), ("26.1.2", "261")):
        result = check_run(args.evidence, f"{short}-{args.label}", lock[generation]["jars"], short == "121")
        print(generation, json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError) as exc:
        sys.exit(f"Broadcast/hub check failed: {exc}")
