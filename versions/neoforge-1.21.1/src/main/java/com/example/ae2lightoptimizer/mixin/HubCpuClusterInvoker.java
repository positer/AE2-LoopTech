package com.example.ae2lightoptimizer.mixin;

import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = CraftingCPUCluster.class, remap = false)
public interface HubCpuClusterInvoker {
    @Invoker("addBlockEntity") void ae2lpt$addHubMember(CraftingBlockEntity member);
    @Invoker("done") void ae2lpt$finishHubCpu();
}
