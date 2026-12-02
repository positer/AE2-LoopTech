package com.example.ae2lightoptimizer.mixin;

import com.example.ae2lightoptimizer.hub.ui.HubMemberLease;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class HubMemberLeaseDistanceMixin {
    @Inject(method = "distanceToSqr(DDD)D", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$bypassDistanceCoords(double x, double y, double z, CallbackInfoReturnable<Double> cir) {
        if ((Object) this instanceof ServerPlayer sp && HubMemberLease.shouldBypassDistance(sp, x, y, z)) {
            cir.setReturnValue(0.0D);
        }
    }

    @Inject(method = "distanceToSqr(Lnet/minecraft/world/phys/Vec3;)D", at = @At("HEAD"), cancellable = true)
    private void ae2lpt$bypassDistanceVec(Vec3 vec, CallbackInfoReturnable<Double> cir) {
        if (vec != null && (Object) this instanceof ServerPlayer sp
                && HubMemberLease.shouldBypassDistance(sp, vec.x, vec.y, vec.z)) {
            cir.setReturnValue(0.0D);
        }
    }
}
