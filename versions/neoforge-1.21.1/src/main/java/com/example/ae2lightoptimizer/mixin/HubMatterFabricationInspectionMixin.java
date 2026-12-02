package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.MatterFabricationStructure", remap = false)
abstract class HubMatterFabricationInspectionMixin {
    @Inject(method = "inspect(Lnet/minecraft/world/level/Level;Ljava/util/List;)Lcom/atir/molecularmanipulator/blockentity/MatterFabricationStructure$Inspection;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$inspect(Level level, List<BlockPos> positions, CallbackInfoReturnable<Object> callback) {
        var inspection = HubOmniSequence.inspect(level, positions);
        if (inspection != null) callback.setReturnValue(inspection);
    }
}
