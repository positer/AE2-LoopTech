package com.example.ae2lightoptimizer.hub;

import java.util.List;
import net.minecraft.core.BlockPos;

/** Immutable geometry, never a copy of a machine or its inventory. */
public record HubStructure(BlockPos anchor, int size, List<BlockPos> members) {
    public HubStructure {
        if(!HubBounds.accepts(size)) throw new IllegalArgumentException("size: " + size);
        anchor = anchor.immutable();
        members = List.copyOf(members);
    }
    public boolean contains(BlockPos p) {
        return p.getX() >= anchor.getX() && p.getY() >= anchor.getY() && p.getZ() >= anchor.getZ()
            && p.getX() < anchor.getX()+size && p.getY() < anchor.getY()+size && p.getZ() < anchor.getZ()+size;
    }
}
