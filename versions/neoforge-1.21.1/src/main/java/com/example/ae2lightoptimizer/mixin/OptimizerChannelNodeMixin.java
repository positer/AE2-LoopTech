package com.example.ae2lightoptimizer.mixin;

@org.spongepowered.asm.mixin.Mixin(value = appeng.me.GridNode.class, remap = false)
public abstract class OptimizerChannelNodeMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "getMaxChannels", at = @org.spongepowered.asm.mixin.injection.At("RETURN"), cancellable = true)
    private void ae2lf$nodeCapacity(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> result) {
        var node=(appeng.api.networking.IGridNode)(Object)this;
        // A custom source already included the passive bonus. Ordinary exterior cables still use native x2.
        if(com.example.ae2lightoptimizer.hub.network.HubNetwork.capacityOwner(node)!=null)return;
        int expanded = com.example.ae2lightoptimizer.controller.LoopControllerChannels.nodeCapacity(node);
        if (expanded >= 0) {
            result.setReturnValue(expanded);
            return;
        }
        int capacity = result.getReturnValue();
        if (capacity > 0 && capacity < Integer.MAX_VALUE) result.setReturnValue(
                com.example.ae2lightoptimizer.network.ChannelCapacityPolicy.effective(capacity,
                        com.example.ae2lightoptimizer.integration.OptimizerChannelCapacity.enabled(((appeng.api.networking.IGridNode)(Object)this).getGrid())));
    }
}
