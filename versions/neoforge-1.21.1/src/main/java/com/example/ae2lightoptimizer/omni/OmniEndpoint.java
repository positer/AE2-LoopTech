package com.example.ae2lightoptimizer.omni;

import appeng.api.networking.IManagedGridNode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** A block entity that can be addressed by the named-link menu and server directory. */
public interface OmniEndpoint extends OmniNetworkNode {
    IManagedGridNode getMainNode();
    Level getLevel();
    BlockPos getBlockPos();
    boolean isRemoved();
    void markForUpdate();
    String linkId();
    void selectLink(String id);
}
