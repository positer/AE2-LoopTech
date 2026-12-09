package com.example.ae2lightoptimizer.hub;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Immutable geometry, never a copy of a machine or its inventory. */
public record HubStructure(BlockPos anchor, int sizeX, int sizeY, int sizeZ, List<BlockPos> members) {
    public HubStructure {
        if (!HubBounds.accepts(sizeX, sizeY, sizeZ)) {
            throw new IllegalArgumentException("Hub dimensions: " + sizeX + " x " + sizeY + " x " + sizeZ);
        }
        anchor = anchor.immutable();
        members = List.copyOf(members);
    }

    public BlockPos max() {
        return anchor.offset(sizeX - 1, sizeY - 1, sizeZ - 1);
    }

    public boolean contains(BlockPos pos) {
        int x = pos.getX() - anchor.getX();
        int y = pos.getY() - anchor.getY();
        int z = pos.getZ() - anchor.getZ();
        return x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ;
    }

    // Keep the full interior bounds and extend them only where this cluster owns face members.
    public BlockPos memberBound(Iterable<BlockPos> positions, boolean upper) {
        var corner = upper ? max().offset(-1, -1, -1) : anchor.offset(1, 1, 1);
        int x = corner.getX(), y = corner.getY(), z = corner.getZ();
        for (var pos : positions) {
            x = upper ? Math.max(x, pos.getX()) : Math.min(x, pos.getX());
            y = upper ? Math.max(y, pos.getY()) : Math.min(y, pos.getY());
            z = upper ? Math.max(z, pos.getZ()) : Math.min(z, pos.getZ());
        }
        return new BlockPos(x, y, z);
    }
}
