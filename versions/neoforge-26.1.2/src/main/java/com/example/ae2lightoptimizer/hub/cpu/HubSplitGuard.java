package com.example.ae2lightoptimizer.hub.cpu;

import appeng.me.cluster.implementations.CraftingCPUCluster;

/** The separate ae2_split_cpu provider has no release for this Minecraft generation. */
final class HubSplitGuard {
    static boolean active(CraftingCPUCluster nativeCpu) { return false; }
    private HubSplitGuard(){}
}
