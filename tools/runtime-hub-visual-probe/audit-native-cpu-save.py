"""Read the real 1.21.1 CPU QA save, without Minecraft or a third-party NBT package."""

import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path
import struct
import zlib


class Nbt:
    def __init__(self, raw: bytes):
        self.data = io.BytesIO(raw)

    def unpack(self, spec):
        return struct.unpack(">" + spec, self.data.read(struct.calcsize(spec)))[0]

    def text(self):
        return self.data.read(self.unpack("H")).decode("utf-8", errors="replace")

    def read(self, kind):
        numeric = {1: "b", 2: "h", 3: "i", 4: "q", 5: "f", 6: "d"}
        if kind in numeric:
            return self.unpack(numeric[kind])
        if kind == 8:
            return self.text()
        if kind == 9:
            member_type, size = self.unpack("B"), self.unpack("i")
            return [self.read(member_type) for _ in range(size)]
        if kind == 10:
            val = {}
            while item_type := self.unpack("B"):
                name = self.text()
                val[name] = self.read(item_type)
            return val
        if kind in (7, 11, 12):
            width = {7: 1, 11: 4, 12: 8}[kind]
            return self.data.read(width * self.unpack("i"))
        raise ValueError(f"Unknown NBT tag: {kind}")

    def root(self):
        kind = self.unpack("B")
        if kind != 10:
            raise ValueError("Root must be a compound")
        self.text()
        return self.read(kind)


def sha256(raw):
    return hashlib.sha256(raw).hexdigest()


def tianshu(save):
    path = save / "data" / "ae2lt_controller_machine_states.dat"
    raw = path.read_bytes()
    values = []
    for entry in Nbt(gzip.decompress(raw)).root()["data"]["Entries"]:
        if entry["Type"] == "TIANSHU":
            cpus = entry["State"].get("CpuPool", {}).get("cpus", [])
            values.append({"active_native_checkpoint_count": len(cpus),
                           "reserved_bytes": [job["reservedBytes"] for job in cpus]})
    return {"file": str(path), "sha256": sha256(raw), "native_pool_entries": values}


def split(save, xyz):
    x, y, z = xyz
    cx, cz = x >> 4, z >> 4
    path = save / "region" / f"r.{cx >> 5}.{cz >> 5}.mca"
    raw = path.read_bytes()
    location = ((cx & 31) + (cz & 31) * 32) * 4
    chunk_start = int.from_bytes(raw[location:location + 3], "big") * 4096
    if not chunk_start:
        raise ValueError("The fixture chunk does not exist")
    length = int.from_bytes(raw[chunk_start:chunk_start + 4], "big")
    version = raw[chunk_start + 4]
    compressed = raw[chunk_start + 5:chunk_start + 4 + length]
    decode = {1: gzip.decompress, 2: zlib.decompress, 3: lambda x: x}
    chunk = Nbt(decode[version](compressed)).root()
    for block in chunk["block_entities"]:
        if (block["x"], block["y"], block["z"]) != tuple(xyz):
            continue
        cpu = block.get("ae2lpt_hub_cpu_checkpoint", {})
        children = cpu.get("ae2split_children", [])
        return {"file": str(path), "sha256": sha256(raw), "position": xyz,
                "block_entity": block["id"], "native_child_checkpoint_count": len(children),
                "reserved_bytes": [job["Bytes"] for job in children],
                "reserved_threads": [job["Threads"] for job in children]}
    raise ValueError("The fixture's original CPU mount does not exist")


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("evidence", type=Path, help="isolated fixture output directory")
    ap.add_argument("--only", choices=("tianshu", "split"))
    ap.add_argument("--split-position", type=int, nargs=3, default=(229, 233, 10))
    args = ap.parse_args()
    save = args.evidence / "game" / "saves" / "AE2HubVisual"
    result = {"scope": "read-only evidence from native files; no resume claim"}
    if args.only in (None, "tianshu"):
        result["tianshu"] = tianshu(save)
    if args.only in (None, "split"):
        result["split_cpu"] = split(save, args.split_position)
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
