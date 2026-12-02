package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniSequence;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.MolecularCenterBlockEntity", remap = false)
abstract class HubMolecularCrystalMixin {
    @Inject(method = "patternCrystalPositions", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$addressShards(CallbackInfoReturnable<BlockPos[]> callback) {
        var owner = (BlockEntity)(Object)this;
        if (!HubOmniSequence.molecularMounted(owner)) return;
        var positions = HubOmniSequence.molecularPositions(owner);
        // The native presence check treats an empty array as a complete library.
        callback.setReturnValue(positions != null ? positions : new BlockPos[]{owner.getBlockPos()});
    }

    @Inject(method = "crystalAt(Lcom/atir/molecularmanipulator/blockentity/MolecularCenterStructure$Part;Lnet/minecraft/core/Direction;)Lcom/atir/molecularmanipulator/blockentity/MolecularCenterCrystalBlockEntity;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$selectShard(@Coerce Object part, Direction facing, CallbackInfoReturnable<Object> callback) {
        var owner = (BlockEntity)(Object)this;
        if (HubOmniSequence.molecularMounted(owner)) callback.setReturnValue(HubOmniSequence.molecularCrystal(owner, part));
    }

    @Inject(method = "syncShellConnections", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$useHubGrid(boolean connected, CallbackInfo callback) {
        if (HubOmniSequence.molecularMounted((BlockEntity)(Object)this)) callback.cancel();
    }
}
