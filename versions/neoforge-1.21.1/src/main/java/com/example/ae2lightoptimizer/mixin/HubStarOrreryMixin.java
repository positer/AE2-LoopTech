package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.addon.HubOmniExtras;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.atir.molecularmanipulator.blockentity.StarComputationEngineCoreBlockEntity", remap = false)
abstract class HubStarOrreryMixin {
    @ModifyArg(method = "refreshStructure", at = @At(value = "INVOKE", target =
            "Lcom/atir/molecularmanipulator/starcomputation/StarOrreryCoreStructure;scan(Lnet/minecraft/core/BlockPos;Ljava/util/function/BiFunction;)Lcom/atir/molecularmanipulator/starcomputation/StarOrreryCoreStructure$Scan;"),
            index = 1, require = 0)
    private BiFunction<BlockPos, Object, Object> ae2lpt$body(BiFunction<BlockPos, Object, Object> reader) {
        return HubOmniExtras.starBody((BlockEntity)(Object)this, false, reader);
    }

    @ModifyArg(method = "refreshStructure", at = @At(value = "INVOKE", target =
            "Lcom/atir/molecularmanipulator/starcomputation/StarOrreryFoundation;scan(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Ljava/util/function/BiFunction;)Lcom/atir/molecularmanipulator/starcomputation/StarOrreryFoundation$Scan;"),
            index = 2, require = 0)
    private BiFunction<BlockPos, Object, Object> ae2lpt$foundation(BiFunction<BlockPos, Object, Object> reader) {
        return HubOmniExtras.starBody((BlockEntity)(Object)this, true, reader);
    }

    @ModifyArg(method = "refreshStarOrreryAnchors", at = @At(value = "INVOKE", target =
            "Lcom/atir/molecularmanipulator/blockentity/StarOrreryRings;scan(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Ljava/util/function/BiFunction;)Lcom/atir/molecularmanipulator/blockentity/StarOrreryRings$Scan;"),
            index = 2, require = 0)
    private BiFunction<BlockPos, Integer, Object> ae2lpt$scanRingMembers(BiFunction<BlockPos, Integer, Object> reader) {
        return HubOmniExtras.starRingReader((BlockEntity)(Object)this, reader);
    }

    @WrapOperation(method = {"refreshStarOrreryAnchors", "ownsStarOrreryMember"}, at = @At(value = "INVOKE", target =
            "Lcom/atir/molecularmanipulator/blockentity/StarOrreryRings;slot(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;II)Lnet/minecraft/core/BlockPos;"),
            require = 0)
    private BlockPos ae2lpt$ringMember(BlockPos core, Direction facing, int ring, int slot, Operation<BlockPos> original) {
        var owner = (BlockEntity)(Object)this;
        if (!HubOmniExtras.starMounted(owner)) return original.call(core, facing, ring, slot);
        var member = HubOmniExtras.ringSlot(owner, ring, slot);
        // Ownership must cease to match as soon as its physical slot disappears.
        return member != null ? member : core;
    }

    @Inject(method = "updateAllBlockStates", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$updateMountedBody(CallbackInfo callback) {
        var owner = (BlockEntity)(Object)this;
        if (!HubOmniExtras.starMounted(owner)) return;
        HubOmniExtras.syncStar(owner);
        callback.cancel();
    }

    @Inject(method = "refreshStructure", at = @At("RETURN"), require = 0)
    private void ae2lpt$refreshMountedPortState(CallbackInfo callback) {
        var owner = (BlockEntity)(Object)this;
        // Re-forming a hub after an unrelated member change may keep the engine itself formed.
        if (HubOmniExtras.starMounted(owner)) HubOmniExtras.syncStar(owner);
    }

    @Inject(method = "findCore", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ae2lpt$resolveMountedMember(Level level, BlockPos pos, CallbackInfoReturnable<Object> callback) {
        if (HubOmniExtras.isStarMember(level, pos)) callback.setReturnValue(HubOmniExtras.starOwner(level, pos));
    }

    @Inject(method = "startUpgrade", at = @At("HEAD"), cancellable = true, require = 0)
    private void ae2lpt$protectHubFromAutomaticRingConstruction(int target, ServerPlayer player,
            CallbackInfoReturnable<Boolean> callback) {
        if (target <= 3 && HubOmniExtras.starMounted((BlockEntity)(Object)this)) callback.setReturnValue(false);
    }

    @ModifyExpressionValue(method = "startUpgrade", at = @At(value = "INVOKE",
            target = "Lcom/atir/molecularmanipulator/starcomputation/StarComputationUpgradeRecipe;autoBuild()Z"),
            require = 0)
    private boolean ae2lpt$skipHubAutoBuild(boolean nativeAutoBuild) {
        return nativeAutoBuild && !HubOmniExtras.starMounted((BlockEntity)(Object)this);
    }
}
