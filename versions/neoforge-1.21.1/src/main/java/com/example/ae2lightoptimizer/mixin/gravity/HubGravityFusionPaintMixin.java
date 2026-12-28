package com.example.ae2lightoptimizer.mixin.gravity;

import com.example.ae2lightoptimizer.hub.addon.gravity.HubGravityStructures;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.lumina.ae2_gvt.blockentities.FusionControllerBlockEntity", remap = false)
abstract class HubGravityFusionPaintMixin {
    // A former chamber can tick after another chamber has claimed the same FE port.
    @WrapOperation(method = {"linkEnergyPorts", "setRemoved"}, at = @At(value = "INVOKE",
            target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private Object ae2lpt$releaseOwnedEnergyPort(Map<?, ?> ports, Object key, Operation<Object> original) {
        if (ports.get(key) == this) return original.call(ports, key);
        return null;
    }

    // A native chamber's minimum corner is never its face-centered controller.
    @ModifyExpressionValue(method = "checkChamber", at = @At(value = "INVOKE",
            target = "Lcom/lumina/lmb/core/Placement;bounds()[I"), require = 0)
    private int[] ae2lpt$identifyCompactChamber(int[] bounds, ServerLevel level, BlockPos controller, BlockState state) {
        var compact = HubGravityStructures.compact(level, controller);
        if (compact == null) return bounds;
        return new int[]{controller.getX(), controller.getY(), controller.getZ()};
    }

    @WrapOperation(method = "checkChamber", at = @At(value = "INVOKE",
            target = "Lcom/lumina/ae2_gvt/structure/FusionStructure;setFormed(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Z)V"), require = 0)
    private void ae2lpt$paintNativeChamber(Level level, BlockPos corner, boolean formed, Operation<Void> original,
            ServerLevel world, BlockPos controller, BlockState state) {
        if (!corner.equals(controller)) original.call(level, corner, formed);
    }

    @WrapOperation(method = "checkChamber", at = @At(value = "INVOKE",
            target = "Lcom/lumina/ae2_gvt/structure/FusionStructure;resetOldFrames(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"), require = 0)
    private void ae2lpt$resetNativeChamberFrames(Level level, BlockPos corner, Operation<Void> original,
            ServerLevel world, BlockPos controller, BlockState state) {
        if (!corner.equals(controller)) original.call(level, corner);
    }

    @WrapOperation(method = "unformOnRemoval", at = @At(value = "INVOKE",
            target = "Lcom/lumina/ae2_gvt/structure/FusionStructure;setFormed(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Z)V"), require = 0)
    private static void ae2lpt$clearNativeChamber(Level level, BlockPos corner, boolean formed, Operation<Void> original,
            Level world, BlockPos controller) {
        if (!corner.equals(controller)) original.call(level, corner, formed);
    }
}
