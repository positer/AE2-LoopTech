package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniExtras;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.SingularityStructure", remap = false)
abstract class HubSingularityStructureMixin {
    @Inject(method = "inspect(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Ljava/util/function/Predicate;I)Lcom/atir/molecularmanipulator/blockentity/SingularityStructure$Inspection;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$inspectStationaryMembers(Level level, BlockPos pos, Direction facing,
            Predicate<?> assembled, int version, CallbackInfoReturnable<Object> callback) {
        var inspection = HubOmniExtras.singularityInspection(level, pos, version);
        if (inspection != null) callback.setReturnValue(inspection);
    }
}
