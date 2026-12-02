package com.example.ae2lightoptimizer.mixin;

import appeng.api.networking.IGrid;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.me.service.CraftingService;
import com.example.ae2lightoptimizer.hub.cpu.HubCpu;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CraftingService.class, remap = false)
abstract class HubCpuDiscoveryMixin {
    @WrapOperation(method = "updateCPUClusters", at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/IGrid;getMachines(Ljava/lang/Class;)Ljava/util/Set;"))
    private Set<CraftingBlockEntity> ae2lpt$includeHubCpuCore(IGrid grid, Class<CraftingBlockEntity> type,
            Operation<Set<CraftingBlockEntity>> original) {
        return HubCpu.discover(grid, original.call(grid, type));
    }
}
