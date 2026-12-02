package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"com.atir.molecularmanipulator.blockentity.MatterFabricationBlockEntity",
        "com.atir.molecularmanipulator.blockentity.OmniComputationCoreBlockEntity",
        "com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity",
        "com.atir.molecularmanipulator.blockentity.SingularityBlockEntity",
        "com.atir.molecularmanipulator.blockentity.StarComputationEngineCoreBlockEntity"}, remap = false)
abstract class HubOmniControllerMixin {
    @Inject(method = {"startBuild", "startStructureUpdate"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$protectHubFromBlueprintEdit(ServerPlayer player, CallbackInfo callback) {
        if (HubOmniSequence.ownsBlueprint((BlockEntity)(Object)this)) callback.cancel();
    }

    @Inject(method = "getChunkLoadingChunks", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$keepHubSimulationTicketOwnership(CallbackInfoReturnable<Set<ChunkPos>> callback) {
        if (HubOmniSequence.ownsBlueprint((BlockEntity)(Object)this)) callback.setReturnValue(Set.of());
    }
}
