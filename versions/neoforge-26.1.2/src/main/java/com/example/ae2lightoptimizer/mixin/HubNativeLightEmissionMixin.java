package com.example.ae2lightoptimizer.mixin;
import com.example.ae2lightoptimizer.hub.light.HubLighting;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(BlockLightEngine.class)
abstract class HubNativeLightEmissionMixin {
    // Adjust the vanilla/NeoForge emission expression, NOT the brightness getter, stored
    // light or rendered vertices. Vanilla still tests lightOnInSection and propagation shapes.
    @ModifyExpressionValue(method="getEmission",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;getLightEmission(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int ae2lpt$interiorSource(int original,long node,BlockState state){
        return original>=15||!HubLighting.source(((HubLightReaderAccess)this).ae2lpt$chunkSource().getLevel(),node)?original:15;
    }
    @Inject(method="propagateLightSources",at=@At("TAIL"))
    private void ae2lpt$seedNative(ChunkPos p,CallbackInfo ci){
        var engine=(BlockLightEngine)(Object)this;
        HubLighting.seedChunk(((HubLightReaderAccess)this).ae2lpt$chunkSource().getLevel(),p.x(),p.z(),engine::checkBlock);
    }
}
