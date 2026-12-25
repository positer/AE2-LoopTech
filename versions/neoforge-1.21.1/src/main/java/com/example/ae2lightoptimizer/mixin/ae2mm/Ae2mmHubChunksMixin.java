package com.example.ae2lightoptimizer.mixin.ae2mm;

import com.example.ae2lightoptimizer.hub.addon.ae2mm.HubAe2mmStructures;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.appliedmoremachines.structure.MultiblockChunks", remap = false)
abstract class Ae2mmHubChunksMixin {
    @Inject(
            method = {"factoryFootprint", "reactorFootprint", "energyHubFootprint", "immersiveTowerFootprint"},
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private static void ae2lpt$clampFootprint(
            @Coerce Object formation, CallbackInfoReturnable<Set<ChunkPos>> cir) {
        Set<ChunkPos> managed = HubAe2mmStructures.managedChunks(formation);
        if (managed != null) cir.setReturnValue(managed);
    }
}
