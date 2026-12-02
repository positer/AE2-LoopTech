package com.example.ae2lightoptimizer.mixin.tianshu;

import com.example.ae2lightoptimizer.hub.addon.HubDataEnergistics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.fish_dan_.data_energistics.common.blockentity.trinity.TrinityDataCoreBlockEntity", remap = false)
abstract class HubTrinityCpuLayerMixin {
    @Inject(method = "cpuLocalY", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$hubCpuLayer(BlockPos position, CallbackInfoReturnable<Integer> callback) {
        var layer = HubDataEnergistics.cpuLayer((BlockEntity) (Object) this, position);
        if (layer != null) callback.setReturnValue(layer);
    }
}
