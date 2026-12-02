package com.example.ae2lightoptimizer.hub.cpu;

import appeng.me.cluster.implementations.CraftingCPUCluster;
import net.minecraft.server.level.ServerLevel;

public interface HubCpuMemberAccess {
    void ae2lpt$checkpointHubCpu(CraftingCPUCluster cluster, ServerLevel level);
    void ae2lpt$detachHubCpu(CraftingCPUCluster cluster);
    void ae2lpt$clearHubCheckpoint();
    boolean ae2lpt$holdsHubCheckpoint();
    net.minecraft.nbt.CompoundTag ae2lpt$getHubCheckpoint();
    void ae2lpt$retainHubCheckpoint(net.minecraft.nbt.CompoundTag checkpoint);
}
